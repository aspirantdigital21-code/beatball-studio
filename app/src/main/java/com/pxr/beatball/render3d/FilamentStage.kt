package com.pxr.beatball.render3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.Matrix
import android.view.Surface
import com.google.android.filament.*
import com.pxr.beatball.engine.*
import com.pxr.beatball.mechanicsv2.*
import com.pxr.beatball.audio.MechanicalAudio
import com.pxr.beatball.audio.PianoContactPlan
import com.pxr.beatball.render.PlannedLook
import com.pxr.beatball.render.SceneFilter
import com.pxr.beatball.render.ShotMode
import com.pxr.beatball.render.TransitionStyle
import com.pxr.beatball.render.backgrounds.BackgroundSequence
import com.pxr.beatball.theme.BackgroundId
import com.pxr.beatball.theme.Theme
import com.pxr.beatball.theme.ThemeRegistry
import com.pxr.beatball.theme.styles.BallMaterial
import com.pxr.beatball.theme.styles.BallShape
import com.pxr.beatball.theme.styles.PadShape
import com.pxr.beatball.theme.styles.PresetSelection
import com.pxr.beatball.theme.styles.PadPreset
import com.pxr.beatball.theme.styles.BallPreset
import com.pxr.beatball.theme.styles.BackgroundPreset
import com.pxr.beatball.theme.styles.StudioOptions
import com.pxr.beatball.theme.styles.CameraAngle
import com.pxr.beatball.theme.styles.PropMode
import com.pxr.beatball.theme.styles.PropPlacement
import com.pxr.beatball.theme.styles.PropCatalog
import com.pxr.beatball.theme.styles.PropMesh
import com.pxr.beatball.theme.styles.WallOptions
import com.pxr.beatball.theme.styles.WallPlacement
import com.pxr.beatball.theme.styles.WallFinish
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/**
 * Full Google Filament 3D PBR Scene Engine for BeatBall Studio.
 * Renders real wall-mounted 3D bars/cylinders/hollow pipes/curved keys, chrome rods & wall sockets,
 * refracting glass marbles & frosted glass pipes, beat-reactive 3D speakers, soft PCF + contact shadows,
 * SSAO, ACES tone mapping, and HDR bloom — for both live 60fps preview and offline 1080x1920 MP4 export.
 */
class FilamentStage(
    private val context: Context,
    headlessWidth: Int = 0,
    headlessHeight: Int = 0,
    private val asyncPlanning:Boolean=false
) {
    companion object {
        @Volatile private var filamentInited = false
        fun ensureInit() {
            if (!filamentInited) {
                synchronized(this) {
                    if (!filamentInited) {
                        Filament.init()
                        filamentInited = true
                    }
                }
            }
        }

        private const val WORLD_SCALE = 0.0112f
        private const val WORLD_SCALE_X = 0.0112f
        private const val WORLD_SCALE_Y = 0.0112f
        private const val Z_PAD_FRONT = MountClearance.FRONT
        private const val PAD_POOL = 26
        private const val RAIL_SEG_POOL = 64
        private const val RAIL_PIN_POOL = 36
        private const val PROP_POOL = 10
        private const val TRAIL_POOL = 28
        private const val PARTICLE_POOL = 42
    }

    private val engine: Engine
    private val renderer: Renderer
    private val scene: Scene
    private val view: View
    private val cameraEntity: Int
    private val camera: Camera
    private var swapChain: SwapChain? = null
    private val colorGrading: ColorGrading
    private val iblBundle: StudioIblBuilder.Bundle

    // Lights
    private val keyLightEntity: Int
    private val rimLightEntity: Int
    private val hitLightEntity: Int

    // Compiled Filament Materials
    private val matLit: Material
    private val matGlass: Material
    private val matGlow: Material

    // Shared 3D Meshes
    private val meshWall: Mesh3D
    private val meshSphere: Mesh3D
    private val meshCrystal: Mesh3D
    private val meshBox: Mesh3D
    private val meshBar: Mesh3D
    private val meshKey: Mesh3D
    private val meshCyl: Mesh3D
    private val meshTube: Mesh3D
    private val meshPipe: Mesh3D
    private val meshHex: Mesh3D
    private val meshToy: Mesh3D

    // Wall entity + material
    private val wallEntity: Int
    private val wallMat: MaterialInstance
    private val wallSurfaceMaterial:Material
    private var wallOriginX=Float.NaN
    private var wallOriginY=Float.NaN
    private var aiWallMaterial: Material?=null
    private var aiWallInstance: MaterialInstance?=null
    private var aiWallTexture: Texture?=null
    private var aiWallPath: String?=null
    var propDirection: PropDirection?=null

    // Ball entities (lit + glass + crystal variants so we switch cleanly with 0 allocations)
    private val ballLitEntity: Int
    private val ballLitMat: MaterialInstance
    private val ballGlassEntity: Int
    private val ballGlassMat: MaterialInstance
    private val ballCrystalEntity: Int
    private val ballCrystalMat: MaterialInstance
    private var activeBallEntity = -1

    // Pooled Pad Entities (front pad + 2 rear mounting rods + 2 wall socket flanges!)
    private class PadSlot(
        val padEntity: Int, val padMat: MaterialInstance, var meshKey: PadShape,
        val rodA: Int, val rodB: Int, val sockA: Int, val sockB: Int,
        var inScene: Boolean = false
    )
    private val padSlots = ArrayList<PadSlot>(PAD_POOL)
    private val metalRodMat: MaterialInstance
    private val darkSocketMat: MaterialInstance
    private val chromeRailMat: MaterialInstance
    private val pipeGlassMat: MaterialInstance

    // Pooled 3D Rail / Pipe / Ladder segments & wall mounting pins
    private val railSegEntities = IntArray(RAIL_SEG_POOL)
    private val railSegMats = Array<MaterialInstance?>(RAIL_SEG_POOL) { null }
    private val railSegInScene = BooleanArray(RAIL_SEG_POOL)
    private val railSegIsPipe = BooleanArray(RAIL_SEG_POOL)
    private val railPinEntities = IntArray(RAIL_PIN_POOL)
    private val railPinInScene = BooleanArray(RAIL_PIN_POOL)

    // Pooled 3D Background Props (Speakers on floating shelves OR Sculpted Figurines on oak shelves)
    private class PropSlot(
        val shelf: Int, val body: Int, val bodyMat: MaterialInstance,
        val detail1: Int, val detail2: Int, val detailMat: MaterialInstance,
        var inScene: Boolean = false, var isToy: Boolean = false
    )
    private val propSlots = ArrayList<PropSlot>(PROP_POOL)
    private val shelfMat: MaterialInstance

    // Pooled 3D Trail Orbs & 3D Impact Particles
    private val trailEntities = IntArray(TRAIL_POOL)
    private val trailMats = Array<MaterialInstance?>(TRAIL_POOL) { null }
    private val trailInScene = BooleanArray(TRAIL_POOL)
    private val particleEntities = IntArray(PARTICLE_POOL)
    private val particleMats = Array<MaterialInstance?>(PARTICLE_POOL) { null }
    private val particleInScene = BooleanArray(PARTICLE_POOL)

    // Scene State (mirrors 2D Renderer API 1:1)
    private var theme: Theme = ThemeRegistry.default
    private var timeline: Timeline = Timeline(doubleArrayOf())
    private var cameraCtrl: CameraController = CameraController(timeline, theme.camera)
    private var backgroundOverride: BackgroundId? = null
    private var shot: ShotMode = ShotMode.THEME
    private var filter: SceneFilter = SceneFilter.ORIGINAL
    private var transition: TransitionStyle = TransitionStyle.CROSSFADE
    var zoom: Float = 1f
    var trailLength: Int = 46
    var smoothPlayback: Boolean = false
    var totalDuration: Double = 0.0

    private var wallPadsX = FloatArray(0)
    private var geometricWall=false
    private var geometricPadBeat=Int.MIN_VALUE
    private var geometricPadSelection:List<Int> = emptyList()
    private var wallPadsY = FloatArray(0)
    private var wallTilts = FloatArray(0)
    private var wallGuides = emptyArray<WallMechanics.Guide?>()
    private var wallFlights = emptyArray<PadContact.Flight>()
    private var wallContacts = emptyArray<PadContact.Pad?>()
    private var realisticMode = false
    private var planarCourse = false
    private var clearPipeLook = false
    private val headlessLighting = headlessWidth > 0 && headlessHeight > 0
    private var lightingProfile: StudioLighting.Profile? = null
    private var lightFxMaterial: Material? = null
    private var lightFxInstance: MaterialInstance? = null
    private var lightFxEntity = 0
    private var lightFxPoint = 0
    private var lightFxVisible = false
    private var realisticGuides = emptyArray<RealisticMotion.GuideTravel?>()
    private var realisticSpins = emptyArray<RealisticMotion.Spin>()
    private val wallBall = FloatArray(3)
    private val wallTrail = FloatArray(3)

    private var viewportW = 1
    private var viewportH = 1
    private var activeLensFov=38.0
    private val ballPos = Timeline.Position()
    private val camPos = Timeline.Position()
    private val samplePos = Timeline.Position()
    private val tmpMat = FloatArray(16)
    private val transformStamps=android.util.SparseArray<TransformStamp>()
    private val tubeStamps=Array(RAIL_SEG_POOL){TransformStamp()}
    private val railMaterialBindings=arrayOfNulls<MaterialInstance>(RAIL_SEG_POOL)
    private class LitStamp {
        var base:Int?=null;var b:Int?=null;var acc:Int?=null;var em:Int?=null
        var strength=Float.NaN;var metal=Float.NaN;var rough=Float.NaN;var coat=Float.NaN;var reflect=Float.NaN
        var mode=Float.NaN;var scale=Float.NaN;var flash=Float.NaN;var pulse=Float.NaN
    }
    private val litStamps=java.util.IdentityHashMap<MaterialInstance,LitStamp>()
    private val linearColors=FloatArray(256){(it/255.0).pow(2.2).toFloat()}
    private var clearSky:Int?=null
    private var previewQualityApplied:Int?=null
    private var playingPreview=false
    private var readBuf: ByteBuffer? = null
    private val visiblePadScratch=VisiblePadSelection(PAD_POOL)
    private var destroyed=false

    init {
        ensureInit()
        engine = Engine.create()
        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()

        val em = EntityManager.get()
        cameraEntity = em.create()
        camera = engine.createCamera(cameraEntity)
        camera.setExposure(16f, 1f / 125f, 100f)

        view.scene = scene
        view.camera = camera
        val isHeadlessExport = (headlessWidth > 0 && headlessHeight > 0)
        view.setShadowingEnabled(true)
        view.setShadowType(View.ShadowType.PCF)
        view.antiAliasing = View.AntiAliasing.FXAA
        view.isPostProcessingEnabled = true

        // Live preview uses fast 60fps GPU pipeline (zero audio lag!); offline MP4 export uses full SSAO + Bloom + 2048 shadows!
        val ao = view.ambientOcclusionOptions
        ao.enabled = isHeadlessExport
        ao.radius = 0.32f
        ao.intensity = 1.15f
        ao.quality = View.QualityLevel.MEDIUM
        view.ambientOcclusionOptions = ao

        val bloom = view.bloomOptions
        bloom.enabled = isHeadlessExport
        bloom.strength = 0.16f
        bloom.threshold = true
        view.bloomOptions = bloom

        colorGrading = ColorGrading.Builder()
            .toneMapping(ColorGrading.ToneMapping.ACES)
            .build(engine)
        view.colorGrading = colorGrading

        // Procedural Studio Softbox IBL
        iblBundle = StudioIblBuilder.create(engine)
        scene.indirectLight = iblBundle.indirectLight

        // Primary Key Light: 1024 PCF for locked 60fps live sync, 2048 + contact shadows for offline MP4 export
        keyLightEntity = em.create()
        val shadowOpts = LightManager.ShadowOptions().apply {
            mapSize = if (isHeadlessExport) 2048 else 1024
            constantBias = 0.0012f
            normalBias = 0.65f
            shadowFar = 38f
            shadowBulbRadius = 0.10f
            screenSpaceContactShadows = isHeadlessExport
            stepCount = 8
            maxShadowDistance = 0.45f
        }
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.97f, 0.94f)
            .intensity(92_000f)
            .direction(-0.36f, -0.44f, -0.82f)
            .castShadows(true)
            .shadowOptions(shadowOpts)
            .build(engine, keyLightEntity)
        scene.addEntity(keyLightEntity)

        // Cool Studio Rim/Fill Light to catch beveled edges
        rimLightEntity = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.86f, 0.92f, 1.0f)
            .intensity(26_000f)
            .direction(0.55f, 0.35f, -0.76f)
            .castShadows(false)
            .build(engine, rimLightEntity)
        scene.addEntity(rimLightEntity)

        // Dynamic impact point light: flashes bright right above the landed pad, then turns completely OFF!
        hitLightEntity = em.create()
        engine.transformManager.create(hitLightEntity)
        LightManager.Builder(LightManager.Type.POINT)
            .color(1.0f, 1.0f, 1.0f)
            .intensity(0f)
            .falloff(3.2f)
            .castShadows(false)
            .build(engine, hitLightEntity)
        scene.addEntity(hitLightEntity)

        // Load compiled Filament PBR materials from assets/materials/
        matLit = loadMaterial("materials/pbr_lit.filamat")
        matGlass = loadMaterial("materials/pbr_glass.filamat")
        matGlow = loadMaterial("materials/pbr_glow.filamat")

        // Build shared 3D procedural meshes
        meshWall = MeshFactory3D.createWallPlane(engine, 36f)
        meshSphere = MeshFactory3D.createSphere(engine, 22, 30)
        meshCrystal = MeshFactory3D.createCrystalGem(engine)
        meshBox = MeshFactory3D.createUnitBox(engine)
        meshBar = MeshFactory3D.createBeveledBar(engine)
        meshKey = MeshFactory3D.createCurvedKey(engine)
        meshCyl = MeshFactory3D.createCylinderZ(engine, 24)
        meshTube = MeshFactory3D.createHollowTubeX(engine)
        meshPipe = MeshFactory3D.createHollowPipeZ(engine, innerR = WallMechanics.PIPE_INNER_RATIO)
        meshHex = MeshFactory3D.createHexPrismZ(engine)
        meshToy = MeshFactory3D.createSculptedFigurine(engine)

        // Shared hardware materials (dark steel wall sockets, brushed chrome rods, frosted glass pipes)
        metalRodMat = matLit.createInstance().apply {
            setLit(0xff282b33.toInt(), 0xff282b33.toInt(), 0xff8892a4.toInt(), metallic = 0.88f, roughness = 0.24f, clearCoat = 0.3f)
        }
        darkSocketMat = matLit.createInstance().apply {
            setLit(0xff14161c.toInt(), 0xff14161c.toInt(), 0xff3a404c.toInt(), metallic = 0.78f, roughness = 0.32f, clearCoat = 0.2f)
        }
        chromeRailMat = matLit.createInstance().apply {
            setLit(0xffd2dae6.toInt(), 0xffd2dae6.toInt(), 0xffffffff.toInt(), metallic = 0.95f, roughness = 0.14f, clearCoat = 0.6f)
        }
        pipeGlassMat = matGlass.createInstance().apply {
            setGlass(0xffd8eef8.toInt(), 0xff8ce8ff.toInt(), roughness = 0.16f, transmission = 0.80f, ior = 1.46f, clearCoat = 0.95f, swirlMode = 0f, pulse = 0f)
        }
        shelfMat = matLit.createInstance().apply {
            setLit(0xff9c744c.toInt(), 0xff9c744c.toInt(), 0xffcfa67a.toInt(), metallic = 0.05f, roughness = 0.58f, clearCoat = 0.12f)
        }

        // Studio Wall / Floor Plane
        wallSurfaceMaterial=loadMaterial("materials/wall_surface.filamat")
        wallMat=wallSurfaceMaterial.createInstance()
        wallEntity = createRenderable(meshWall, wallMat, castShadows = false, receiveShadows = true)
        scene.addEntity(wallEntity)

        // Ball Variants
        ballLitMat = matLit.createInstance()
        ballLitEntity = createRenderable(meshSphere, ballLitMat, castShadows = true, receiveShadows = true)
        ballGlassMat = matGlass.createInstance()
        ballGlassEntity = createRenderable(meshSphere, ballGlassMat, castShadows = true, receiveShadows = true)
        ballCrystalMat = matGlass.createInstance()
        ballCrystalEntity = createRenderable(meshCrystal, ballCrystalMat, castShadows = true, receiveShadows = true)

        // Pre-allocate Pad Pool (each pad has its own 3D mesh + twin wall mounting rods + twin wall sockets!)
        repeat(PAD_POOL) {
            val pm = matLit.createInstance()
            val pe = createRenderable(meshBar, pm, castShadows = true, receiveShadows = true)
            val rA = createRenderable(meshCyl, metalRodMat, castShadows = true, receiveShadows = true)
            val rB = createRenderable(meshCyl, metalRodMat, castShadows = true, receiveShadows = true)
            val sA = createRenderable(meshCyl, darkSocketMat, castShadows = false, receiveShadows = true)
            val sB = createRenderable(meshCyl, darkSocketMat, castShadows = false, receiveShadows = true)
            padSlots.add(PadSlot(pe, pm, PadShape.PIANO_BAR, rA, rB, sA, sB))
        }

        // Pre-allocate Rail / Pipe / Ladder segments & wall pins
        for (i in 0 until RAIL_SEG_POOL) {
            val m = matLit.createInstance()
            railSegMats[i] = m
            railSegEntities[i] = createRenderable(meshCyl, chromeRailMat, castShadows = true, receiveShadows = true)
        }
        for (i in 0 until RAIL_PIN_POOL) {
            railPinEntities[i] = createRenderable(meshCyl, metalRodMat, castShadows = true, receiveShadows = true)
        }

        // Pre-allocate 3D Background Props (Speakers + Shelf Figurines)
        repeat(PROP_POOL) {
            val sh = createRenderable(meshBox, shelfMat, castShadows = true, receiveShadows = true)
            val bm = matLit.createInstance()
            val body = createRenderable(meshBox, bm, castShadows = true, receiveShadows = true)
            val dm = matLit.createInstance().apply {
                setLit(0xff141720.toInt(), 0xff141720.toInt(), 0xff464f62.toInt(), metallic = 0.35f, roughness = 0.32f, clearCoat = 0.4f)
            }
            val d1 = createRenderable(meshCyl, dm, castShadows = true, receiveShadows = true)
            val d2 = createRenderable(meshCyl, dm, castShadows = true, receiveShadows = true)
            propSlots.add(PropSlot(sh, body, bm, d1, d2, dm))
        }

        // Pre-allocate 3D Trail Orbs & 3D Particles
        for (i in 0 until TRAIL_POOL) {
            val m = matGlow.createInstance()
            trailMats[i] = m
            trailEntities[i] = createRenderable(meshSphere, m, castShadows = false, receiveShadows = false)
        }
        for (i in 0 until PARTICLE_POOL) {
            val m = matGlow.createInstance()
            particleMats[i] = m
            particleEntities[i] = createRenderable(meshSphere, m, castShadows = false, receiveShadows = false)
        }

        if (headlessWidth > 0 && headlessHeight > 0) {
            swapChain = engine.createSwapChain(headlessWidth, headlessHeight, SwapChainFlags.CONFIG_READABLE)
            resize(headlessWidth, headlessHeight)
        }
    }

    private fun loadMaterial(assetPath: String): Material {
        val bytes = context.assets.open(assetPath).use { it.readBytes() }
        val buf = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buf.put(bytes); buf.flip()
        return Material.Builder().payload(buf, buf.remaining()).build(engine)
    }

    private fun createRenderable(mesh: Mesh3D, mi: MaterialInstance, castShadows: Boolean, receiveShadows: Boolean): Int {
        val e = EntityManager.get().create()
        engine.transformManager.create(e)
        RenderableManager.Builder(1)
            .boundingBox(mesh.bounds)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, mesh.vb, mesh.ib, 0, mesh.indexCount)
            .material(0, mi)
            .castShadows(castShadows)
            .receiveShadows(receiveShadows)
            .culling(false)
            .build(engine, e)
        return e
    }

    private fun swapEntityMesh(entity: Int, mesh: Mesh3D, mi: MaterialInstance) {
        val rm = engine.renderableManager
        val inst = rm.getInstance(entity)
        if (inst != 0) {
            rm.setGeometryAt(inst, 0, RenderableManager.PrimitiveType.TRIANGLES, mesh.vb, mesh.ib, 0, mesh.indexCount)
            rm.setMaterialInstanceAt(inst, 0, mi)
        }
    }

    fun attachSurface(surface: Surface) {
        swapChain?.let { engine.destroySwapChain(it) }
        swapChain = engine.createSwapChain(surface)
    }

    fun detachSurface() {
        swapChain?.let { engine.destroySwapChain(it) }
        swapChain = null
    }

    fun resize(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        viewportW = w
        viewportH = h
        view.viewport = Viewport(0, 0, w, h)
        camera.setProjection(activeLensFov, w.toDouble() / h.toDouble(), 0.2, 80.0, Camera.Fov.VERTICAL)
    }

    fun setPlanarCourse(enabled: Boolean) {
        val changed=planarCourse!=enabled
        if(changed) decorDirty=true
        planarCourse = enabled
        if (enabled && realisticMode) setRealisticMode(false)
        else if(changed && studioOptions.physicsV2.enabled) buildWallLayout(timeline)
    }

    fun setRealisticMode(enabled: Boolean) {
        if (realisticMode == enabled) return
        if (enabled) planarCourse = false
        realisticMode = enabled
        buildWallLayout(timeline)
    }

    private var presetSelection = PresetSelection()
    private var padPreset: PadPreset? = null
    private var ballPreset: BallPreset? = null
    private var backgroundPreset: BackgroundPreset? = null
    fun setPresetSelection(value: PresetSelection) {
        val next = value.normalized()
        if (next == presetSelection) return
        val rebuild = next.pad?.shape != padPreset?.shape
        presetSelection = next
        padPreset = next.pad
        ballPreset = next.ball
        backgroundPreset = next.background
        if (rebuild) buildWallLayout(timeline)
    }

    private var studioOptions = StudioOptions()
    private var physicsCourse:PhysicsCourse?=null
    private var floorCourse:PlanarPhysicsCourse?=null
    private var floorHardware:PlanarHardware.Cache?=null
    private var visualMusic:MusicContactClock.VisualTrack?=null
    private var visualDirector:AdaptiveMusicDirector?=null
    private val planningExecutor=if(asyncPlanning) java.util.concurrent.Executors.newSingleThreadExecutor() else null
    private val planningHandler=if(asyncPlanning) android.os.Handler(android.os.Looper.getMainLooper()) else null
    private var planningTask:java.util.concurrent.Future<*>?=null
    private var planningRevision=0L
    private var planning=false
    private var planningError:String?=null
    var onCourseStateChanged:(()->Unit)?=null
    private data class CourseKey(val timeline:Timeline,val floor:Boolean,val radius:Double,val options:PhysicsOptions)
    private var courseKey:CourseKey?=null
    private data class PlannedCourse(val wall:PhysicsCourse?,val floor:PlanarPhysicsCourse?,val hardware:PlanarHardware.Cache?,val fallback:Boolean=false)
    private val courseCache=LinkedHashMap<CourseKey,PlannedCourse>(4,.75f,true)
    private var adaptiveFallback=false
    private fun cancelPlanning(){
        planningRevision++
        planningTask?.cancel(true);planningTask=null;planning=false
    }
    private fun planV2(tl:Timeline){
        val options=studioOptions.physicsV2
        val key=CourseKey(tl,planarCourse,stableGuideRadius().toDouble(),options.copy(manualZoom=false))
        if(courseKey==key && (planning || physicsCourse!=null || floorCourse!=null))return
        cancelPlanning()
        courseKey=key
        clearPersistentHardware()
        physicsCourse=null;floorCourse=null;persistentHardware=null;floorHardware=null
        planningError=null;adaptiveFallback=false
        visualMusic=null;visualDirector=null
        if(tl.beats.size<2 && (tl.music?.notes?.size?:0)<2)return
        val revision=planningRevision
        fun calculate():PlannedCourse {
            val floor=if(key.floor)PlanarPhysicsCourse.build(tl,key.radius,options) else null
            val weights=DoubleArray(tl.beats.size){tl.impactAt(it)}
            fun wall(o:PhysicsOptions)=MechanicalCourseBuilder.build(tl.beats,key.radius,tl.seed,o,weights,tl.music,tl.pathStyle,tl.pathDesign)
            val primary=if(!key.floor)wall(options) else null
            val fallback=!key.floor && options.adaptiveMusic && primary==null && !PianoContactPlan.isPiano(tl.music)
            val recovered=if(fallback)wall(options.copy(adaptiveMusic=false,musicFirst=true,musicSync=true)) else primary
            return PlannedCourse(recovered,floor,floor?.takeIf{it.adaptive}?.let{PlanarHardware.Cache(it)},fallback && recovered!=null)
        }
        fun apply(result:Result<PlannedCourse>){
            if(revision!=planningRevision)return
            planning=false
            result.onSuccess{plan->
                val (wall,floor,hardware)=plan
                adaptiveFallback=plan.fallback
                if(wall!=null || floor!=null){
                    courseCache[key]=plan
                    while(courseCache.size>4)courseCache.remove(courseCache.keys.first())
                }
                physicsCourse=wall;floorCourse=floor;floorHardware=hardware
                if((options.musicFirst || options.musicSync || options.adaptiveMusic || PianoContactPlan.isPiano(tl.music)) && tl.music!=null && (wall!=null || floor!=null)){
                    val map=tl.music
                    val pads=floor?.let{f->f.pads.filter{f.isImpactPad(f.index(it.time))}.map{it.time}}?:wall?.pads?.map{it.time}.orEmpty()
                    val primary=floor?.let{f->f.pads.filter{f.isScoredImpact(f.index(it.time))}.map{it.time}}?:wall?.musicCues?.filter{it.scored}?.map{it.t}.orEmpty()
                    visualMusic=MusicContactClock.visualTrack(map,primary.toDoubleArray(),pads.toDoubleArray())
                    visualDirector=if(options.adaptiveMusic)AdaptiveMusicDirector(map) else null
                }
                persistentHardware=if(options.musicFirst || options.adaptiveMusic || PianoContactPlan.isPiano(tl.music))wall?.let{PersistentHardware(it)} else null
            }.onFailure{error->
                planningError="Course planning failed: "+(error.message?:error.javaClass.simpleName).take(140)
                android.util.Log.e("BeatBallPhysicsV2","Course planning failed",error)
            }
            decorDirty=true
            android.util.Log.i("BeatBallPhysicsV2",physicsV2Status())
            onCourseStateChanged?.invoke()
        }
        courseCache[key]?.let{apply(Result.success(it));return}
        if(planningExecutor!=null && (options.adaptiveMusic || PianoContactPlan.isPiano(tl.music))){
            planning=true
            onCourseStateChanged?.invoke()
            planningTask=planningExecutor.submit{
                val result=runCatching{calculate()}
                if(!Thread.currentThread().isInterrupted)planningHandler?.post{apply(result)}
            }
        } else apply(runCatching{calculate()})
    }
    private var persistentHardware:PersistentHardware?=null
    private val worldHardware=LinkedHashMap<String,Int>()
    private var physicsHardwareDistance=16.0
    private val physicsCamera=CinematicFraming.Planner()
    private val steadyPhysicsCamera=SteadyPhysicsCamera()
    private val physicsRequested get()=studioOptions.physicsV2.enabled && !planarCourse
    private val floorRequested get()=studioOptions.physicsV2.enabled && planarCourse
    fun physicsV2Ready()=!studioOptions.physicsV2.enabled || if(planarCourse) floorCourse!=null else physicsCourse!=null
    fun physicsV2Status():String=when {
        !studioOptions.physicsV2.enabled -> "Original engine"
        planning -> "Planning music course…"
        planningError!=null -> planningError!!
        floorRequested -> floorCourse?.status() ?: "Planar Physics V2 • load music or choose more contact cues"
        timeline.beats.size<2 && (timeline.music?.notes?.size ?: 0)<2 -> "Physics V2 enabled • load a song"
        physicsCourse==null && PianoContactPlan.isPiano(timeline.music) -> "Piano Wall • no safe exact-onset course; try Planar or a different path"
        physicsCourse==null -> if(studioOptions.physicsV2.adaptiveMusic) "Music Adaptive could not fit a safe wall course; try Planar or turn Adaptive off" else "Physics V2 could not fit a safe course; choose Original or change beat detection"
        adaptiveFallback -> "Wall: standard Music First fallback • Adaptive unavailable • "+physicsCourse!!.status()
        else -> physicsCourse!!.status()
    }
    private var customPropChoices = emptyList<com.pxr.beatball.theme.styles.PropPreset>()
    fun setStudioOptions(value:StudioOptions) {
        if(value==studioOptions) return
        val rebuildPhysics=studioOptions.physicsV2.copy(manualZoom=false)!=value.physicsV2.copy(manualZoom=false)
        val lightingOnly=value.copy(lightingPreset=studioOptions.lightingPreset,
            lightFx=studioOptions.lightFx,lightFxStrength=studioOptions.lightFxStrength)==studioOptions
        studioOptions=value
        if(lightingOnly) {
            if(com.pxr.beatball.theme.styles.LightFxCatalog.find(value.lightFx)==null || value.lightFxStrength<=0) hideLightFx()
            return // effects never rebuild physics or decor
        }
        decorDirty=true
        if(rebuildPhysics) buildWallLayout(timeline)
        customPropChoices=when(value.props.mode) {
            PropMode.RANDOM -> PropCatalog.all
            PropMode.MANUAL -> PropCatalog.all.filter { it.id in value.props.ids }
            else -> emptyList()
        }
        if(value.props.mode==PropMode.AUTO || value.props.mode==PropMode.OFF) hideStudioProps()
        if(!value.wall.active) hideBranding()
    }

    fun setTheme(value: Theme) {
        theme = value
        cameraCtrl = CameraController(timeline, shot.camera ?: theme.camera)
        buildWallLayout(timeline)
    }

    fun setTimeline(value: Timeline) {
        timeline = value
        cameraCtrl = CameraController(value, shot.camera ?: theme.camera)
        buildWallLayout(value)
    }

    /**
     * Generates a strictly downward, non-overlapping 3D wall-mounted course for wall themes:
     * - Guaranteed 3D clearance >= 1.32 units (tubes are 0.78 units long -> ZERO overlap/clipping)
     * - Strictly downward gravity (-Y) on every beat (no inverted upward climbing)
     * - Bounded horizontally in [-1.52, +1.52] so 5-7 stands stay framed on screen (no empty wall gaps!)
     */
    private fun buildWallLayout(tl: Timeline) {
        decorDirty=true
        if(floorRequested || physicsRequested){
            planV2(tl)
            return
        }
        cancelPlanning();courseKey=null;planningError=null
        clearPersistentHardware()
        physicsCourse=null;floorCourse=null;persistentHardware=null;floorHardware=null
        visualMusic=null;visualDirector=null
        val startedNs=System.nanoTime()
        val n=tl.beats.size
        geometricWall=DirectionalPaths.supports(tl.pathStyle) || GenerativePaths.custom(tl.pathStyle,tl.pathDesign)
        geometricPadBeat=Int.MIN_VALUE
        geometricPadSelection=emptyList()
        val preferred=if(geometricWall) {
            val x=FloatArray(n) { (tl.pads[it].x * WORLD_SCALE_X).toFloat() }
            val y=FloatArray(n) { (-tl.pads[it].y * WORLD_SCALE_Y).toFloat() }
            val tilt=FloatArray(n) { i -> if(i+1<n) (-(x[i+1]-x[i])*9.5f).coerceIn(-22f,22f) else 0f }
            WallPathLayout.Layout(x,y,tilt)
        }
        else WallPathLayout.build(tl.beats,tl.pathStyle,tl.seed) { i ->
            val hit=tl.score?.hits?.getOrNull(i)
            val scene=hit?.let { tl.score?.plan?.scenes?.getOrNull(it.section) }
            scene?.path?.takeUnless { it==PathStyle.AUTO } ?: when(hit?.instrument) {
                Instrument.WOOD -> PathStyle.ZIGZAG
                Instrument.STEEL -> PathStyle.WAVE
                Instrument.GLASS -> PathStyle.BRAID
                Instrument.TUBE -> PathStyle.CIRCULAR
                null -> null
            }
        }
        val timing=if(realisticMode && !geometricWall) TimingWallLayout.fit(tl.beats,preferred) { tl.motionAfter(it)==Motion.BOUNCE } else null
        val layout=timing?.layout ?: preferred
        val xs=layout.x; val ys=layout.y; val tilts=layout.tilt
        if (n == 0) {
            wallPadsX = xs; wallPadsY = ys; wallTilts = tilts
            wallGuides = emptyArray(); wallFlights = emptyArray(); wallContacts = emptyArray()
            realisticGuides = emptyArray(); realisticSpins = emptyArray()
            cameraEnvelope = StableWallCamera.Envelope()
            return
        }
        wallPadsX = xs
        wallPadsY = ys
        wallTilts = tilts
        val points = Array(n) { WallMechanics.Point(xs[it], ys[it]) }
        wallGuides = arrayOfNulls(max(0, n - 1))
        var requestedGuides=0
        for (i in n - 2 downTo 0) {
            val motion = tl.motionAfter(i)
            if (motion == Motion.BOUNCE || tl.beats[i+1]-tl.beats[i] < 0.45) continue
            requestedGuides++
            // Existing guides assume a descending slope. Do not put them on arbitrary loop arcs.
            if(geometricWall) continue
            val next = points.getOrNull(i + 2)
            val guide = WallMechanics.Guide(motion, i, points[i], points[i + 1], next)
            // When the geometry cannot fit, keep the musical contact but use an ordinary bounce.
            if (guide.hasClearExit(next, wallGuides.getOrNull(i + 1))) wallGuides[i] = guide
        }
        val contactPoints = Array(n) { PadContact.Point(xs[it], ys[it]) }
        if (realisticMode) {
            // Only retune ordinary pad surfaces when the fixed-gravity impact pair is feasible.
            for (i in 1 until n-1) {
                if (wallGuides.getOrNull(i-1)!=null || wallGuides.getOrNull(i)!=null) continue
                val incoming=RealisticMotion.ballisticVelocity(contactPoints[i-1],contactPoints[i],tl.beats[i]-tl.beats[i-1],true)
                val outgoing=RealisticMotion.ballisticVelocity(contactPoints[i],contactPoints[i+1],tl.beats[i+1]-tl.beats[i],false)
                RealisticMotion.reboundTilt(incoming,outgoing)?.let { tilts[i]=it }
            }
        }
        val radius = stableGuideRadius()
        fun contacts() = Array<PadContact.Pad?>(n) { i ->
            if (wallGuides.getOrNull(i) != null) null
            else PadContact.Pad(contactPoints[i], padShapeAt(i, true), tilts[i], radius)
        }
        fun collisionIndices(i:Int):List<Int> = if(geometricWall)
            VerticalPatterns.nearby(xs,ys,i) else (max(0,i-3)..min(n-1,i+4)).toList()
        fun nearby(i: Int): MountClearance.Nearby? {
            if (!realisticMode) return null
            val hardware = ArrayList<MountClearance.Cylinder>()
            val guides = ArrayList<WallMechanics.Guide>()
            for (j in collisionIndices(i)) {
                wallContacts[j]?.let { hardware.addAll(MountClearance.padHardware(it,padShapeAt(j,true),tilts[j])) }
                wallGuides.getOrNull(j)?.let { g ->
                    hardware.addAll(MountClearance.guideHardware(g,radius))
                    // The current guide and next guide's intended entry are not solid obstacles.
                    // Previous guide envelope is checked separately by flight/refined guide planning.
                    if (j!=i && j!=i+1 && j!=i-1) guides.add(g)
                }
            }
            return MountClearance.Nearby(hardware,guides,radius)
        }
        // Reject a guide whose marble path cuts a nearby solid pad or wall hardware.
        wallContacts = contacts()
        var removed: Boolean
        do {
            removed = false
            for (i in 0 until n - 1) {
            val guide = wallGuides[i] ?: continue
            val obstacles = (max(0,i-2)..min(n-1,i+3)).mapNotNull { wallContacts[it] }
            val extra=nearby(i)
            val blocked = (0..128).any { k ->
                val p = guide.marble(k / 128f, radius, radius)
                val q=PadContact.Point(p.x,p.y)
                obstacles.any { it.clearance(q) < -0.002f } ||
                    (extra != null && extra.clearance(q)<-0.002f)
            }
            if (blocked) {
                wallGuides[i] = null
                // Only this slot changed; rebuilding all N pad contacts here was quadratic.
                wallContacts[i] = PadContact.Pad(contactPoints[i],padShapeAt(i,true),tilts[i],radius)
                removed = true
            }
            }
        } while (realisticMode && removed)
        val kinds=Array(max(0,n-1)){CourseDiagnostics.FlightKind.UNCHECKED_FALLBACK}
        wallFlights = Array(max(0, n - 1)) { i ->
            // Guide traversal never evaluates wallFlights[i]; avoid expensive unused collision planning.
            if (wallGuides[i]!=null) {
                kinds[i]=CourseDiagnostics.FlightKind.GUIDE
                return@Array PadContact.Flight(contactPoints[i],contactPoints[i+1],0f)
            }
            val obstacles = collisionIndices(i).mapNotNull { wallContacts[it] }
            val dt = tl.beats[i+1]-tl.beats[i]
            val extra=nearby(i)
            val physical = if (realisticMode && wallGuides[i] == null)
                RealisticMotion.ballistic(contactPoints[i],contactPoints[i+1],dt,obstacles,wallGuides.getOrNull(i-1),
                    wallContacts[i],wallContacts[i+1],extra) else null
            val flight=physical ?: PadContact.plan(contactPoints[i], contactPoints[i+1], dt,
                wallContacts[i], wallContacts[i+1], obstacles, wallGuides.getOrNull(i-1),extra)
            kinds[i]=when {
                physical!=null -> CourseDiagnostics.FlightKind.BALLISTIC
                flight.checked -> CourseDiagnostics.FlightKind.CHECKED_FALLBACK
                else -> CourseDiagnostics.FlightKind.UNCHECKED_FALLBACK
            }
            flight
        }
        // Fit the next departure to the actual preceding flight, not its hypothetical ballistic velocity.
        // Keep its arrival derivative unchanged so the correction cannot propagate a new jump downstream.
        val rebound=if(realisticMode) ContactRebound.correctCourse(wallFlights,tl.beats,
            {wallGuides[it]!=null},{wallContacts[it]},{i->collisionIndices(i).mapNotNull{wallContacts[it]}},
            ::nearby,{i->wallGuides.getOrNull(i-1)}){i->kinds[i]=CourseDiagnostics.FlightKind.CHECKED_FALLBACK}
            else ContactRebound.Pass(0,0,0)
        android.util.Log.i("BeatBallCourse","reboundCandidates=${rebound.candidates} corrected=${rebound.corrected} unresolved=${rebound.unresolved}")
        var refinedFallback=0
        if (realisticMode) {
            realisticGuides = Array(max(0,n-1)) { i ->
                wallGuides[i]?.let { guide ->
                    val seconds=(tl.beats[i+1]-tl.beats[i]).toFloat()
                    val before=if(i>0 && wallGuides[i-1]==null) ContactRebound.velocity(wallFlights[i-1],tl.beats[i]-tl.beats[i-1],true) else null
                    val after=if(i+1<wallFlights.size && wallGuides[i+1]==null) ContactRebound.velocity(wallFlights[i+1],tl.beats[i+2]-tl.beats[i+1],false) else null
                    val incoming=before?.let{RealisticMotion.Velocity(it.x,it.y)}
                    // A pad at exit is a collision, not a continuous rolling joint.
                    val outgoing=after?.takeIf{wallContacts[i+1]==null}?.let{RealisticMotion.Velocity(it.x,it.y)}
                    val travel = RealisticMotion.GuideTravel(guide,radius,seconds=seconds,incoming=incoming,outgoing=outgoing)
                    val obstacles = collisionIndices(i).mapNotNull { wallContacts[it] }
                    val previous = wallGuides.getOrNull(i-1)
                    val extra=nearby(i)
                    val safe = (0..128).all { k ->
                        val p = travel.point(k/128f)
                        val q=PadContact.Point(p.x,p.y)
                        obstacles.all { it.clearance(q) >= -0.002f } &&
                            (extra == null || extra.clearance(q)>=-0.002f) &&
                            (previous == null || previous.clearance(p) >= 0f)
                    }
                    if (safe) travel else {
                        refinedFallback++
                        RealisticMotion.GuideTravel(guide,radius,lowerBore=false,refineLadder=false,seconds=seconds,incoming=incoming,outgoing=outgoing)
                    }
                }
            }
            // Validate continuous flight-to-guide entry using the actual tangent.
            // Preserve the previous launch derivative so a repaired arrival cannot
            // break an already-corrected pad rebound. Unsolved joints are explicit.
            var guideMatched=0;var guideUnresolved=0
            fun unresolved(i:Int,type:String,position:Float,velocity:Float){
                guideUnresolved++
                if(guideUnresolved<=16)android.util.Log.w("BeatBallCourse","unresolvedJoint index=$i time=${tl.beats[i]} type=$type positionError=$position velocityError=$velocity; exact anchors retained")
            }
            for(i in 1 until realisticGuides.size){
                val travel=realisticGuides[i]?:continue
                val wanted=travel.entryVelocity
                val preceding=realisticGuides[i-1]
                if(preceding!=null){
                    val result=ContactRebound.joinGuides(preceding,travel)
                    if(result!=null){
                        realisticGuides[i-1]=result.first;realisticGuides[i]=result.second;guideMatched++
                    }else{
                        val j=ContactRebound.joint(preceding,travel)
                        unresolved(i,"guide-to-guide",j.positionError,j.velocityError)
                    }
                    continue
                }
                val dt=tl.beats[i]-tl.beats[i-1]
                val f=wallFlights[i-1]
                val v=ContactRebound.velocity(f,dt,true)
                val end=f.at(1f);val start=travel.at(0f)
                val positionError=hypot(hypot(end.x-start.x,end.y-start.y),end.z)
                val velocityError=hypot(v.x-wanted.x,v.y-wanted.y)
                if(positionError>.002f){unresolved(i,"flight-to-guide-position",positionError,velocityError);continue}
                if(velocityError<.05f && f.checked && f.depth==0f){guideMatched++;continue}
                val corrected=ContactRebound.matchBoundary(f,dt,ContactRebound.Velocity(wanted.x,wanted.y),true,
                    collisionIndices(i-1).mapNotNull{wallContacts[it]},wallGuides.getOrNull(i-2),nearby(i-1))
                if(corrected!=null){wallFlights[i-1]=corrected;kinds[i-1]=CourseDiagnostics.FlightKind.CHECKED_FALLBACK;guideMatched++}
                else unresolved(i,"flight-to-guide",positionError,velocityError)
            }
            // Every adjacent interval shares the exact musical anchor. Recheck
            // after reprofiling so a changed neighbour cannot hide a discontinuity.
            var positionFailures=0
            for(i in 1 until wallFlights.size){
                val a=realisticGuides[i-1]?.at(1f)?.let{PadContact.Point(it.x,it.y)}?:wallFlights[i-1].at(1f)
                val b=realisticGuides[i]?.at(0f)?.let{PadContact.Point(it.x,it.y)}?:wallFlights[i].at(0f)
                if(hypot(hypot(a.x-b.x,a.y-b.y),a.z-b.z)>.002f)positionFailures++
            }
            if(positionFailures>0)android.util.Log.e("BeatBallCourse","unresolvedPositionJoints=$positionFailures")
            android.util.Log.i("BeatBallCourse","guideEntryMatched=$guideMatched guideEntryUnresolved=$guideUnresolved positionFailures=$positionFailures")
            var angle = 0f
            var omega: Float? = null
            realisticSpins = Array(max(0,n-1)) { i ->
                RealisticMotion.spin(angle,contactPoints[i],contactPoints[i+1],tl.beats[i+1]-tl.beats[i],radius,realisticGuides[i],omega)
                    .also { angle = it.at(1f) % 360f; omega = it.exitOmega }
            }
        } else {
            realisticGuides = emptyArray(); realisticSpins = emptyArray()
        }
        cameraEnvelope=stableCamera.envelope(tl.beats,::evalWallPathAt,::wallBallAt,geometricWall)
        if(geometricWall) android.util.Log.i("BeatBallCourse","Vertical geometric pattern: bounce-only; upward sections may require authored trajectory fallback")
        val report=CourseDiagnostics.summarize(n,requestedGuides,kinds.asList(),refinedFallback)
        android.util.Log.i("BeatBallCourse",report.logLine(realisticMode,tl.pathStyle.name,tl.seed,
            (System.nanoTime()-startedNs)/1_000_000L))
        timing?.let {
            android.util.Log.i("BeatBallCourse","timingLayout candidates=${it.candidates} feasible=${it.feasible} geometryFallback=${it.fallback}")
        }
        if(report.uncheckedFallback>0)
            android.util.Log.w("BeatBallCourse","Unresolved sampled wall flights: ${report.uncheckedFallback}; exact beat timing retained")
        var peak=0f
        var fast=0
        for(i in wallFlights.indices) {
            if(wallGuides[i]!=null) continue
            val speed=WallBounceTiming.peakSpeed(wallFlights[i],tl.beats[i+1]-tl.beats[i])
            peak=max(peak,speed)
            if(speed>20f) fast++
        }
        android.util.Log.i("BeatBallCourse","wallFlightPeakSpeed=$peak fastIntervals=$fast (world units/sec; guide speed excluded)")
    }

    /** Evaluates raw piecewise-linear wall path position at any time st (used by smooth camera filter). */
    private fun evalWallPathAt(st: Double, out: FloatArray) {
        physicsCourse?.let { c-> val p=c.at(st).p;out[0]=p.x.toFloat();out[1]=p.y.toFloat();return }
        val n = wallPadsX.size
        if (n == 0) { out[0] = 0f; out[1] = 0f; return }
        if (st <= timeline.beats[0]) { out[0] = wallPadsX[0]; out[1] = wallPadsY[0]; return }
        if (st >= timeline.beats[n - 1]) { out[0] = wallPadsX[n - 1]; out[1] = wallPadsY[n - 1]; return }
        val idx = timeline.beatIndex(st).coerceIn(0, n - 2)
        val dt = timeline.beats[idx + 1] - timeline.beats[idx]
        val u = ((st - timeline.beats[idx]) / dt).coerceIn(0.0, 1.0).toFloat()
        out[0] = wallPadsX[idx] + (wallPadsX[idx + 1] - wallPadsX[idx]) * u
        out[1] = wallPadsY[idx] + (wallPadsY[idx + 1] - wallPadsY[idx]) * u
    }

    private val camSample = FloatArray(2)
    private val stableCamera = StableWallCamera()
    private var cameraEnvelope = StableWallCamera.Envelope()

    /** 11-tap raised-cosine (Hann) dolly filter over [t - 0.55s, t + 0.75s]: zero jitter, zero stop-start lurch! */
    private fun smoothWallCameraAt(t: Double, out: FloatArray) {
        var sx = 0f; var sy = 0f; var wSum = 0f
        val t0 = t - 0.55
        val span = 1.30
        val taps = 10
        for (k in 1 until taps) {
            val f = k.toDouble() / taps
            val w = (0.5 - 0.5 * cos(2.0 * PI * f)).toFloat()
            evalWallPathAt(t0 + span * f, camSample)
            sx += camSample[0] * w
            sy += camSample[1] * w
            wSum += w
        }
        if (wSum > 1e-4f) {
            // Very gentle horizontal breathing (14%) + silky-smooth vertical cinema dolly!
            out[0] = (sx / wSum) * 0.14f
            out[1] = (sy / wSum) - 0.35f
        } else {
            out[0] = 0f; out[1] = 0f
        }
    }

    fun setBackground(id: BackgroundId?) { backgroundOverride = id; setAiBackground(null) }

    /** Keep previous wall bound until the new image and material are ready. */
    fun setAiBackground(path: String?): Boolean {
        if(path==aiWallPath) return true
        if(path==null) {
            swapEntityMesh(wallEntity,meshWall,wallMat)
            aiWallInstance?.let { engine.destroyMaterialInstance(it) };aiWallInstance=null
            aiWallTexture?.let { engine.destroyTexture(it) };aiWallTexture=null
            aiWallPath=null
            return true
        }
        var texture: Texture?=null
        var instance: MaterialInstance?=null
        try {
            val bounds=android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds=true }
            android.graphics.BitmapFactory.decodeFile(path,bounds)
            require(bounds.outWidth==1024 && bounds.outHeight==1024)
            val bitmap=requireNotNull(android.graphics.BitmapFactory.decodeFile(path))
            val pixels=IntArray(1024*1024)
            try { bitmap.getPixels(pixels,0,1024,0,0,1024,1024) } finally { bitmap.recycle() }
            val rgba=ByteBuffer.allocateDirect(pixels.size*4).order(ByteOrder.nativeOrder())
            for(p in pixels) {
                rgba.put((p ushr 16).toByte());rgba.put((p ushr 8).toByte());rgba.put(p.toByte());rgba.put(255.toByte())
            }
            rgba.flip()
            val tex=Texture.Builder().width(1024).height(1024).levels(11)
                .sampler(Texture.Sampler.SAMPLER_2D).format(Texture.InternalFormat.SRGB8_A8).build(engine)
            texture=tex
            tex.setImage(engine,0,Texture.PixelBufferDescriptor(rgba,Texture.Format.RGBA,Texture.Type.UBYTE))
            tex.generateMipmaps(engine)
            val mat=aiWallMaterial ?: loadMaterial("materials/ai_wall.filamat").also { aiWallMaterial=it }
            val mi=mat.createInstance()
            instance=mi
            mi.setParameter("albedo",tex,TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR,
                TextureSampler.MagFilter.LINEAR,TextureSampler.WrapMode.REPEAT))
            swapEntityMesh(wallEntity,meshWall,mi)
            aiWallInstance?.let { engine.destroyMaterialInstance(it) }
            aiWallTexture?.let { engine.destroyTexture(it) }
            aiWallInstance=mi;aiWallTexture=tex;aiWallPath=path
            return true
        } catch(e: Exception) {
            instance?.let { engine.destroyMaterialInstance(it) }
            texture?.let { engine.destroyTexture(it) }
            return false
        }
    }
    fun setShot(value: ShotMode) {
        shot = value
        cameraCtrl = CameraController(timeline, shot.camera ?: theme.camera)
    }
    fun setFilter(value: SceneFilter) { filter = value }
    fun setTransition(value: TransitionStyle) { transition = value }

    /** Updates every 3D entity for timestamp t and renders one frame to the active SwapChain. */
    fun renderFrame(t: Double, started: Boolean, frameTimeNanos: Long = System.nanoTime(), playing: Boolean = true): Boolean {
        playingPreview=playing
        val sc = swapChain ?: return false
        if (viewportW <= 0 || viewportH <= 0) return false
        // Never do scene work for a frame Filament has already rejected.
        if (!renderer.beginFrame(sc, frameTimeNanos)) return false
        try {
            updateScene(t, started)
            renderer.render(view)
        } finally { renderer.endFrame() }
        return true
    }

    /** Renders one deterministic frame into the headless SwapChain and copies upright RGBA pixels into outBitmap. */
    fun renderToBitmap(t: Double, started: Boolean, outBitmap: Bitmap, frameTimeNanos: Long) {
        val sc = swapChain ?: error("Headless SwapChain not ready")
        val w = outBitmap.width
        val h = outBitmap.height
        if (w != viewportW || h != viewportH) resize(w, h)
        playingPreview=false
        val byteCount = w * h * 4
        val buf = readBuf?.takeIf { it.capacity() == byteCount }
            ?: ByteBuffer.allocateDirect(byteCount).order(ByteOrder.nativeOrder()).also { readBuf = it }
        buf.clear()

        // Offline output must never reuse a previous bitmap when the GPU rejects a frame.
        // The wall-clock time is for Filament; the caller's media timestamp controls scene animation.
        var accepted=renderer.beginFrame(sc,System.nanoTime())
        var retries=0
        while(!accepted && retries<60) {
            engine.flushAndWait()
            Thread.sleep(10)
            retries++
            accepted=renderer.beginFrame(sc,System.nanoTime())
        }
        check(accepted) { "GPU could not render export frame at $t seconds" }
        try {
            updateScene(t,started)
            renderer.render(view)
            val desc=Texture.PixelBufferDescriptor(buf,Texture.Format.RGBA,Texture.Type.UBYTE)
            renderer.readPixels(0,0,w,h,desc)
        } finally { renderer.endFrame() }
        engine.flushAndWait()
        buf.rewind()
        outBitmap.copyPixelsFromBuffer(buf)
    }

    // Keep wall collision volume and rendered sphere identical throughout the beat.
    private fun stableGuideRadius(): Float =
        (theme.ball.radius * 0.0092f).coerceIn(0.145f, WallMechanics.MAX_BALL_RADIUS)

    private fun padShapeAt(i: Int, wallBounce: Boolean): PadShape {
        padPreset?.let { return it.shape }
        val inst = timeline.score?.hits?.getOrNull(i)?.instrument
        val secGroup = (i / 12) % 4
        return when (inst) {
            Instrument.WOOD, Instrument.STEEL -> PadShape.PIANO_BAR
            Instrument.GLASS -> PadShape.DRUM_DISC
            Instrument.TUBE -> PadShape.NEON_CYLINDER
            null -> if (!wallBounce || secGroup == 0) theme.pad.shape else {
                val mix = arrayOf(theme.pad.shape, PadShape.PIANO_BAR, PadShape.DRUM_DISC, PadShape.NEON_CYLINDER)
                val candidate = mix[secGroup]
                if (candidate == theme.pad.shape) PadShape.BOOMWHACKER else candidate
            }
        }
    }

    /** Foley events from the retained wall guides, not the requested guides that may have been rejected. */
    internal fun mechanicalEvents(offset: Double): List<MechanicalAudio.Event> {
        // Piano score already contains the intended soundtrack. Never add extra metal hits in export.
        if(PianoContactPlan.isPiano(timeline.music))return emptyList()
        if(floorRequested) return floorCourse?.let { course ->
            val director=if(studioOptions.physicsV2.adaptiveMusic)timeline.music?.let{AdaptiveMusicDirector(it)} else null
            course.pads.filter{director?.isQuiet(it.time)!=true && (director==null || course.isScoredImpact(course.index(it.time)))}.map { p ->
                val incoming=course.transfers.getOrNull(course.index(p.time)-1)
                val kind=when(incoming?.mode){
                    PlanarPhysicsCourse.Mode.ROLL,PlanarPhysicsCourse.Mode.CURVED_ROLL,PlanarPhysicsCourse.Mode.CONVEYOR -> MechanicalAudio.Kind.ROLL
                    PlanarPhysicsCourse.Mode.ROTARY,PlanarPhysicsCourse.Mode.WHEEL,PlanarPhysicsCourse.Mode.ELEVATOR -> MechanicalAudio.Kind.TUBE
                    else -> MechanicalAudio.Kind.METAL
                }
                MechanicalAudio.Event(p.time-offset,kind,(p.strength*.68).toFloat())
            }
        }.orEmpty()
        if (physicsRequested) return physicsCourse?.let { course ->
            val director=if(studioOptions.physicsV2.adaptiveMusic)course.musicalMap?.let{AdaptiveMusicDirector(it)} else null
            if(course.musicCues.isNotEmpty()) return course.musicCues.filter { if(director!=null)it.scored && !director.isQuiet(it.t) else it.scored || course.musicalMap?.frameAt(it.t)?.quiet!=true }.map {
                val kind=when(it.kind) {
                    "rail entry" -> MechanicalAudio.Kind.TUBE
                    "rail exit" -> MechanicalAudio.Kind.ROLL
                    "capture" -> MechanicalAudio.Kind.RUNG
                    "release" -> MechanicalAudio.Kind.METAL
                    else -> MechanicalAudio.Kind.METAL
                }
                MechanicalAudio.Event(it.t-offset,kind,(it.strength*.68).toFloat())
            }
            (course.pads.map { MechanicalAudio.Event(it.time-offset,MechanicalAudio.Kind.METAL,.65f) } +
                course.carriers.map { MechanicalAudio.Event(it.start-offset,MechanicalAudio.Kind.METAL,.58f) } +
                course.linear.map { MechanicalAudio.Event(it.start-offset,MechanicalAudio.Kind.METAL,.58f) }).sortedBy { it.time }
        }.orEmpty()
        if (!realisticMode || planarCourse || timeline.beats.size<2) return emptyList()
        val events=ArrayList<MechanicalAudio.Event>()
        fun emit(t: Double,kind: MechanicalAudio.Kind,strength: Float) {
            events.add(MechanicalAudio.Event(t-offset,kind,strength.coerceIn(0f,1f)))
        }
        for(i in timeline.beats.indices) {
            val t=timeline.beats[i]
            val guide=wallGuides.getOrNull(i)
            val strength=timeline.impactAt(i).toFloat()
            if(guide==null) {
                val kind=when(padShapeAt(i,true)) {
                    PadShape.PIANO_BAR -> if(timeline.score?.hits?.getOrNull(i)?.instrument==Instrument.WOOD) MechanicalAudio.Kind.WOOD else MechanicalAudio.Kind.METAL
                    PadShape.DRUM_DISC,PadShape.PLATE -> MechanicalAudio.Kind.METAL
                    PadShape.TUBE,PadShape.BOOMWHACKER,PadShape.NEON_CYLINDER -> MechanicalAudio.Kind.TUBE
                    else -> MechanicalAudio.Kind.GLASS
                }
                emit(t,kind,strength)
                continue
            }
            val travel=realisticGuides.getOrNull(i) ?: continue
            val dt=timeline.beats[i+1]-t
            fun timeAtParameter(p: Float): Double {
                var lo=0f; var hi=1f
                repeat(20) { val mid=(lo+hi)*0.5f; if(travel.parameter(mid)<p) lo=mid else hi=mid }
                return t+dt*(lo+hi)*0.5
            }
            if(guide.motion==Motion.LADDER) {
                for(r in 0..guide.rungCount) emit(timeAtParameter(guide.rungU(r)),MechanicalAudio.Kind.RUNG,strength*.72f)
            } else {
                val start=timeAtParameter(guide.start); val end=timeAtParameter(guide.end)
                val kind=if(guide.motion==Motion.CHUTE) MechanicalAudio.Kind.PIPE else MechanicalAudio.Kind.ROLL
                emit(start,if(guide.motion==Motion.CHUTE) MechanicalAudio.Kind.GLASS else MechanicalAudio.Kind.METAL,strength*.40f)
                var tt=start+0.025
                while(tt<end) {
                    val gain=(0.45+0.4*(tt-start)/(end-start).coerceAtLeast(.01)).toFloat()
                    emit(tt,kind,strength*gain)
                    tt+=0.035
                }
            }
        }
        return events
    }

    private fun wallBallAt(t: Double, out: FloatArray) {
        physicsCourse?.let { c-> val p=c.at(t).p;out[0]=p.x.toFloat();out[1]=p.y.toFloat();out[2]=Z_PAD_FRONT;return }
        val i = timeline.beatIndex(t)
        out[2] = Z_PAD_FRONT
        if (wallPadsX.isEmpty()) { out[0] = 0f; out[1] = 0f; return }
        if (i < 0) {
            val u = max(0.0, (t - (timeline.beats[0] - 0.9)) / 0.9).toFloat()
            out[0] = wallPadsX[0]
            out[1] = wallPadsY[0] + if (realisticMode) RealisticMotion.introHeight((timeline.beats[0]-t).toFloat()) else 2.1f * (1f - u) * (1f - u)
            return
        }
        if (i >= wallPadsX.lastIndex) {
            val after = (t - timeline.beats[i]).coerceIn(0.0, 2.5).toFloat()
            val dir = if (i > 0 && wallPadsX[i] >= wallPadsX[i - 1]) 1f else -1f
            if(realisticMode && i>0){
                val guide=realisticGuides.getOrNull(i-1)
                val dt=timeline.beats[i]-timeline.beats[i-1]
                val incoming=guide?.exitVelocity?.let{ContactRebound.Velocity(it.x,it.y)}
                    ?:ContactRebound.velocity(wallFlights[i-1],dt,true)
                val pad=wallContacts.getOrNull(i)
                val normal=pad?.let{incoming.normal(it)}?:incoming.y
                val impulse=if(normal<0f) -1.55f*normal else 0f
                val vx=incoming.x+impulse*(pad?.nx?:0f)
                val vy=incoming.y+impulse*(pad?.ny?:1f)
                out[0]=wallPadsX[i]+vx*after
                out[1]=wallPadsY[i]+vy*after-.5f*RealisticMotion.GRAVITY*after*after
            }else{
                out[0] = wallPadsX[i] + dir * 1.35f * after
                out[1] = wallPadsY[i] + 2.6f * after - 0.5f * 10.5f * after * after
            }
            return
        }
        val guide = wallGuides.getOrNull(i)
        // A wall impact is instantaneous. The pad may flash/deflect but the ball never waits
        // at the note before starting its next flight. Planning and evaluation share the full dt.
        val u=WallBounceTiming.progress(t,timeline.beats[i],timeline.beats[i+1])
        if (guide != null) {
            val radius = stableGuideRadius()
            val p = realisticGuides.getOrNull(i)?.at(u) ?: guide.marble(u, radius, radius)
            out[0] = p.x; out[1] = p.y
        } else {
            val p = wallFlights[i].at(u)
            out[0] = p.x; out[1] = p.y; out[2] += p.z
        }
    }

    private fun applyStudioLighting(realistic: Boolean): StudioLighting.Profile {
        val quality=presetSelection.backgroundLook.quality
        val fastPreview=!headlessLighting && playingPreview &&
            (quality==com.pxr.beatball.theme.styles.PreviewQuality.SMOOTH ||
                (quality==com.pxr.beatball.theme.styles.PreviewQuality.AUTO && smoothPlayback))
        val ultra=quality==com.pxr.beatball.theme.styles.PreviewQuality.ULTRA
        val level=if(fastPreview) 0 else if(ultra) 2 else 1
        if(previewQualityApplied!=level) {
            previewQualityApplied=level
            view.antiAliasing=View.AntiAliasing.FXAA
            view.setSampleCount(if(ultra) 4 else 1)
            view.setDynamicResolutionOptions(View.DynamicResolutionOptions().apply {
                enabled=fastPreview
                homogeneousScaling=true
                minScale=.90f
                maxScale=1f
                this.quality=View.QualityLevel.MEDIUM
            })
        }
        val profile = StudioLighting.resolve(realistic,headlessLighting,fastPreview,studioOptions.lightingPreset)
        if (lightingProfile == profile) return profile
        lightingProfile = profile
        val lm = engine.lightManager
        val key = lm.getInstance(keyLightEntity)
        val rim = lm.getInstance(rimLightEntity)
        if (key != 0) {
            lm.setIntensity(key,profile.key)
            lm.setDirection(key,profile.keyX,profile.keyY,profile.keyZ)
            lm.setColor(key,profile.keyColor.r,profile.keyColor.g,profile.keyColor.b)
        }
        if (rim != 0) {
            lm.setIntensity(rim,profile.fill)
            lm.setColor(rim,profile.fillColor.r,profile.fillColor.g,profile.fillColor.b)
            val d=profile.fillDirection
            lm.setDirection(rim,d.x,d.y,d.z)
        }
        camera.setExposure(16f,1f/125f,100f*Math.pow(2.0,profile.exposureEv.toDouble()).toFloat())
        iblBundle.indirectLight.setIntensity(profile.indirect)
        val ao = view.ambientOcclusionOptions
        ao.enabled = profile.ao
        ao.radius = profile.aoRadius
        ao.intensity = profile.aoIntensity
        ao.quality = if (realistic && !headlessLighting) View.QualityLevel.LOW else View.QualityLevel.MEDIUM
        view.ambientOcclusionOptions = ao
        val bloom = view.bloomOptions
        bloom.enabled = profile.bloom
        bloom.strength = profile.bloomStrength
        view.bloomOptions = bloom
        view.setShadowType(if (profile.softShadows) View.ShadowType.DPCF else View.ShadowType.PCF)
        view.setSoftShadowOptions(View.SoftShadowOptions().apply {
            penumbraScale = if(profile.softShadows) profile.penumbra else 1f
            penumbraRatioScale = if(profile.softShadows) profile.penumbraRatio else 1f
        })
        return profile
    }

    private fun hideLightFx() {
        if(lightFxVisible) {
            scene.removeEntity(lightFxEntity)
            scene.removeEntity(lightFxPoint)
            lightFxVisible=false
        }
    }
    private fun updateLightFx(t:Double,pulse:Float,centerX:Float,centerY:Float,
        bx:Float,by:Float,bz:Float,radius:Float,hasBall:Boolean) {
        val fx=com.pxr.beatball.theme.styles.LightFxCatalog.find(studioOptions.lightFx)
        val strength=studioOptions.lightFxStrength.coerceIn(0,100)/100f
        if(fx==null || strength<=0f || (fx.ballLocal && !hasBall)) {hideLightFx();return}
        if(lightFxEntity==0) {
            val mat=loadMaterial("materials/light_fx.filamat")
            lightFxMaterial=mat
            val mi=mat.createInstance()
            lightFxInstance=mi
            lightFxEntity=createRenderable(meshWall,mi,false,false)
            lightFxPoint=EntityManager.get().create()
            engine.transformManager.create(lightFxPoint)
            LightManager.Builder(LightManager.Type.POINT)
                .color(1f,1f,1f).intensity(0f).falloff(3.5f).castShadows(false)
                .build(engine,lightFxPoint)
        }
        val time=if(t.isFinite()) t.coerceAtLeast(0.0)*fx.speed else 0.0
        val beat=if(pulse.isFinite()) pulse.coerceIn(0f,1f) else 0f
        val mi=requireNotNull(lightFxInstance)
        val col=fx.primary
        val alt=fx.secondary
        mi.setParameter("fx",fx.mode.toFloat(),(time%600.0).toFloat(),beat,strength*0.92f)
        mi.setParameter("primary",srgb(Color.red(col)),srgb(Color.green(col)),srgb(Color.blue(col)))
        mi.setParameter("secondary",srgb(Color.red(alt)),srgb(Color.green(alt)),srgb(Color.blue(alt)))
        if(fx.ballLocal) {
            val half=(radius*4.3f).coerceIn(.80f,2.4f)
            // Behind the marble center: opaque geometry depth-occludes the light pattern.
            setTransform(lightFxEntity,bx,by,bz-radius*.65f,0f,0f,0f,half/36f,half/36f,1f)
        } else {
            // World-space emissive projection in front of the wall and behind hardware.
            setTransform(lightFxEntity,centerX,centerY,.025f,0f,0f,0f,4.8f/36f,6.8f/36f,1f)
        }
        val phase=(time%600.0).toFloat()
        val lx=if(fx.ballLocal) bx+cos(phase)*radius*2.1f else centerX+sin(phase*.8f)*2.1f
        val ly=if(fx.ballLocal) by+sin(phase)*radius*2.1f else centerY+cos(phase*.6f)*2.8f
        setTransform(lightFxPoint,lx,ly,if(fx.ballLocal) bz+.55f else Z_PAD_FRONT+.8f,0f,0f,0f,1f,1f,1f)
        val lm=engine.lightManager
        val inst=lm.getInstance(lightFxPoint)
        if(inst!=0) {
            val mix=(sin(phase*.65f)*.5f+.5f)
            lm.setColor(inst,
                srgb(Color.red(col))*(1f-mix)+srgb(Color.red(alt))*mix,
                srgb(Color.green(col))*(1f-mix)+srgb(Color.green(alt))*mix,
                srgb(Color.blue(col))*(1f-mix)+srgb(Color.blue(alt))*mix)
            val reactiveOnly=fx.mode in 11..15 || fx.mode in 21..25
            lm.setIntensity(inst,5200f*fx.light*strength*(if(reactiveOnly) beat else .34f+.66f*beat))
        }
        if(!lightFxVisible) {
            scene.addEntity(lightFxEntity)
            scene.addEntity(lightFxPoint)
            lightFxVisible=true
        }
    }

    private fun updateBackgroundSurface(cx: Float,cy: Float,style: BackgroundAppearance.Style,
                                        a: Int,b: Int,accent: Int,pulse: Float) {
        val wallX=BackgroundAppearance.wallCenter(cx)
        val wallY=BackgroundAppearance.wallCenter(cy)
        setTransform(wallEntity,wallX,wallY,0f,0f,0f,0f,2f,2f,1f)
        // AI texture has its own repeat sampler. Avoid updating an inactive procedural material.
        if(aiWallPath!=null) return
        if(wallOriginX!=wallX || wallOriginY!=wallY) {
            wallOriginX=wallX;wallOriginY=wallY
            wallMat.setParameter("wallOffset",BackgroundAppearance.uvOffset(wallX),BackgroundAppearance.uvOffset(wallY))
        }
        val look=presetSelection.backgroundLook
        wallMat.setParameter("wallLook",look.scale/100f,(look.rotation*Math.PI/180).toFloat(),look.brightness/100f,look.contrast/100f)
        wallMat.setParameter("wallDetail",look.sharpness/100f,look.glow/100f,look.depth/100f,look.sharpness/100f)
        val custom=backgroundPreset
        if(custom!=null) wallMat.setLit(custom.a,custom.b,custom.accent,metallic=custom.metallic,
            roughness=custom.roughness,clearCoat=custom.clearCoat,reflectance=.38f,
            emissiveColor=custom.accent,emissiveStrength=custom.pulseStrength,
            patternMode=custom.mode,patternScale=custom.scale*2f,pulse=pulse)
        else wallMat.setLit(a,b,accent,metallic=.02f,roughness=style.rough,clearCoat=style.coat,
            reflectance=.38f,patternMode=style.mode,patternScale=style.scale*2f,pulse=pulse)
    }

    private fun updateScene(t: Double, started: Boolean) {
        val lens=if(studioOptions.camera.active) studioOptions.camera.lensFov else 38.0
        if(activeLensFov!=lens) {
            activeLensFov=lens
            camera.setProjection(lens,viewportW.toDouble()/viewportH.coerceAtLeast(1),.2,80.0,Camera.Fov.VERTICAL)
        }
        val score = timeline.score
        val lab=if(physicsRequested) physicsCourse else null
        val floor=if(floorRequested) floorCourse else null
        val floorPose=floor?.at(t)
        val hasBeats = if(floorRequested) floor!=null else if(physicsRequested) lab!=null else timeline.beats.size>=2
        val bi = if (hasBeats) timeline.beatIndex(t) else -1
        val section = if(lab!=null && studioOptions.physicsV2.steady) score?.hits?.firstOrNull()?.section ?: 0
            else if (score != null && hasBeats) score.hits[max(0, bi)].section else BackgroundSequence.section(bi)
        val plannedScene = score?.plan?.scenes?.getOrNull(section)

        val activeBg=BackgroundAppearance.resolve(backgroundOverride,
            plannedScene?.let{BackgroundId.valueOf(it.floor.name)},theme.background,section)
        val backgroundStyle=BackgroundAppearance.of(activeBg)
        val plannedPalette=plannedScene?.palette?.takeIf{BackgroundAppearance.usePlanPalette(backgroundOverride,true)}
        val skyColor=backgroundPreset?.a ?: plannedPalette?.sky ?: backgroundStyle.a
        val tileA=plannedPalette?.tileA ?: backgroundStyle.a
        val tileB=plannedPalette?.tileB ?: backgroundStyle.b
        val accent=plannedScene?.palette?.accent ?: theme.accent
        val wallAccent=plannedPalette?.accent ?: backgroundStyle.accent

        // Background changes materials only. Course orientation is an explicit independent setting.
        val isCeramicFloor = planarCourse
        val wallBounce = !planarCourse
        val studio = applyStudioLighting(wallBounce && realisticMode)

        if(clearSky!=skyColor) {
            clearSky=skyColor
            val clear=renderer.clearOptions
            clear.clear=true
            clear.clearColor=floatArrayOf(srgb(Color.red(skyColor)),srgb(Color.green(skyColor)),srgb(Color.blue(skyColor)),1f)
            renderer.clearOptions=clear
        }

        if (!hasBeats) {
            setBallVisible(-1)
            hideAllPools()
            val d=11.4/zoom.coerceIn(.75f,1.25f)
            val pose=CinematicFraming.Pose(0.0,0.0,StableWallCamera.TARGET_Z,d)
            camera.lookAt(pose.eyeX,pose.eyeY,pose.eyeZ,pose.x,pose.y,pose.z,0.0,1.0,0.0)
            if(studioOptions.camera.active) applyStudioCamera(0.0,0.0,11.4,1.25,1.8,.65)
            updateBackgroundSurface(0f,0f,backgroundStyle,tileA,tileB,wallAccent,0f)
            updateLightFx(t,0f,0f,0f,0f,0f,Z_PAD_FRONT,.25f,false)
            updateBranding(0f,0f,0f)
            if(studioOptions.props.mode!=PropMode.AUTO) updateStudioProps(0f,0f,0.0)
            return
        }

        val since = if (bi >= 0) t - timeline.beats[bi] else 9.0
        val lastPhysical=if(lab?.advanced==true) lab.lastContact(t) else null
        val capture=if(lab?.advanced==true) lab.lastCapture(t) else null
        val musicCue=lab?.lastMusicCue(t)?.takeIf{!studioOptions.physicsV2.adaptiveMusic || it.scored}
        val floorHit=floor?.pads?.getOrNull(floor.index(t))?.takeIf{!floor.adaptive || floor.isScoredImpact(floor.index(t))}
        val pianoSync=PianoContactPlan.isPiano(timeline.music)
        val adaptiveQuiet=(studioOptions.physicsV2.adaptiveMusic || pianoSync) && timeline.music?.let{m->m.frameAt(t)?.quiet==true || m.silence.any{if(pianoSync)t>=it.start && t<it.end else t in it.start..it.end}}==true
        val pulse = if(adaptiveQuiet)0.0 else if(floor!=null) {
            if(timeline.music?.frameAt(t)?.quiet==true)0.0
            else floorHit?.let{it.strength*exp(-(t-it.time).coerceAtLeast(0.0)*12.0)}?:0.0
        } else if(lab?.musicalMap?.frameAt(t)?.quiet==true) 0.0 else if(pianoSync && lab!=null && musicCue==null)0.0 else if(musicCue!=null) musicCue.strength*exp(-(t-musicCue.t).coerceAtLeast(0.0)*12.0) else if(lab?.advanced==true) max(lastPhysical?.let { exp(-(t-it.time).coerceAtLeast(0.0)*7.0)*(if(it.beat>=0) timeline.impactAt(it.beat) else .65) } ?: 0.0,
            capture?.let { .58*exp(-(t-it.start).coerceAtLeast(0.0)*7.0) } ?: 0.0)
            else exp(-since * 7.0) * timeline.impactAt(bi)
        val secondaryPulse=if(timeline.music?.quietAt(t)==true)0f else visualMusic?.pulse(t)?:0f
        val visualPulse=max(pulse.toFloat(),secondaryPulse*.65f)
        val autoZoom=if(studioOptions.physicsV2.manualZoom || studioOptions.camera.active)zoom else zoom/(visualDirector?.cameraScale(t)?:1f)
        val compression = timeline.compressionAt(bi, since)
        if (floorPose==null && lab==null) {
            if (planarCourse) PlanarContact.at(timeline,t,ballPos)
            else if(wallPadsX.size!=timeline.beats.size) timeline.ballAt(t,ballPos)
        }

        val wantClearPipe = wallBounce && realisticMode
        if (clearPipeLook != wantClearPipe) {
            clearPipeLook = wantClearPipe
            pipeGlassMat.setGlass(0xffd8eef8.toInt(), 0xff8ce8ff.toInt(),
                roughness = if (wantClearPipe) 0.045f else 0.16f,
                transmission = if (wantClearPipe) 0.96f else 0.80f,
                ior = 1.46f, clearCoat = 0.95f, swirlMode = 0f, pulse = 0f)
        }
        val scaleX = if (wallBounce) WORLD_SCALE_X else WORLD_SCALE
        val scaleY = if (wallBounce) WORLD_SCALE_Y else WORLD_SCALE
        // Ensure ALL path styles fall naturally DOWNWARD (-Y in 3D) in wall-mounted mode!
        val isDownwardLayout = timeline.pathStyle in listOf(PathStyle.FALL_ZIGZAG, PathStyle.CASCADE, PathStyle.ORBIT_DROP,
            PathStyle.PENDULUM,PathStyle.DOUBLE_STEP,PathStyle.PINBALL_BOUNCE)
        val ySign = if (wallBounce && !isDownwardLayout) 1f else -1f

        val bx: Float
        val by: Float
        val bz: Float
        if(floorPose!=null) {
            bx=floorPose.x.toFloat();by=floorPose.y.toFloat();bz=Z_PAD_FRONT+floorPose.lift.toFloat()
        } else if (wallBounce && (lab!=null || wallPadsX.size == timeline.beats.size)) {
            wallBallAt(t, wallBall)
            bx = wallBall[0]; by = wallBall[1]; bz = wallBall[2]
        } else {
            bx = (ballPos.x * scaleX).toFloat()
            by = (ballPos.y * scaleY * ySign).toFloat()
            bz = Z_PAD_FRONT + ballPos.z.toFloat()
        }

        // Buttery-smooth C2 Hann-filtered dolly camera: zero horizontal zigzag jerk, zero vertical stop-start lurch!
        val cx: Float
        val cy: Float
        if(floor!=null) {
            var sx=0.0;var sy=0.0;var total=0.0
            for(k in 1 until 20) {
                val u=k/20.0;val w=.5-.5*cos(2*PI*u);val p=floor.at(t-.45+.9*u)
                sx+=p.x*w;sy+=p.y*w;total+=w
            }
            cx=(sx/total).toFloat();cy=(sy/total).toFloat()
        } else if(lab!=null) {
            val pose=physicsCamera.at(t,1f,1f,viewportW.toDouble()/viewportH.coerceAtLeast(1),stableGuideRadius(),::wallBallAt)
            cx=pose.x.toFloat();cy=pose.y.toFloat()
        } else if (wallBounce && wallPadsX.size == timeline.beats.size) {
            cx = if(geometricWall) stableCamera.targetX(t,::evalWallPathAt).toFloat() else 0f
            cy = stableCamera.targetY(t,::evalWallPathAt).toFloat()
        } else {
            // Follow the actual planar pad sequence, not the old curved guide trajectory.
            var sx=0.0;var sy=0.0;var total=0.0
            for(k in 1 until 24) {
                val u=k/24.0
                val w=0.5-0.5*cos(2.0*PI*u)
                PlanarContact.at(timeline,t-0.65+1.5*u,samplePos)
                sx+=samplePos.x*w;sy+=samplePos.y*w;total+=w
            }
            cx = (sx/total*scaleX).toFloat()
            cy = (sy/total*scaleY*ySign).toFloat()
        }

        // Never let a theme scene change zoom or camera pose in the middle of a course.
        val framing = if (shot == ShotMode.THEME) {
            timeline.score?.plan?.scenes?.firstOrNull()?.framing?.scale ?: 1f
        } else shot.scale
        // Respect Smooth mode & Dynamic shot: rock-steady tripod/dolly by default (zero dizzy shake or zoom-punch!)
        val shake = 0f
        val dist = (11.6f / (zoom * framing)).coerceIn(6.4f, 22f)

        // Elegant 3/4 studio dolly angle: clear 3D wall depth & brackets without any camera wobble
        val eyeX = cx + shake + if (isCeramicFloor) 0.65f else -2.25f
        val eyeY = cy + if (isCeramicFloor) -4.4f else 3.35f
        val eyeZ = dist * if (isCeramicFloor) 1.0f else 0.96f
        var decorX=cx;var decorY=cy
        if(floor!=null) {
            // Floor coordinate +Z is height; use a stable oblique view along the direction of travel.
            val d=7.1/autoZoom.coerceIn(.5f,3f)
            val targetZ=Z_PAD_FRONT.toDouble()
            physicsHardwareDistance=d
            camera.lookAt(cx.toDouble()+.55*d,cy.toDouble()-.52*d,targetZ+.78*d,
                cx.toDouble(),cy.toDouble(),targetZ,0.0,1.0,0.0)
        } else if(lab!=null && studioOptions.physicsV2.manualZoom) {
            val pose=ManualPhysicsCamera.at(lab,t,zoom,StableWallCamera.TARGET_Z)
            physicsHardwareDistance=pose.distance
            val p=StudioCamera.pose(studioOptions.camera.copy(autoFrame=false,zoom=100,distance=100),pose.x,pose.y,pose.z,pose.distance,viewportW.toDouble()/viewportH.coerceAtLeast(1),0.0,0.0,0.0,1.0,1.5)
            camera.lookAt(p.eye.x,p.eye.y,p.eye.z,p.target.x,p.target.y,p.target.z,p.up.x,p.up.y,p.up.z)
            decorX=pose.x.toFloat();decorY=pose.y.toFloat()
        } else if(lab!=null && !studioOptions.camera.active) {
            val aspect=viewportW.toDouble()/viewportH.coerceAtLeast(1)
            val pose=if(studioOptions.physicsV2.steady) steadyPhysicsCamera.at(lab,t,autoZoom,framing,aspect,stableGuideRadius(),::wallBallAt,studioOptions.physicsV2.compact)
                else physicsCamera.at(t,autoZoom,framing,aspect,stableGuideRadius(),::wallBallAt)
            camera.lookAt(pose.eyeX,pose.eyeY,pose.eyeZ,pose.x,pose.y,pose.z,0.0,1.0,0.0)
            decorX=pose.x.toFloat();decorY=pose.y.toFloat()
        } else if (studioOptions.camera.active) {
            val o=studioOptions.camera
            // Deterministic local Hann track; no frame-history or global worst-case zoom-out.
            val span=1.7-.011*o.follow.coerceIn(0,100)
            val lead=(o.lookAhead.coerceIn(0,100)-50)*.009
            var sx=0.0;var sy=0.0;var total=0.0
            for(k in 1 until 20) {
                val u=k/20.0;val w=.5-.5*cos(2*PI*u)
                val st=t+lead+span*(u-.5)
                if(wallBounce) {evalWallPathAt(st,camSample);sx+=camSample[0]*w;sy+=camSample[1]*w}
                else {PlanarContact.at(timeline,st,samplePos);sx+=samplePos.x*scaleX*w;sy+=samplePos.y*scaleY*ySign*w}
                total+=w
            }
            val follow=o.follow.coerceIn(0,100)/100.0
            val tx=cx*(1-follow)+(sx/total)*follow
            val ty=cy*(1-follow)+(sy/total-.2)*follow
            decorX=tx.toFloat();decorY=ty.toFloat()
            // Local envelope bounds current ball and next/previous contacts, not the entire song.
            var ex=abs(bx-tx)+.16;var ey=abs(by-ty)+.16;var ez=abs(bz-StableWallCamera.TARGET_Z)
            for(k in 0..6) {
                val st=t-.25+.65*k/6
                if(wallBounce) {
                    wallBallAt(st,studioCameraSample)
                    ex=max(ex,abs(studioCameraSample[0]-tx));ey=max(ey,abs(studioCameraSample[1]-ty))
                    ez=max(ez,abs(studioCameraSample[2]-StableWallCamera.TARGET_Z))
                } else {
                    PlanarContact.at(timeline,st,samplePos)
                    ex=max(ex,abs(samplePos.x*scaleX-tx));ey=max(ey,abs(samplePos.y*scaleY*ySign-ty))
                    ez=max(ez,abs(Z_PAD_FRONT+samplePos.z-StableWallCamera.TARGET_Z))
                }
            }
            applyStudioCamera(tx,ty,(11.6/framing.coerceAtLeast(.15f)).coerceIn(6.4,22.0),ex.coerceAtLeast(.7),ey.coerceAtLeast(1.1),ez.coerceAtLeast(.45))
        } else if (wallBounce) {
            val d=stableCamera.distance(cameraEnvelope,zoom,framing,viewportW.toDouble()/viewportH.coerceAtLeast(1),stableGuideRadius())
            val pose=CinematicFraming.Pose(cx.toDouble(),cy.toDouble(),StableWallCamera.TARGET_Z,d)
            camera.lookAt(pose.eyeX,pose.eyeY,pose.eyeZ,pose.x,pose.y,pose.z,0.0,1.0,0.0)
        } else {
            camera.lookAt(
                eyeX.toDouble(), eyeY.toDouble(), eyeZ.toDouble(),
                (cx + shake).toDouble(), cy.toDouble(), 0.52,
                0.0, 1.0, 0.0
            )
        }

        updateBackgroundSurface(decorX,decorY,backgroundStyle,tileA,tileB,wallAccent,visualPulse)
        updateBranding(decorX,decorY,visualPulse)

        // Update 3D Marble
        val ballRadius = stableGuideRadius()
        val ballMatType = ballPreset?.materialType ?: plannedScene?.marble?.let { m ->
            when (m) {
                MarbleLook.POKE -> BallMaterial.POKE
                MarbleLook.SWIRL -> BallMaterial.SWIRL
                MarbleLook.RUBY -> BallMaterial.RUBY
                MarbleLook.GLASS -> BallMaterial.GLASS
                MarbleLook.EMBER_GLASS -> BallMaterial.EMBER_GLASS
                MarbleLook.RAINBOW -> BallMaterial.RAINBOW_MARBLE
                else -> BallMaterial.GLOSSY
            }
        } ?: theme.ball.material

        val useGlass = ballMatType in listOf(BallMaterial.GLASS, BallMaterial.RUBY, BallMaterial.EMBER_GLASS, BallMaterial.RAINBOW_MARBLE, BallMaterial.CRYSTAL)
        val customBall = ballPreset
        val useCrystalMesh = if (customBall != null) wallBounce && !realisticMode && customBall.shape == BallShape.DIAMOND
            else wallBounce && !realisticMode && (ballMatType == BallMaterial.RUBY || theme.ball.shape == BallShape.DIAMOND)
        val chosenBall = when {
            useCrystalMesh -> ballCrystalEntity
            useGlass -> ballGlassEntity
            else -> ballLitEntity
        }
        setBallVisible(chosenBall)

        val squash = 1f
        val stretch = 1f
        // Gentle, natural physical rolling spin proportional to horizontal motion (no frantic 3-axis tumbling!)
        val rollDeg = if(lab!=null) lab.spin(t) else if (wallBounce && realisticMode) {
            when {
                bi < 0 -> 0f
                bi >= timeline.beats.lastIndex -> realisticSpins.lastOrNull()?.at(1f) ?: 0f
                else -> {
                    val dt = timeline.beats[bi+1]-timeline.beats[bi]
                    val u = ((t-timeline.beats[bi])/dt).coerceIn(0.0,1.0).toFloat()
                    realisticSpins.getOrNull(bi)?.at(u) ?: 0f
                }
            }
        } else (-bx * 48f) % 360f
        if (wallBounce) {
            setTransform(
                chosenBall,
                bx, by, bz,
                0f, 0f, rollDeg,
                ballRadius * stretch, ballRadius * squash, ballRadius * stretch
            )
        } else {
            setTransform(
                chosenBall,
                bx, by, bz + ballRadius * squash,
                floorPose?.let{Math.toDegrees(it.spinX).toFloat()%360f} ?: ((by * 42f) % 360f),
                floorPose?.let{Math.toDegrees(it.spinY).toFloat()%360f} ?: ((-bx * 42f) % 360f), 0f,
                ballRadius * stretch, ballRadius * stretch, ballRadius * squash
            )
        }

        updateLightFx(t,if(started) visualPulse else 0f,decorX,decorY,bx,by,
            if(wallBounce) bz else bz+ballRadius,ballRadius,true)

        if (customBall != null) {
            if (chosenBall == ballGlassEntity || chosenBall == ballCrystalEntity) {
                val gm = if (chosenBall == ballCrystalEntity) ballCrystalMat else ballGlassMat
                gm.setGlass(customBall.colors[0], customBall.glowColor,
                    roughness=customBall.roughness,transmission=customBall.transmission,
                    ior=customBall.ior,clearCoat=customBall.clearCoat,swirlMode=customBall.patternMode,
                    pulse=pulse.toFloat(),realisticFinish=wallBounce && realisticMode,
                    presetEmission=customBall.emissiveStrength)
            } else {
                ballLitMat.setLit(customBall.colors[0], customBall.colors[1], customBall.glowColor,
                    metallic=customBall.metallic,roughness=customBall.roughness,clearCoat=customBall.clearCoat,
                    reflectance=.65f,emissiveColor=customBall.glowColor,
                    emissiveStrength=customBall.emissiveStrength*(.2f+.8f*pulse.toFloat()),
                    patternMode=customBall.patternMode,patternScale=customBall.patternScale,pulse=pulse.toFloat())
            }
        } else if (chosenBall == ballGlassEntity || chosenBall == ballCrystalEntity) {
            val gm = if (chosenBall == ballCrystalEntity) ballCrystalMat else ballGlassMat
            val swirlMode = when (ballMatType) {
                BallMaterial.GLASS -> 1f
                BallMaterial.RAINBOW_MARBLE -> 2f
                BallMaterial.RUBY, BallMaterial.EMBER_GLASS -> 3f
                else -> 0f
            }
            val glassCol = when (ballMatType) {
                BallMaterial.RUBY -> 0xffff3878.toInt()
                BallMaterial.EMBER_GLASS -> 0xffff541c.toInt()
                BallMaterial.RAINBOW_MARBLE -> 0xfff4faff.toInt()
                else -> 0xffeef6ff.toInt()
            }
            val trans = when (ballMatType) {
                BallMaterial.RUBY -> 0.68f
                BallMaterial.EMBER_GLASS -> 0.58f
                else -> 0.90f
            }
            gm.setGlass(
                glassCol, accent,
                roughness = if (wallBounce && realisticMode) 0.045f else if (useCrystalMesh) 0.06f else 0.03f,
                transmission = if (wallBounce && realisticMode) min(trans,0.76f) else trans,
                ior = 1.52f, clearCoat = if (wallBounce && realisticMode) 0.55f else 1.0f,
                swirlMode = swirlMode, pulse = pulse.toFloat(),
                realisticFinish = wallBounce && realisticMode
            )
        } else {
            val bMode = when (ballMatType) {
                BallMaterial.POKE -> 7f
                BallMaterial.SWIRL -> 8f
                BallMaterial.FLAME, BallMaterial.LAVA, BallMaterial.MOLTEN -> 9f
                else -> 0f
            }
            val bCol = theme.ball.colors.firstOrNull() ?: 0xffdde6f2.toInt()
            val bCol2 = theme.ball.colors.getOrElse(1) { accent }
            val isMetalBall = ballMatType == BallMaterial.GLOSSY || ballMatType == BallMaterial.PEARL
            ballLitMat.setLit(
                bCol, bCol2, theme.ball.glow,
                metallic = if (wallBounce && realisticMode) {
                    if (ballMatType==BallMaterial.GLOSSY) 0.12f else 0.04f
                } else if (isMetalBall) 0.85f else 0.12f,
                roughness = if (wallBounce && realisticMode) 0.12f else if (isMetalBall) 0.16f else 0.18f,
                clearCoat = if (wallBounce && realisticMode) 0.48f else 0.90f,
                reflectance = if (wallBounce && realisticMode) 0.52f else 0.7f,
                patternMode = bMode, pulse = pulse.toFloat()
            )
        }

        if(floor!=null) {
            renderFloorPhysics(floor,t,decorX,decorY,accent)
            for(slot in propSlots) setPropInScene(slot,false)
            if(studioOptions.props.mode!=PropMode.AUTO) updateStudioProps(decorX,decorY,pulse) else hideStudioProps()
            updateTrailAndParticles3D(t,-1,started,accent,false,scaleX,scaleY,ySign)
            return
        }
        if(lab!=null) {
            renderPhysicsV2(lab,t,decorX,decorY,accent)
            for(slot in propSlots) setPropInScene(slot,false)
            if(studioOptions.props.mode!=PropMode.AUTO) updateStudioProps(decorX,decorY,pulse) else hideStudioProps()
            updateTrailAndParticles3D(t,-1,started,accent,true,scaleX,scaleY,ySign)
            return
        }

        // Update Visible 3D Pads + Wall-Mounted Rear Rods + Flush Wall Sockets
        val first = max(0, max(bi, 0) - 6)
        val last = min(timeline.beats.lastIndex, max(bi, 0) + 16)
        var slotIdx = 0
        // Reset dynamic impact point light (OFF until active hit pad turns it ON!)
        val lm = engine.lightManager
        val hitLightInst = lm.getInstance(hitLightEntity)
        if (hitLightInst != 0) lm.setIntensity(hitLightInst, 0f)

        // Loops can bring older and later pads back into the same visible area.
        val visiblePads:Iterable<Int> = if(wallBounce && geometricWall) {
            if(geometricPadBeat!=bi) {
                geometricPadBeat=bi
                val current=bi.coerceIn(0,timeline.beats.lastIndex)
                val next=(current+1).coerceAtMost(timeline.beats.lastIndex)
                val mid=(timeline.beats[current]+timeline.beats[next])*.5
                val mx=stableCamera.targetX(mid,::evalWallPathAt).toFloat()
                val my=stableCamera.targetY(mid,::evalWallPathAt).toFloat()
                val padCount=min(timeline.beats.size,min(wallPadsX.size,wallPadsY.size))
                geometricPadSelection=(0 until padCount).sortedBy {
                    if(it==current || it==next) -1f else hypot(wallPadsX[it]-mx,wallPadsY[it]-my)
                }.take(PAD_POOL).sorted()
            }
            geometricPadSelection
        } else first..last
        for (i in visiblePads) {
            if (slotIdx >= PAD_POOL) break
            // NO BLOCKING SOLID BASE where a Ladder, Slider (RAIL) or Hollow Glass Pipe (CHUTE) starts!
            // The marble lands directly on the ladder/slider top step or enters the open hollow pipe mouth (zero pass-through!).
            if (wallBounce && wallGuides.getOrNull(i) != null) continue

            val pad = timeline.pads[i]
            val px = if (wallBounce && i < wallPadsX.size) wallPadsX[i] else (pad.x * scaleX).toFloat()
            val py = if (wallBounce && i < wallPadsY.size) wallPadsY[i] else (pad.y * scaleY * ySign).toFloat()
            if (!(wallBounce && geometricWall) && (abs(px - cx) > 8.5f || abs(py - cy) > 12.0f)) continue

            val slot = padSlots[slotIdx++]
            val age = t - timeline.beats[i]
            val strength = timeline.impactAt(i)
            val sp = if (age >= 0.0 && age < 0.42) exp(-age * 9.5) * cos(age * 24.0) * strength else 0.0
            // Instant FULL LIGHT on landing (1.0), then cleanly turns OFF after ~0.26s!
            val flash = if (age >= 0.0 && age < 0.28) {
                (exp(-age * 7.8) * (1.0 - (age / 0.28).pow(3.0))).toFloat().coerceIn(0f, 1f)
            } else 0f

            val shape = padShapeAt(i, wallBounce)
            ensurePadMesh(slot, shape)

            val rotDeg = if (wallBounce && i < wallTilts.size) {
                wallTilts[i]
            } else {
                (-pad.rotation * 180.0 / PI).toFloat()
            }
            val palette = padPreset?.colors ?: theme.pad.colors
            val padCol = palette[Math.floorMod(pad.colorIndex, palette.size)]
            val recoil = (sp * 0.065).toFloat()

            val contact = if (wallBounce) wallContacts.getOrNull(i) else null
            val deflection = if (realisticMode && wallBounce) RealisticMotion.deflection(age,strength) else 0f
            val mpx = (contact?.centerX ?: px) - (contact?.nx ?: 0f)*deflection
            val mpy = (contact?.centerY ?: py) - (contact?.ny ?: 0f)*deflection
            val recoilZ = if (wallBounce) 0f else -PlanarContact.frontHeight(shape)
            if (i == bi && flash > 0.01f && hitLightInst != 0) {
                setTransform(hitLightEntity, px, py + 0.10f, Z_PAD_FRONT + 0.42f, 0f, 0f, 0f, 1f, 1f, 1f)
                lm.setColor(hitLightInst, srgb(Color.red(padCol)).coerceAtLeast(0.25f), srgb(Color.green(padCol)).coerceAtLeast(0.25f), srgb(Color.blue(padCol)).coerceAtLeast(0.25f))
                lm.setIntensity(hitLightInst, StudioLighting.hitIntensity(studio,flash,strength.toFloat(),realisticMode && wallBounce))
            }

            when (shape) {
                PadShape.PIANO_BAR -> {
                    setTransform(slot.padEntity, mpx, mpy, Z_PAD_FRONT + recoilZ, 0f, 0f, rotDeg, 0.70f, 0.80f, 0.92f)
                    if (padPreset == null && !(wallBounce && realisticMode)) slot.padMat.setLit(
                        padCol, padCol, theme.pad.edge,
                        metallic = 0.62f, roughness = 0.22f, clearCoat = 0.60f, reflectance = 0.68f,
                        emissiveColor = padCol, emissiveStrength = flash * 1.65f,
                        flash = flash * 0.42f, pulse = pulse.toFloat()
                    )
                    if (!(wallBounce && realisticMode)) placeMountingPair(slot, mpx, mpy - 0.05f, rotDeg, spread = 0.22f, rodLen = Z_PAD_FRONT, twin = true)
                }
                PadShape.DRUM_DISC, PadShape.PLATE -> {
                    // Horizontal cantilevered drum/cymbal paddle (rx = 90 deg puts circular flat face UP +Y!) sticking out from wall!
                    setTransform(slot.padEntity, mpx, mpy, Z_PAD_FRONT + recoilZ, if(wallBounce) 90f else 0f, 0f, rotDeg, 0.34f, 0.34f, 0.12f)
                    val idleMetal = Color.rgb((Color.red(padCol)*0.42f+46f).toInt().coerceIn(0,255),(Color.green(padCol)*0.42f+50f).toInt().coerceIn(0,255),(Color.blue(padCol)*0.42f+62f).toInt().coerceIn(0,255))
                    if (padPreset == null && !(wallBounce && realisticMode)) slot.padMat.setLit(
                        if (wallBounce) idleMetal else padCol, padCol, padCol,
                        metallic = 0.72f, roughness = 0.24f, clearCoat = 0.72f,
                        emissiveColor = padCol, emissiveStrength = flash * 2.2f,
                        flash = flash * 0.42f, pulse = pulse.toFloat()
                    )
                    if (!(wallBounce && realisticMode)) placeMountingPair(slot, mpx, mpy, rotDeg, spread = 0f, rodLen = Z_PAD_FRONT - 0.18f, twin = false)
                }
                PadShape.NEON_CYLINDER -> {
                    // Wall-mounted neon cylinder with visible rear stem + wide steel wall flange bolted to Z=0!
                    setTransform(slot.padEntity, mpx, mpy, Z_PAD_FRONT + recoilZ, 0f, 0f, rotDeg, 0.20f, 0.20f, 0.52f)
                    val idleDark = Color.rgb((Color.red(padCol)*0.48f+28f).toInt().coerceIn(0,255),(Color.green(padCol)*0.48f+32f).toInt().coerceIn(0,255),(Color.blue(padCol)*0.48f+44f).toInt().coerceIn(0,255))
                    if (padPreset == null && !(wallBounce && realisticMode)) slot.padMat.setLit(
                        if(wallBounce) idleDark else padCol, padCol, padCol,
                        metallic = 0.32f, roughness = 0.28f, clearCoat = 0.78f,
                        emissiveColor = padCol, emissiveStrength = flash * 2.2f,
                        flash = flash * 0.42f, pulse = pulse.toFloat()
                    )
                    // Visible chrome mounting rod behind cylinder + wide bolted wall flange ring at Z=0
                    if (!(wallBounce && realisticMode)) setTransform(slot.rodA, mpx, mpy, Z_PAD_FRONT * 0.34f, 0f, 0f, 0f, 0.065f, 0.065f, Z_PAD_FRONT * 0.68f)
                    if (!(wallBounce && realisticMode)) setTransform(slot.sockA, mpx, mpy, 0.035f, 0f, 0f, 0f, 0.12f, 0.12f, 0.06f)
                    if (!(wallBounce && realisticMode)) setTransform(slot.rodB, mpx, mpy, -10f, 0f, 0f, 0f, 0.001f, 0.001f, 0.001f)
                    if (!(wallBounce && realisticMode)) setTransform(slot.sockB, mpx, mpy, -10f, 0f, 0f, 0f, 0.001f, 0.001f, 0.001f)
                }
                PadShape.BOOMWHACKER, PadShape.TUBE -> {
                    // Compact hollow plastic Boomwhacker tube (length 0.79 vs min gap 1.32 -> ZERO overlap!) with twin visible wall rods & flanges!
                    setTransform(slot.padEntity, mpx, mpy, Z_PAD_FRONT + recoilZ, 0f, 0f, rotDeg, 0.68f, 0.72f, 0.72f)
                    if (padPreset == null && !(wallBounce && realisticMode)) slot.padMat.setLit(
                        padCol, padCol, padCol,
                        metallic = 0.06f, roughness = 0.22f, clearCoat = 0.82f,
                        emissiveColor = padCol, emissiveStrength = flash * 1.8f,
                        flash = flash * 0.42f, pulse = pulse.toFloat()
                    )
                    if (!(wallBounce && realisticMode)) placeMountingPair(slot, mpx, mpy - 0.12f, rotDeg, spread = 0.20f, rodLen = Z_PAD_FRONT, twin = true)
                }
                PadShape.MECHANICAL -> {
                    if (wallBounce) {
                        setTransform(slot.padEntity, mpx, mpy, Z_PAD_FRONT + recoilZ, -82f, 0f, rotDeg, 0.95f, 1.05f, 0.95f)
                        if (!(wallBounce && realisticMode)) placeMountingPair(slot, mpx, mpy, rotDeg, spread = 0.22f, rodLen = Z_PAD_FRONT - 0.12f, twin = true)
                    } else {
                        setTransform(slot.padEntity, mpx, mpy, Z_PAD_FRONT + recoilZ, 0f, 0f, rotDeg, 1.05f, 1.05f, 1.05f)
                        if (!(wallBounce && realisticMode)) placeMountingPair(slot, mpx, mpy, rotDeg, spread = 0.28f, rodLen = Z_PAD_FRONT * 0.58f, twin = true)
                    }
                    if (padPreset == null && !(wallBounce && realisticMode)) slot.padMat.setLit(
                        padCol, padCol, 0xffffffff.toInt(),
                        metallic = 0.18f, roughness = 0.24f, clearCoat = 0.82f,
                        flash = flash * 1.15f, pulse = pulse.toFloat()
                    )
                }
                else -> {
                    setTransform(slot.padEntity, mpx, mpy, Z_PAD_FRONT + recoilZ, if (wallBounce) 90f else 0f, 0f, rotDeg, 0.36f, 0.36f, 0.16f)
                    if (padPreset == null && !(wallBounce && realisticMode)) slot.padMat.setLit(
                        padCol, padCol, theme.pad.edge,
                        metallic = 0.45f, roughness = 0.28f, clearCoat = 0.50f,
                        flash = flash * 0.42f, pulse = pulse.toFloat()
                    )
                    if (!(wallBounce && realisticMode)) placeMountingPair(slot, mpx, mpy, rotDeg, spread = 0f, rodLen = Z_PAD_FRONT - 0.12f, twin = false)
                }
            }
            // Experimental material profiles retain theme hue without black idle pads or white flash.
            if (wallBounce && realisticMode) {
                if (padPreset == null) {
                    val profile=RealisticMaterials.pad(shape,timeline.score?.hits?.getOrNull(i)?.instrument)
                    val base=RealisticMaterials.tint(padCol,profile.neutralMix)
                    slot.padMat.setLit(base,base,padCol,
                        metallic=profile.metallic,roughness=profile.roughness,clearCoat=profile.coat,
                        reflectance=profile.reflectance,emissiveColor=padCol,
                        emissiveStrength=RealisticMaterials.emissive(flash),patternMode=profile.pattern,
                        flash=RealisticMaterials.flash(flash),pulse=pulse.toFloat())
                }
                placeRealisticMounts(slot,mpx,mpy,rotDeg,shape)
            }
            padPreset?.let { custom ->
                slot.padMat.setLit(custom.colors[0],custom.colors[1],custom.edgeColor,
                    metallic=custom.metallic,roughness=custom.roughness,clearCoat=custom.clearCoat,
                    reflectance=.55f,emissiveColor=custom.edgeColor,
                    emissiveStrength=custom.emissiveStrength*flash,patternMode=custom.patternMode,
                    patternScale=custom.patternScale,flash=flash*.20f,pulse=pulse.toFloat())
            }
            setSlotInScene(slot, true)
        }
        while (slotIdx < PAD_POOL) {
            setSlotInScene(padSlots[slotIdx++], false)
        }

        // Update 3D Chrome Wire Rails, Frosted Translucent Glass Pipes & Stepped Ladders
        // Planar patterns are explicitly bounce-only. Never render mismatched wall guides in this mode.
        if(wallBounce) updateRails3D(t, first, last, bi, accent, scaleX, scaleY, ySign, true, ballRadius)
        else {
            for(i in 0 until RAIL_SEG_POOL) if(railSegInScene[i]) { scene.removeEntity(railSegEntities[i]);railSegInScene[i]=false }
            for(i in 0 until RAIL_PIN_POOL) if(railPinInScene[i]) { scene.removeEntity(railPinEntities[i]);railPinInScene[i]=false }
        }

        // Update 3D Background Props (Beat-Reactive Speakers or Sculpted Figurines on Floating Shelves)
        if(studioOptions.props.mode!=PropMode.AUTO) {
            for(slot in propSlots) setPropInScene(slot,false)
            updateStudioProps(decorX,decorY,pulse)
        } else {
            if (planarCourse || geometricWall) {
                for (slot in propSlots) setPropInScene(slot,false)
            } else updateProps3D(cx, cy, activeBg, pulse)
        }

        // Update 3D Glowing Trail & 3D Impact Particles
        updateTrailAndParticles3D(t, bi, started, accent, wallBounce, scaleX, scaleY, ySign)
    }

    private fun renderFloorPhysics(course:PlanarPhysicsCourse,t:Double,cx:Float,cy:Float,accent:Int) {
        val palette=padPreset?.colors ?: theme.pad.colors
        val visible=visiblePadScratch
        visible.reset()
        for(i in course.pads.indices){
            val p=course.pads[i]
            if(course.isImpactPad(i) && abs(p.x-cx)<9 && abs(p.y-cy)<13)
                visible.offer(i,hypot(p.x-cx,p.y-cy))
        }
        visible.chronological()
        val lm=engine.lightManager;val hit=lm.getInstance(hitLightEntity)
        if(hit!=0)lm.setIntensity(hit,0f)
        for(i in 0 until visible.size){
            val index=visible[i];val p=course.pads[index]
            val slot=padSlots[i];ensurePadMesh(slot,PadShape.DRUM_DISC)
            val x=p.x.toFloat();val y=p.y.toFloat()
            val color=palette[Math.floorMod(index,palette.size)]
            val age=t-p.time
            val physicalFlash=if((!course.adaptive || course.isScoredImpact(index)) && age in 0.0.. .22 && timeline.music?.frameAt(t)?.quiet!=true && !((studioOptions.physicsV2.adaptiveMusic || course.piano) && timeline.music?.silence?.any{t>=it.start && t<it.end}==true)) exp(-age*12).toFloat() else 0f
            val flash=max(physicalFlash,if(timeline.music?.quietAt(t)==true)0f else (visualMusic?.padGlow(p.time,t)?:0f)*.85f)
            val padRadius=if(course.adaptive) .25f else .34f
            setTransform(slot.padEntity,x,y,Z_PAD_FRONT-PlanarContact.frontHeight(PadShape.DRUM_DISC),0f,0f,0f,padRadius,padRadius,.12f)
            placeMountingPair(slot,x,y,0f,0f,Z_PAD_FRONT-.12f,false)
            val preset=padPreset
            slot.padMat.setLit(color,preset?.colors?.getOrElse(1){color}?:color,preset?.edgeColor?:accent,
                metallic=preset?.metallic?:.45f,roughness=preset?.roughness?:.24f,clearCoat=preset?.clearCoat?:.65f,
                emissiveColor=color,emissiveStrength=flash*.65f,patternMode=preset?.patternMode?:0f,
                patternScale=preset?.patternScale?:1f,flash=flash*.20f)
            if(physicalFlash>.5f && hit!=0){
                setTransform(hitLightEntity,x,y,Z_PAD_FRONT+.4f,0f,0f,0f,1f,1f,1f)
                lm.setColor(hit,srgb(Color.red(color)),srgb(Color.green(color)),srgb(Color.blue(color)))
                lm.setIntensity(hit,9000f*physicalFlash*(lightingProfile?.impactScale ?: 1f))
            }
            setSlotInScene(slot,true)
        }
        for(i in visible.size until PAD_POOL)setSlotInScene(padSlots[i],false)
        for(i in 0 until RAIL_SEG_POOL)if(railSegInScene[i]){scene.removeEntity(railSegEntities[i]);railSegInScene[i]=false}
        for(i in 0 until RAIL_PIN_POOL)if(railPinInScene[i]){scene.removeEntity(railPinEntities[i]);railPinInScene[i]=false}
        renderFloorHardware(course,t,cx,cy)
    }

    private fun renderFloorHardware(course:PlanarPhysicsCourse,t:Double,cx:Float,cy:Float) {
        val pieces=floorHardware?.visible(t,cx.toDouble(),cy.toDouble(),physicsHardwareDistance) ?: PlanarHardware.visible(course,t,cx.toDouble(),cy.toDouble(),physicsHardwareDistance)
        val keys=pieces.mapTo(HashSet<String>()){it.id}
        val iterator=worldHardware.entries.iterator()
        while(iterator.hasNext()){
            val entry=iterator.next()
            if(entry.key !in keys){
                val e=entry.value;scene.removeEntity(e);engine.destroyEntity(e);EntityManager.get().destroy(e)
                transformStamps.remove(e);iterator.remove()
            }
        }
        for(p in pieces){
            val e=worldHardware.getOrPut(p.id){
                createRenderable(meshCyl,if(p.metal) metalRodMat else chromeRailMat,!course.adaptive,true).also{scene.addEntity(it)}
            }
            val ax=p.a.x.toFloat();val ay=p.a.y.toFloat();val az=Z_PAD_FRONT+p.a.z.toFloat()
            val bx=p.b.x.toFloat();val by=p.b.y.toFloat();val bz=Z_PAD_FRONT+p.b.z.toFloat()
            val dx=bx-ax;val dy=by-ay;val dz=bz-az
            val xy=hypot(dx,dy);val len=sqrt(dx*dx+dy*dy+dz*dz).coerceAtLeast(.001f)
            val pitch=Math.toDegrees(atan2(xy.toDouble(),dz.toDouble())).toFloat()
            val yaw=if(xy>1e-5f)Math.toDegrees(atan2(dy.toDouble(),dx.toDouble())).toFloat() else 0f
            setTransform(e,(ax+bx)*.5f,(ay+by)*.5f,(az+bz)*.5f,0f,pitch,yaw,p.radius.toFloat(),p.radius.toFloat(),len)
        }
    }

    private fun renderPhysicsV2(course:PhysicsCourse,t:Double,cx:Float,cy:Float,accent:Int) {
        val stable=persistentHardware
        val frame=if(stable!=null){
            val visible=visiblePadScratch
            visible.reset()
            val width=max(8.0,physicsHardwareDistance*.65+4)
            val height=max(10.0,physicsHardwareDistance*.75+4)
            for(i in course.pads.indices){
                val p=course.pads[i];val dx=p.center.x-cx;val dy=p.center.y-cy
                if(abs(dx)<width && abs(dy)<height)visible.offer(i,hypot(dx,dy))
            }
            visible.chronological()
            MechanicalRendererBridge.Frame(List(visible.size){course.pads[visible[it]]},emptyList(),emptyList())
        }else MechanicalRendererBridge.frame(course,t,cx.toDouble(),cy.toDouble())
        val lm=engine.lightManager
        val hitLight=lm.getInstance(hitLightEntity)
        if(hitLight!=0) lm.setIntensity(hitLight,0f)
        val palette=padPreset?.colors ?: theme.pad.colors
        for((i,p) in frame.pads.withIndex()) {
            val slot=padSlots[i];ensurePadMesh(slot,PadShape.PIANO_BAR)
            val position=p.centerAt(t)
            val x=position.x.toFloat();val y=position.y.toFloat()
            val angle=Math.toDegrees(p.angleAt(t)).toFloat()
            val age=t-p.time
            val physicalFlash=if(age in 0.0.. .22 && (!(studioOptions.physicsV2.adaptiveMusic || PianoContactPlan.isPiano(timeline.music)) || (p.beat>=0 && timeline.music?.frameAt(t)?.quiet!=true && timeline.music?.silence?.none{t>=it.start && t<it.end}!=false))) exp(-age*12).toFloat() else 0f
            val flash=max(physicalFlash,if(timeline.music?.quietAt(t)==true)0f else (visualMusic?.padGlow(p.time,t)?:0f)*.85f)
            val col=palette[Math.floorMod(if(p.beat>=0) p.beat else i,palette.size)]
            setTransform(slot.padEntity,x,y,Z_PAD_FRONT,0f,0f,angle,.60f*p.sizeScale.toFloat(),.82f*p.sizeScale.toFloat(),.92f)
            // Single fixed pivot for hinged paddles; ordinary pads use two fixed rods.
            val rest=Math.toDegrees(p.angle).toFloat()
            val single=p.kind==ElementKind.HINGE_PAD || p.kind==ElementKind.SPRING || p.kind==ElementKind.FLIPPER || p.kind==ElementKind.SEESAW
            placeMountingPair(slot,p.pivot.x.toFloat(),p.pivot.y.toFloat(),rest,if(single) 0f else .20f*p.sizeScale.toFloat(),Z_PAD_FRONT,!single)
            val preset=padPreset
            slot.padMat.setLit(col,preset?.colors?.getOrElse(1){col} ?: col,preset?.edgeColor ?: theme.pad.edge,
                metallic=preset?.metallic ?: .38f,roughness=preset?.roughness ?: .20f,clearCoat=preset?.clearCoat ?: .72f,
                emissiveColor=col,emissiveStrength=flash*.65f,patternMode=preset?.patternMode ?: 0f,
                patternScale=preset?.patternScale ?: 1f,flash=flash*.20f)
            if(physicalFlash>.5f && hitLight!=0) {
                setTransform(hitLightEntity,x,y+.1f,Z_PAD_FRONT+.42f,0f,0f,0f,1f,1f,1f)
                lm.setColor(hitLight,srgb(Color.red(col)),srgb(Color.green(col)),srgb(Color.blue(col)))
                lm.setIntensity(hitLight,12000f*physicalFlash*(lightingProfile?.impactScale ?: 1f))
            }
            setSlotInScene(slot,true)
        }
        for(i in frame.pads.size until PAD_POOL) setSlotInScene(padSlots[i],false)
        if(stable!=null) renderPersistentHardware(stable,t,cx,cy)
        for((i,w) in frame.wires.withIndex()) placeTubeSegment(i,w.a.x.toFloat(),w.a.y.toFloat(),Z_PAD_FRONT+w.z,
            w.b.x.toFloat(),w.b.y.toFloat(),Z_PAD_FRONT+w.endZ,w.radius,false)
        for(i in frame.wires.size until RAIL_SEG_POOL) if(railSegInScene[i]) {scene.removeEntity(railSegEntities[i]);railSegInScene[i]=false}
        for((i,p) in frame.pins.withIndex()) {
            val len=Z_PAD_FRONT-.105f
            setTransform(railPinEntities[i],p.x.toFloat(),p.y.toFloat(),len*.5f,0f,0f,0f,.024f,.024f,len)
            if(!railPinInScene[i]) {scene.addEntity(railPinEntities[i]);railPinInScene[i]=true}
        }
        for(i in frame.pins.size until RAIL_PIN_POOL) if(railPinInScene[i]) {scene.removeEntity(railPinEntities[i]);railPinInScene[i]=false}
    }

    private fun clearPersistentHardware() {
        for(e in worldHardware.values) {
            scene.removeEntity(e);engine.destroyEntity(e);EntityManager.get().destroy(e);transformStamps.remove(e)
        }
        worldHardware.clear()
    }

    private fun renderPersistentHardware(world:PersistentHardware,t:Double,cx:Float,cy:Float) {
        val pieces=world.visible(t,cx.toDouble(),cy.toDouble(),physicsHardwareDistance)
        val keys=pieces.mapTo(HashSet<String>()){it.id}
        val it=worldHardware.entries.iterator()
        while(it.hasNext()) {
            val entry=it.next()
            if(entry.key !in keys) {
                val e=entry.value;scene.removeEntity(e);engine.destroyEntity(e);EntityManager.get().destroy(e)
                transformStamps.remove(e);it.remove()
            }
        }
        for(p in pieces) {
            val e=worldHardware.getOrPut(p.id) {
                createRenderable(meshCyl,if(p.pin!=null) metalRodMat else chromeRailMat,true,true).also{scene.addEntity(it)}
            }
            val pin=p.pin
            if(pin!=null) {
                val len=Z_PAD_FRONT-.105f
                setTransform(e,pin.x.toFloat(),pin.y.toFloat(),len*.5f,0f,0f,0f,.024f,.024f,len)
            } else {
                val w=p.wire ?: continue
                val ax=w.a.x.toFloat();val ay=w.a.y.toFloat();val az=Z_PAD_FRONT+w.z
                val bx=w.b.x.toFloat();val by=w.b.y.toFloat();val bz=Z_PAD_FRONT+w.endZ
                val dx=bx-ax;val dy=by-ay;val dz=bz-az
                val xy=hypot(dx,dy)
                val len=sqrt(dx*dx+dy*dy+dz*dz).coerceAtLeast(.01f)
                val pitch=if(xy>1e-4f) Math.toDegrees(atan2(xy.toDouble(),dz.toDouble())).toFloat() else 0f
                val yaw=if(xy>1e-4f) Math.toDegrees(atan2(dy.toDouble(),dx.toDouble())).toFloat() else 0f
                setTransform(e,(ax+bx)*.5f,(ay+by)*.5f,(az+bz)*.5f,0f,pitch,yaw,w.radius,w.radius,len*1.04f)
            }
        }
    }

    private fun ensurePadMesh(slot: PadSlot, shape: PadShape) {
        if (slot.meshKey == shape) return
        slot.meshKey = shape
        val mesh = when (shape) {
            PadShape.PIANO_BAR, PadShape.ROUNDED, PadShape.PILL -> meshBar
            PadShape.NEON_CYLINDER, PadShape.DRUM_DISC, PadShape.PLATE -> meshCyl
            PadShape.BOOMWHACKER, PadShape.TUBE -> meshTube
            PadShape.MECHANICAL -> meshKey
            PadShape.HEXAGON, PadShape.ROCK -> meshHex
            PadShape.PETAL -> meshKey
        }
        swapEntityMesh(slot.padEntity, mesh, slot.padMat)
    }

    private fun placeRealisticMounts(slot: PadSlot, x: Float, y: Float, tilt: Float, shape: PadShape) {
        val l=MountClearance.layout(shape)
        val centers=MountClearance.centers(x,y,tilt,l)
        fun place(rod: Int,socket: Int,p: PadContact.Point) {
            setTransform(rod,p.x,p.y,l.length*0.5f,0f,0f,0f,l.rodRadius,l.rodRadius,l.length)
            setTransform(socket,p.x,p.y,MountClearance.SOCKET_LENGTH*0.5f,0f,0f,0f,l.socketRadius,l.socketRadius,MountClearance.SOCKET_LENGTH)
        }
        place(slot.rodA,slot.sockA,centers[0])
        if (l.twin) place(slot.rodB,slot.sockB,centers[1]) else {
            setTransform(slot.rodB,x,y,-10f,0f,0f,0f,0.001f,0.001f,0.001f)
            setTransform(slot.sockB,x,y,-10f,0f,0f,0f,0.001f,0.001f,0.001f)
        }
    }

    private fun placeMountingPair(slot: PadSlot, px: Float, py: Float, rotDeg: Float, spread: Float, rodLen: Float, twin: Boolean) {
        val rad = Math.toRadians(rotDeg.toDouble())
        val dx = (cos(rad) * spread).toFloat()
        val dy = (sin(rad) * spread).toFloat()
        val len = rodLen.coerceAtLeast(0.15f)
        setTransform(slot.rodA, px - dx, py - dy, len * 0.5f, 0f, 0f, 0f, 0.048f, 0.048f, len)
        setTransform(slot.sockA, px - dx, py - dy, 0.035f, 0f, 0f, 0f, 0.095f, 0.095f, 0.06f)
        if (twin) {
            setTransform(slot.rodB, px + dx, py + dy, len * 0.5f, 0f, 0f, 0f, 0.048f, 0.048f, len)
            setTransform(slot.sockB, px + dx, py + dy, 0.035f, 0f, 0f, 0f, 0.095f, 0.095f, 0.06f)
        } else {
            setTransform(slot.rodB, px, py, -10f, 0f, 0f, 0f, 0.001f, 0.001f, 0.001f)
            setTransform(slot.sockB, px, py, -10f, 0f, 0f, 0f, 0.001f, 0.001f, 0.001f)
        }
    }

    private fun updateRails3D(t: Double, first: Int, last: Int, bi: Int, accent: Int, scaleX: Float, scaleY: Float, ySign: Float, wallBounce: Boolean, ballRadius: Float) {
        var segIdx = 0
        var pinIdx = 0
        val indices = if (wallBounce) (first until last).sortedBy { abs(it - bi) } else (first until last).toList()
        for (i in indices) {
            val motion = timeline.motionAfter(i)
            if (motion == Motion.BOUNCE) continue
            val guide = if (wallBounce) wallGuides.getOrNull(i) else null
            if (wallBounce && guide == null) continue
            val budget=CourseDiagnostics.budget(motion,guide?.rungCount ?: if((i/8)%3==2) 4 else 5)
            if(!budget.fits(RAIL_SEG_POOL-segIdx,RAIL_PIN_POOL-pinIdx)) continue
            val guideRadius = stableGuideRadius()
            val a = timeline.pads[i]
            val b = timeline.pads[i + 1]
            val rawAx = if (wallBounce && i < wallPadsX.size) wallPadsX[i] else (a.x * scaleX).toFloat()
            val rawAy = if (wallBounce && i < wallPadsY.size) wallPadsY[i] else (a.y * scaleY * ySign).toFloat()
            val rawBx = if (wallBounce && i + 1 < wallPadsX.size) wallPadsX[i + 1] else (b.x * scaleX).toFloat()
            val rawBy = if (wallBounce && i + 1 < wallPadsY.size) wallPadsY[i + 1] else (b.y * scaleY * ySign).toFloat()
            val rawDx = rawBx - rawAx; val rawDy = rawBy - rawAy
            val rawDist = hypot(rawDx, rawDy).coerceAtLeast(0.01f)
            // Compute exact downward perpendicular normal beneath the slope so ball NEVER clips ladder rungs!
            var pnx = -rawDy / rawDist; var pny = rawDx / rawDist
            if (pny > 0f) { pnx = -pnx; pny = -pny }
            val perpDrop = if (!wallBounce) 0f else when (motion) {
                Motion.CHUTE -> 0f // Hollow glass pipe wraps cleanly around the marble's exact path!
                Motion.LADDER -> ballRadius + 0.052f + 0.028f // Exact ball + rung radius + clearance!
                else -> ballRadius + 0.036f // Twin chrome wires sit right beneath the rolling marble!
            }
            val ax = rawAx + pnx * perpDrop
            val ay = rawAy + pny * perpDrop
            val bx = rawBx + pnx * perpDrop
            val by = rawBy + pny * perpDrop
            val dx = bx - ax; val dy = by - ay
            val dist = hypot(dx, dy).coerceAtLeast(0.01f)
            val nx = -dy / dist; val ny = dx / dist
            val bend = when {
                motion == Motion.LADDER -> 0f
                wallBounce -> if (dx >= 0f) -0.18f else 0.18f
                else -> (timeline.railBend(i) * WORLD_SCALE).toFloat()
            }

            val steps = WallMechanics.SEGMENTS
            val uEnd = guide?.end ?: 1.0f
            for (s in 0 until steps) {
                val u0 = guide?.segmentU(s) ?: (s.toFloat() / steps) * uEnd
                val u1 = guide?.segmentU(s + 1) ?: ((s + 1f) / steps) * uEnd
                val p0 = guide?.surface(u0, guideRadius)
                val p1 = guide?.surface(u1, guideRadius)
                val x0 = p0?.x ?: (ax + dx * u0 + nx * 4f * bend * u0 * (1f - u0))
                val y0 = p0?.y ?: (ay + dy * u0 + ny * 4f * bend * u0 * (1f - u0))
                val x1 = p1?.x ?: (ax + dx * u1 + nx * 4f * bend * u1 * (1f - u1))
                val y1 = p1?.y ?: (ay + dy * u1 + ny * 4f * bend * u1 * (1f - u1))

                if (motion == Motion.CHUTE) {
                    if (segIdx < RAIL_SEG_POOL) {
                        // True open-ended hollow glass pipe centered right on Z_PAD_FRONT so marble enters open top mouth & exits open bottom mouth!
                        placeTubeSegment(segIdx++, x0, y0, Z_PAD_FRONT, x1, y1, Z_PAD_FRONT, if (guide != null) WallMechanics.PIPE_RADIUS else 0.245f, isPipe = true)
                    }
                } else {
                    val railOffset = if (motion == Motion.LADDER) WallMechanics.LADDER_OFFSET else WallMechanics.RAIL_OFFSET
                    val radius = if (motion == Motion.LADDER) 0.032f else 0.020f
                    if (segIdx + 1 < RAIL_SEG_POOL) {
                        if (wallBounce) {
                            placeTubeSegment(segIdx++, x0, y0, Z_PAD_FRONT + railOffset, x1, y1, Z_PAD_FRONT + railOffset, radius, isPipe = false)
                            placeTubeSegment(segIdx++, x0, y0, Z_PAD_FRONT - railOffset, x1, y1, Z_PAD_FRONT - railOffset, radius, isPipe = false)
                        } else {
                            placeTubeSegment(segIdx++, x0 + nx * railOffset, y0 + ny * railOffset, Z_PAD_FRONT, x1 + nx * railOffset, y1 + ny * railOffset, Z_PAD_FRONT, radius, isPipe = false)
                            placeTubeSegment(segIdx++, x0 - nx * railOffset, y0 - ny * railOffset, Z_PAD_FRONT, x1 - nx * railOffset, y1 - ny * railOffset, Z_PAD_FRONT, radius, isPipe = false)
                        }
                    }
                }
                // Wall mounting pins stop behind hollow pipes so they NEVER poke inside the glass tube!
                if (s % 2 == 1 && pinIdx < RAIL_PIN_POOL) {
                    val pe = railPinEntities[pinIdx]
                    val pinLen = if (guide != null) MountClearance.guidePinLength(motion) else if (motion == Motion.CHUTE) (Z_PAD_FRONT - 0.23f).coerceAtLeast(0.2f) else Z_PAD_FRONT
                    setTransform(pe, x0, y0, pinLen * 0.5f, 0f, 0f, 0f, 0.024f, 0.024f, pinLen)
                    if (!railPinInScene[pinIdx]) { scene.addEntity(pe); railPinInScene[pinIdx] = true }
                    pinIdx++
                }
            }
            // Mix 3 distinct premium 3D Ladder styles with PROPER Z-aligned rungs UNDER the marble (zero pass-through!):
            if (motion == Motion.LADDER) {
                val ladderVariant = (i / 8) % 3
                val rungCount = guide?.rungCount ?: if (ladderVariant == 2) 4 else 5
                val rungRadius = guide?.rungRadius ?: when (ladderVariant) {
                    0 -> 0.044f
                    1 -> 0.038f
                    else -> 0.052f
                }
                val rungHalfSpan = 0.23f
                for (r in 0..rungCount) {
                    if (segIdx >= RAIL_SEG_POOL) break
                    val u = guide?.rungU(r) ?: (r.toFloat() / (rungCount + 1)) * uEnd
                    val p = guide?.surface(u, guideRadius)
                    val rx = p?.x ?: (ax + dx * u); val ry = p?.y ?: (ay + dy * u)
                    val ladAge = t - timeline.beats[i]
                    val ladFlash = if (ladAge >= 0.0 && ladAge < 0.30) (exp(-ladAge * 7.5)).toFloat() else 0f
                    val matOverride = if (ladderVariant == 1 || ladFlash > 0.02f) {
                        val m = railSegMats[segIdx]
                        m?.setLit(
                            if (ladFlash > 0.02f) accent else 0xffd2dae6.toInt(),
                            accent, 0xffffffff.toInt(),
                            metallic = 0.35f, roughness = 0.22f, clearCoat = 0.8f,
                            emissiveColor = accent, emissiveStrength = ladFlash * 2.0f,
                            flash = ladFlash
                        )
                        m
                    } else null
                    if (wallBounce) {
                        // Connect the front & back side rails along Z (Z_PAD_FRONT - span .. Z_PAD_FRONT + span) directly UNDER the marble!
                        placeTubeSegment(segIdx++, rx, ry, Z_PAD_FRONT - rungHalfSpan, rx, ry, Z_PAD_FRONT + rungHalfSpan, rungRadius, isPipe = false, customMat = matOverride)
                    } else {
                        placeTubeSegment(segIdx++, rx - nx * rungHalfSpan, ry - ny * rungHalfSpan, Z_PAD_FRONT, rx + nx * rungHalfSpan, ry + ny * rungHalfSpan, Z_PAD_FRONT, rungRadius, isPipe = false, customMat = matOverride)
                    }
                }
            }
        }
        while (segIdx < RAIL_SEG_POOL) {
            if (railSegInScene[segIdx]) { scene.removeEntity(railSegEntities[segIdx]); railSegInScene[segIdx] = false }
            segIdx++
        }
        while (pinIdx < RAIL_PIN_POOL) {
            if (railPinInScene[pinIdx]) { scene.removeEntity(railPinEntities[pinIdx]); railPinInScene[pinIdx] = false }
            pinIdx++
        }
    }

    private fun placeTubeSegment(idx: Int, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, radius: Float, isPipe: Boolean, customMat: MaterialInstance? = null) {
        val e = railSegEntities[idx]
        val material=customMat ?: if(isPipe) pipeGlassMat else chromeRailMat
        if(railSegIsPipe[idx]!=isPipe) {
            railSegIsPipe[idx]=isPipe
            swapEntityMesh(e,if(isPipe) meshPipe else meshCyl,material)
            railMaterialBindings[idx]=material
        } else if(railMaterialBindings[idx]!==material) {
            val rm=engine.renderableManager
            val inst=rm.getInstance(e)
            if(inst!=0) rm.setMaterialInstanceAt(inst,0,material)
            railMaterialBindings[idx]=material
        }
        // Tube endpoints, radius and derived transform remain constant until a pool slot is reused.
        val stamp=tubeStamps[idx]
        if(!stamp.changed(x0,y0,z0,x1,y1,z1,radius,-1f,-1f)) {
            if(!railSegInScene[idx]) {scene.addEntity(e);railSegInScene[idx]=true}
            return
        }
        val mx = (x0 + x1) * 0.5f; val my = (y0 + y1) * 0.5f; val mz = (z0 + z1) * 0.5f
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        Matrix.setIdentityM(tmpMat, 0)
        Matrix.translateM(tmpMat, 0, mx, my, mz)
        val xyLen = hypot(dx, dy)
        if (xyLen > 1e-4f) {
            val angZ = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
            val pitchFromZ = Math.toDegrees(atan2(xyLen.toDouble(), dz.toDouble())).toFloat()
            Matrix.rotateM(tmpMat, 0, angZ, 0f, 0f, 1f)
            Matrix.rotateM(tmpMat, 0, pitchFromZ, 0f, 1f, 0f)
        }
        Matrix.scaleM(tmpMat, 0, radius, radius, len * 1.04f)
        val tm = engine.transformManager
        tm.setTransform(tm.getInstance(e), tmpMat)
        if (!railSegInScene[idx]) { scene.addEntity(e); railSegInScene[idx] = true }
    }

    private val studioCameraSample=FloatArray(3)
    private var decorDirty=true
    private var decorProps=emptyList<StudioDecorLayout.PropSpot>()
    private var decorSigns=emptyList<StudioDecorLayout.Sign>()
    private fun ensureDecorLayout() {
        if(!decorDirty) return
        decorDirty=false
        val n=timeline.pads.size
        val points=floorCourse?.pads?.map { StudioDecorLayout.Point(it.x.toFloat(),it.y.toFloat()) } ?: physicsCourse?.pads?.map { StudioDecorLayout.Point(it.anchor.x.toFloat(),it.anchor.y.toFloat()) } ?: List(n) { i ->
            val p=timeline.pads[i]
            StudioDecorLayout.Point(
                if(!planarCourse && wallPadsX.size==n) wallPadsX[i] else (p.x*WORLD_SCALE).toFloat(),
                if(!planarCourse && wallPadsY.size==n) wallPadsY[i] else (-p.y*WORLD_SCALE).toFloat())
        }
        val samples=if(studioOptions.props.mode!=PropMode.AUTO && studioOptions.props.mode!=PropMode.OFF && n>=2) {
            val out=ArrayList<StudioDecorLayout.Point>()
            for(i in 0 until n-1) for(k in 0..5) {
                val st=timeline.beats[i]+(timeline.beats[i+1]-timeline.beats[i])*k/5
                if(floorCourse!=null) {
                    val p=floorCourse!!.at(st)
                    out.add(StudioDecorLayout.Point(p.x.toFloat(),p.y.toFloat()))
                } else if(!planarCourse && (physicsCourse!=null || wallPadsX.size==n)) {
                    wallBallAt(st,studioCameraSample)
                    out.add(StudioDecorLayout.Point(studioCameraSample[0],studioCameraSample[1]))
                } else {
                    PlanarContact.at(timeline,st,samplePos)
                    out.add(StudioDecorLayout.Point((samplePos.x*WORLD_SCALE).toFloat(),(-samplePos.y*WORLD_SCALE).toFloat()))
                }
            }
            out
        } else points
        decorProps=StudioDecorLayout.props(points,studioOptions.props,customPropChoices,samples)
        decorSigns=StudioDecorLayout.signs(points,studioOptions.wall)
    }
    private fun applyStudioCamera(x:Double,y:Double,d:Double,ex:Double,ey:Double,ez:Double) {
        val p=StudioCamera.pose(studioOptions.camera,x,y,StableWallCamera.TARGET_Z,d,
            viewportW.toDouble()/viewportH.coerceAtLeast(1),ex,ey,ez,zoom.toDouble())
        camera.lookAt(p.eye.x,p.eye.y,p.eye.z,p.target.x,p.target.y,p.target.z,p.up.x,p.up.y,p.up.z)
    }

    // Custom props are an independent, lazy pool. AUTO never creates these entities.
    private class StudioPart(val entity:Int,val material:MaterialInstance,var mesh:PropMesh,var visible:Boolean=false)
    private val studioParts=ArrayList<StudioPart>()
    private fun propMesh(key:PropMesh):Mesh3D=when(key) {
        PropMesh.B -> meshBox; PropMesh.S -> meshSphere; PropMesh.C -> meshCyl
        PropMesh.R -> meshPipe; PropMesh.G -> meshCrystal
    }
    private fun hideStudioProps(from:Int=0) {
        for(i in from until studioParts.size) {
            val part=studioParts[i]
            if(part.visible) { scene.removeEntity(part.entity);part.visible=false }
        }
    }
    private fun updateStudioProps(cx:Float,cy:Float,pulse:Double) {
        val o=studioOptions.props
        if(o.mode==PropMode.OFF || customPropChoices.isEmpty() || o.density<=0) { hideStudioProps();return }
        ensureDecorLayout()
        val scale=o.size.coerceIn(50,150)/100f
        val visible=decorProps.asSequence().filter { abs(it.point.x-cx)<6f && abs(it.point.y-cy)<9f }
            .sortedBy { hypot((it.point.x-cx)*1.6f,it.point.y-cy) }.take(6).toList()
        var used=0
        for(spot in visible) {
            val x=spot.point.x;val y=spot.point.y;val preset=spot.preset
            val beat=if(o.reactive) pulse.toFloat().coerceIn(0f,1f) else 0f
            val thump=scale*(1f+beat*.045f)
            for(p in preset.parts) {
                val part=if(used<studioParts.size) studioParts[used] else {
                    val m=matLit.createInstance()
                    StudioPart(createRenderable(propMesh(p.mesh),m,true,true),m,p.mesh).also { studioParts.add(it) }
                }
                if(part.mesh!=p.mesh) { swapEntityMesh(part.entity,propMesh(p.mesh),part.material);part.mesh=p.mesh }
                setTransform(part.entity,x+p.x*thump,y+p.y*thump,.34f+p.z*thump,
                    0f,0f,p.rotation,p.sx*thump,p.sy*thump,p.sz*thump)
                val sci=preset.category=="Sci-Fi"
                part.material.setLit(p.color,p.color,p.color,metallic=if(sci) .55f else .18f,
                    roughness=if(sci) .27f else .42f,clearCoat=.42f,
                    emissiveColor=p.color,emissiveStrength=(if(sci) .25f else .02f)*o.glow.coerceIn(0,100)/100f*(1f+beat))
                if(!part.visible) {scene.addEntity(part.entity);part.visible=true}
                used++
            }
        }
        hideStudioProps(used)
    }

    private var brandMaterial:Material?=null
    private var brandInstance:MaterialInstance?=null
    private var brandTexture:Texture?=null
    private class BrandSlot(val entity:Int,var visible:Boolean=false)
    private val brandSlots=ArrayList<BrandSlot>()
    private var brandOptions:WallOptions?=null
    private fun hideBranding(from:Int=0) {
        for(i in from until brandSlots.size) {
            val slot=brandSlots[i]
            if(slot.visible) {scene.removeEntity(slot.entity);slot.visible=false}
        }
    }
    private fun releaseBranding() {
        hideBranding()
        for(slot in brandSlots) {
            engine.destroyEntity(slot.entity);EntityManager.get().destroy(slot.entity);transformStamps.remove(slot.entity)
        }
        brandSlots.clear()
        brandInstance?.let { engine.destroyMaterialInstance(it) };brandInstance=null
        brandTexture?.let { engine.destroyTexture(it) };brandTexture=null
        brandOptions=null
    }
    private fun updateBranding(cx:Float,cy:Float,pulse:Float) {
        val o=studioOptions.wall
        if(!o.active) {hideBranding();return}
        ensureDecorLayout()
        if(o!=brandOptions) {
            releaseBranding()
            val size=WallBranding.SIZE
            val b=WallBranding.bitmap(o)
            val pixels=IntArray(size*size)
            try {b.getPixels(pixels,0,size,0,0,size,size)} finally {b.recycle()}
            val bytes=ByteBuffer.allocateDirect(pixels.size*4).order(ByteOrder.nativeOrder())
            for(p in pixels) {bytes.put((p ushr 16).toByte());bytes.put((p ushr 8).toByte());bytes.put(p.toByte());bytes.put((p ushr 24).toByte())}
            bytes.flip()
            val tex=Texture.Builder().width(size).height(size).levels(11).sampler(Texture.Sampler.SAMPLER_2D)
                .format(Texture.InternalFormat.SRGB8_A8).build(engine)
            brandTexture=tex
            tex.setImage(engine,0,Texture.PixelBufferDescriptor(bytes,Texture.Format.RGBA,Texture.Type.UBYTE))
            tex.generateMipmaps(engine)
            val m=brandMaterial ?: loadMaterial("materials/studio_wall_branding.filamat").also {brandMaterial=it}
            val mi=m.createInstance()
            brandInstance=mi
            mi.setParameter("artwork",tex,TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR,
                TextureSampler.MagFilter.LINEAR,TextureSampler.WrapMode.CLAMP_TO_EDGE))
            brandOptions=o
        }
        val mi=brandInstance ?: return
        val glow=if(o.reactive) pulse*o.glow.coerceIn(0,100)/100f*.35f else 0f
        mi.setParameter("glow",glow)
        val visible=decorSigns.asSequence().filter { abs(it.point.x-cx)<8f && abs(it.point.y-cy)<11f }
            .sortedBy { hypot((it.point.x-cx)*1.6f,it.point.y-cy) }.take(8).toList()
        for((i,sign) in visible.withIndex()) {
            val slot=if(i<brandSlots.size) brandSlots[i] else BrandSlot(createRenderable(meshWall,mi,false,false)).also {brandSlots.add(it)}
            val scale=sign.width/72f
            setTransform(slot.entity,sign.point.x,sign.point.y,.025f+i*.0001f,0f,0f,0f,scale,scale,1f)
            if(!slot.visible) {scene.addEntity(slot.entity);slot.visible=true}
        }
        hideBranding(visible.size)
    }

    private fun updateProps3D(cx: Float, cy: Float, bg: BackgroundId, pulse: Double) {
        val directed=propDirection
        if(directed!=null) {
            val placements=DirectedProps.visible(directed,cy)
            var idx=0
            for(p in placements.take(PROP_POOL)) {
                renderProp(propSlots[idx++],p.x,p.y,p.toy,p.color,0f,1f,0.018f*pulse.toFloat())
            }
            while(idx<PROP_POOL) setPropInScene(propSlots[idx++],false)
            return
        }
        val showSpeakers = (bg == BackgroundId.SPEAKER_WALL)
        val showToys = (bg == BackgroundId.TOY_WALL)
        if (!showSpeakers && !showToys) {
            for (slot in propSlots) setPropInScene(slot, false)
            return
        }
        val cell = 3.2f
        val ci0 = floor((cx - 5.5f) / cell).toInt(); val ci1 = ceil((cx + 5.5f) / cell).toInt()
        val cj0 = floor((cy - 7.5f) / cell).toInt(); val cj1 = ceil((cy + 7.5f) / cell).toInt()
        val palette = if (showSpeakers) intArrayOf(0xff2d5ce0.toInt(), 0xffde3896.toInt(), 0xffd9c834.toInt(), 0xff24b89c.toInt())
        else intArrayOf(0xff28b842.toInt(), 0xff36b6eb.toInt(), 0xffe456c4.toInt(), 0xffe88524.toInt())

        var idx = 0
        val thump = (1.0 + 0.08 * pulse).toFloat()
        val coneOut = (0.04 * pulse).toFloat()

        for (i in ci0..ci1) for (j in cj0..cj1) {
            if (idx >= PROP_POOL) break
            if (Math.floorMod(i * 73 + j * 41, 6) != 0) continue
            val px = i * cell + cell * 0.5f
            val py = j * cell + cell * 0.5f
            // Decorations stay outside the wall marble / guide corridor in BOTH motion modes.
            if (abs(px) < 4.0f) continue
            val slot = propSlots[idx++]
            val col = palette[Math.floorMod(i * 3 + j * 5, palette.size)]

            renderProp(slot,px,py,showToys,col,(sin(i * 1.7 + j) * 18.0).toFloat(),thump,coneOut)
        }
        while (idx < PROP_POOL) {
            setPropInScene(propSlots[idx++], false)
        }
    }

    private fun renderProp(slot: PropSlot,px: Float,py: Float,toy: Boolean,col: Int,yaw: Float,thump: Float,coneOut: Float) {
        if (slot.isToy != toy) {
            slot.isToy = toy
            swapEntityMesh(slot.body, if (toy) meshToy else meshBox, slot.bodyMat)
        }
        // Floating 3D wall shelf protruding from Z=0..0.75
        setTransform(slot.shelf, px, py - 0.55f, 0.36f, 0f, 0f, 0f, 1.15f, 0.12f, 0.72f)

        if (!toy) {
            // 3D beveled speaker box + tweeter + pulsing 3D woofer cone
            setTransform(slot.body, px, py + 0.05f, 0.38f, 0f, 0f, 0f, 0.76f * thump, 1.08f * thump, 0.64f * thump)
            slot.bodyMat.setLit(col, col, 0xffffffff.toInt(), metallic = 0.10f, roughness = 0.42f, clearCoat = 0.25f)
            setTransform(slot.detail1, px, py + 0.34f, 0.70f + coneOut * 0.4f, 0f, 0f, 0f, 0.13f, 0.13f, 0.08f)
            setTransform(slot.detail2, px, py - 0.12f, 0.70f + coneOut, 0f, 0f, 0f, 0.26f * thump, 0.26f * thump, 0.10f)
        } else {
            // 3D sculpted studio figurine bobbing gently on oak shelf
            setTransform(slot.body, px, py - 0.48f, 0.38f, 0f, yaw, 0f, 0.85f / thump, 0.85f * thump, 0.85f / thump)
            slot.bodyMat.setLit(col, col, 0xffffffff.toInt(), metallic = 0.04f, roughness = 0.26f, clearCoat = 0.72f)
            // Two subtle glossy 3D eyes on front of head
            setTransform(slot.detail1, px - 0.10f, py + 0.42f, 0.66f, 0f, 0f, 0f, 0.055f, 0.055f, 0.055f)
            setTransform(slot.detail2, px + 0.10f, py + 0.42f, 0.66f, 0f, 0f, 0f, 0.055f, 0.055f, 0.055f)
        }
        setPropInScene(slot, true)
    }

    private fun updateTrailAndParticles3D(t: Double, bi: Int, started: Boolean, accent: Int, wallBounce: Boolean, scaleX: Float, scaleY: Float, ySign: Float) {
        val showTrail = started && trailLength > 4 && theme.trail.additive &&
            theme.ball.material in listOf(BallMaterial.FLAME, BallMaterial.LAVA, BallMaterial.MOLTEN, BallMaterial.NEON)
        val clean=physicsRequested && studioOptions.physicsV2.steady
        val held=clean && physicsCourse?.let { c->c.carriers.any {t in it.start..it.end} || c.linear.any {t in it.start..it.end} }==true
        val count = if (showTrail && !held) min(if(clean) 4 else TRAIL_POOL, trailLength / 2) else 0
        for (k in 0 until TRAIL_POOL) {
            if (k < count) {
                val st = (t - (k + 2) * 0.016).coerceAtLeast(0.0)
                val f = 1f - k.toFloat() / count
                val sx: Float; val sy: Float; val sz: Float
                if(floorCourse!=null && floorRequested){
                    val p=floorCourse!!.at(st)
                    sx=p.x.toFloat();sy=p.y.toFloat();sz=Z_PAD_FRONT+p.lift.toFloat()+stableGuideRadius()
                } else if (wallBounce) {
                    wallBallAt(st, wallTrail)
                    sx = wallTrail[0]; sy = wallTrail[1]; sz = wallTrail[2] - 0.06f
                } else {
                    PlanarContact.at(timeline,st,samplePos)
                    sx = (samplePos.x * scaleX).toFloat()
                    sy = (samplePos.y * scaleY * ySign).toFloat()
                    sz = Z_PAD_FRONT + samplePos.z.toFloat() + stableGuideRadius()
                }
                val r = ((if(clean) .055f else .13f) * f * f).coerceAtLeast(0.008f)
                val col = theme.trail.colors.getOrElse((k * theme.trail.colors.size) / count) { accent }
                setTransform(trailEntities[k], sx, sy, sz, 0f, 0f, 0f, r, r, r)
                trailMats[k]?.setParameter(
                    "baseColor",
                    srgb(Color.red(col)) * f * 0.72f,
                    srgb(Color.green(col)) * f * 0.72f,
                    srgb(Color.blue(col)) * f * 0.72f,
                    f * (if(clean) .22f else .50f)
                )
                if (!trailInScene[k]) { scene.addEntity(trailEntities[k]); trailInScene[k] = true }
            } else if (trailInScene[k]) {
                scene.removeEntity(trailEntities[k]); trailInScene[k] = false
            }
        }

        // 3D Hit Burst Particles
        var pIdx = 0
        if (started && bi >= 0) {
            val age = t - timeline.beats[bi]
            val life = theme.particle.lifetime
            if (age in 0.0..life) {
                val pad = timeline.pads[bi]
                val px = if (wallBounce && bi < wallPadsX.size) wallPadsX[bi] else (pad.x * scaleX).toFloat()
                val py = if (wallBounce && bi < wallPadsY.size) wallPadsY[bi] else (pad.y * scaleY * ySign).toFloat()
                val burst = min(if (wallBounce && realisticMode) 3 else 14, theme.particle.count)
                val fade = (1.0 - age / life).toFloat().coerceIn(0f, 1f)
                for (k in 0 until burst) {
                    val seed = 12345 + bi * 197 + k * 17
                    val ang = hash01(seed) * 2.0 * PI
                    val spd = (0.55 + hash01(seed + 1) * 1.1).toFloat()
                    val vz = (0.6 + hash01(seed + 2) * 1.0).toFloat()
                    val x = px + (cos(ang) * spd * age).toFloat()
                    val y = py + (sin(ang) * spd * age).toFloat()
                    val z = Z_PAD_FRONT + max(0.02f, (vz * age - 1.8 * age * age).toFloat())
                    val r = (0.022f * fade).coerceAtLeast(0.005f)
                    val col = theme.particle.colors[k % theme.particle.colors.size]
                    setTransform(particleEntities[pIdx], x, y, z, 0f, 0f, 0f, r, r, r)
                    particleMats[pIdx]?.setParameter(
                        "baseColor",
                        srgb(Color.red(col)) * fade * 0.95f,
                        srgb(Color.green(col)) * fade * 0.95f,
                        srgb(Color.blue(col)) * fade * 0.95f,
                        fade * 0.72f
                    )
                    if (!particleInScene[pIdx]) { scene.addEntity(particleEntities[pIdx]); particleInScene[pIdx] = true }
                    pIdx++
                }
            }
        }
        while (pIdx < PARTICLE_POOL) {
            if (particleInScene[pIdx]) { scene.removeEntity(particleEntities[pIdx]); particleInScene[pIdx] = false }
            pIdx++
        }
    }

    private fun hash01(seed: Int): Double {
        var x = seed * 1664525 + 1013904223
        x = x xor (x ushr 16); x *= 0x45d9f3b; x = x xor (x ushr 16)
        return (x.toLong() and 0xffffffffL) / 4294967296.0
    }

    private fun setBallVisible(entity: Int) {
        if (activeBallEntity == entity) return
        if (activeBallEntity != -1) scene.removeEntity(activeBallEntity)
        if (entity != -1) scene.addEntity(entity)
        activeBallEntity = entity
    }

    private fun setSlotInScene(slot: PadSlot, visible: Boolean) {
        if (slot.inScene == visible) return
        slot.inScene = visible
        if (visible) {
            scene.addEntity(slot.padEntity)
            scene.addEntity(slot.rodA); scene.addEntity(slot.rodB)
            scene.addEntity(slot.sockA); scene.addEntity(slot.sockB)
        } else {
            scene.removeEntity(slot.padEntity)
            scene.removeEntity(slot.rodA); scene.removeEntity(slot.rodB)
            scene.removeEntity(slot.sockA); scene.removeEntity(slot.sockB)
        }
    }

    private fun setPropInScene(slot: PropSlot, visible: Boolean) {
        if (slot.inScene == visible) return
        slot.inScene = visible
        if (visible) {
            scene.addEntity(slot.shelf); scene.addEntity(slot.body)
            scene.addEntity(slot.detail1); scene.addEntity(slot.detail2)
        } else {
            scene.removeEntity(slot.shelf); scene.removeEntity(slot.body)
            scene.removeEntity(slot.detail1); scene.removeEntity(slot.detail2)
        }
    }

    private fun hideAllPools() {
        clearPersistentHardware()
        for (slot in padSlots) setSlotInScene(slot, false)
        for (slot in propSlots) setPropInScene(slot, false)
        hideStudioProps()
        for (i in 0 until RAIL_SEG_POOL) if (railSegInScene[i]) { scene.removeEntity(railSegEntities[i]); railSegInScene[i] = false }
        for (i in 0 until RAIL_PIN_POOL) if (railPinInScene[i]) { scene.removeEntity(railPinEntities[i]); railPinInScene[i] = false }
        for (i in 0 until TRAIL_POOL) if (trailInScene[i]) { scene.removeEntity(trailEntities[i]); trailInScene[i] = false }
        for (i in 0 until PARTICLE_POOL) if (particleInScene[i]) { scene.removeEntity(particleEntities[i]); particleInScene[i] = false }
    }

    private fun setTransform(entity: Int, tx: Float, ty: Float, tz: Float, rx: Float, ry: Float, rz: Float, sx: Float, sy: Float, sz: Float) {
        val stamp=transformStamps[entity] ?: TransformStamp().also{transformStamps.put(entity,it)}
        if(!stamp.changed(tx,ty,tz,rx,ry,rz,sx,sy,sz)) return
        Matrix.setIdentityM(tmpMat, 0)
        Matrix.translateM(tmpMat, 0, tx, ty, tz)
        if (rz != 0f) Matrix.rotateM(tmpMat, 0, rz, 0f, 0f, 1f)
        if (ry != 0f) Matrix.rotateM(tmpMat, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(tmpMat, 0, rx, 1f, 0f, 0f)
        Matrix.scaleM(tmpMat, 0, sx, sy, sz)
        val tm = engine.transformManager
        tm.setTransform(tm.getInstance(entity), tmpMat)
    }

    private fun MaterialInstance.setLit(
        base: Int, b: Int, acc: Int,
        metallic: Float = 0.1f, roughness: Float = 0.45f, clearCoat: Float = 0.2f, reflectance: Float = 0.5f,
        emissiveColor: Int = 0, emissiveStrength: Float = 0f,
        patternMode: Float = 0f, patternScale: Float = 1f, flash: Float = 0f, pulse: Float = 0f
    ) {
        val c=litStamps[this] ?: LitStamp().also{litStamps[this]=it}
        if(c.base!=base) {
            setParameter("baseColor",srgb(Color.red(base)),srgb(Color.green(base)),srgb(Color.blue(base)),1f);c.base=base
        }
        if(c.b!=b) {
            setParameter("colorB",srgb(Color.red(b)),srgb(Color.green(b)),srgb(Color.blue(b)),1f);c.b=b
        }
        if(c.acc!=acc) {
            setParameter("accentColor",srgb(Color.red(acc)),srgb(Color.green(acc)),srgb(Color.blue(acc)),1f);c.acc=acc
        }
        if(c.em!=emissiveColor || c.strength!=emissiveStrength) {
            setParameter("emissive",srgb(Color.red(emissiveColor)),srgb(Color.green(emissiveColor)),srgb(Color.blue(emissiveColor)),emissiveStrength)
            c.em=emissiveColor;c.strength=emissiveStrength
        }
        if(c.metal!=metallic || c.rough!=roughness || c.coat!=clearCoat || c.reflect!=reflectance) {
            setParameter("pbrParams",metallic,roughness,clearCoat,reflectance)
            c.metal=metallic;c.rough=roughness;c.coat=clearCoat;c.reflect=reflectance
        }
        if(c.mode!=patternMode || c.scale!=patternScale || c.flash!=flash || c.pulse!=pulse) {
            setParameter("patternParams",patternMode,patternScale,flash,pulse)
            c.mode=patternMode;c.scale=patternScale;c.flash=flash;c.pulse=pulse
        }
    }

    private fun MaterialInstance.setGlass(
        base: Int, acc: Int, roughness: Float, transmission: Float, ior: Float, clearCoat: Float,
        swirlMode: Float, pulse: Float, realisticFinish: Boolean = false, presetEmission: Float = 0f
    ) {
        setParameter("baseColor", srgb(Color.red(base)), srgb(Color.green(base)), srgb(Color.blue(base)), 1f)
        setParameter("accentColor", srgb(Color.red(acc)), srgb(Color.green(acc)), srgb(Color.blue(acc)), 1f)
        setParameter("glassParams", roughness, transmission, ior, clearCoat)
        setParameter("swirlParams", swirlMode, pulse, if(realisticFinish) 1f else 0f, presetEmission)
    }

    private fun srgb(v: Int): Float = linearColors[v.coerceIn(0,255)]

    fun destroy() {
        if(destroyed)return
        destroyed=true
        cancelPlanning();planningExecutor?.shutdownNow();onCourseStateChanged=null;courseCache.clear()
        clearPersistentHardware()
        hideLightFx()
        detachSurface()
        val em = EntityManager.get()
        fun kill(e: Int) {
            scene.removeEntity(e)
            engine.destroyEntity(e)
            em.destroy(e)
        }
        if(lightFxEntity!=0) kill(lightFxEntity)
        if(lightFxPoint!=0) kill(lightFxPoint)
        lightFxInstance?.let{engine.destroyMaterialInstance(it)}
        lightFxMaterial?.let{engine.destroyMaterial(it)}
        lightFxInstance=null;lightFxMaterial=null;lightFxEntity=0;lightFxPoint=0
        releaseBranding();brandMaterial?.let {engine.destroyMaterial(it)};brandMaterial=null
        for(part in studioParts) {kill(part.entity);engine.destroyMaterialInstance(part.material)}
        studioParts.clear()
        kill(wallEntity); kill(ballLitEntity); kill(ballGlassEntity); kill(ballCrystalEntity)
        kill(keyLightEntity); kill(rimLightEntity); kill(hitLightEntity)
        for (slot in padSlots) {
            kill(slot.padEntity); kill(slot.rodA); kill(slot.rodB); kill(slot.sockA); kill(slot.sockB)
            engine.destroyMaterialInstance(slot.padMat)
        }
        for (i in 0 until RAIL_SEG_POOL) { kill(railSegEntities[i]); railSegMats[i]?.let { engine.destroyMaterialInstance(it) } }
        for (i in 0 until RAIL_PIN_POOL) kill(railPinEntities[i])
        for (slot in propSlots) {
            kill(slot.shelf); kill(slot.body); kill(slot.detail1); kill(slot.detail2)
            engine.destroyMaterialInstance(slot.bodyMat); engine.destroyMaterialInstance(slot.detailMat)
        }
        for (i in 0 until TRAIL_POOL) { kill(trailEntities[i]); trailMats[i]?.let { engine.destroyMaterialInstance(it) } }
        for (i in 0 until PARTICLE_POOL) { kill(particleEntities[i]); particleMats[i]?.let { engine.destroyMaterialInstance(it) } }

        engine.destroyMaterialInstance(wallMat)
        engine.destroyMaterial(wallSurfaceMaterial)
        aiWallInstance?.let { engine.destroyMaterialInstance(it) }
        aiWallTexture?.let { engine.destroyTexture(it) }
        aiWallMaterial?.let { engine.destroyMaterial(it) }
        engine.destroyMaterialInstance(ballLitMat)
        engine.destroyMaterialInstance(ballGlassMat)
        engine.destroyMaterialInstance(ballCrystalMat)
        engine.destroyMaterialInstance(metalRodMat)
        engine.destroyMaterialInstance(darkSocketMat)
        engine.destroyMaterialInstance(chromeRailMat)
        engine.destroyMaterialInstance(pipeGlassMat)
        engine.destroyMaterialInstance(shelfMat)

        engine.destroyMaterial(matLit); engine.destroyMaterial(matGlass); engine.destroyMaterial(matGlow)
        meshWall.destroy(engine); meshSphere.destroy(engine); meshCrystal.destroy(engine)
        meshBox.destroy(engine); meshBar.destroy(engine); meshKey.destroy(engine)
        meshCyl.destroy(engine); meshTube.destroy(engine); meshPipe.destroy(engine); meshHex.destroy(engine); meshToy.destroy(engine)

        engine.destroyIndirectLight(iblBundle.indirectLight)
        engine.destroyTexture(iblBundle.reflections)
        engine.destroyColorGrading(colorGrading)
        engine.destroyCameraComponent(cameraEntity); em.destroy(cameraEntity)
        engine.destroyView(view); engine.destroyScene(scene); engine.destroyRenderer(renderer)
        engine.destroy()
        readBuf=null;litStamps.clear();transformStamps.clear()
        visualMusic=null;visualDirector=null;floorCourse=null;physicsCourse=null
        floorHardware=null;persistentHardware=null
    }
}
