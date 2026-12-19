package com.pxr.beatball.theme.styles

/** Spatial effect selection. The shader mode is a unique geometric/temporal mask, not a color filter. */
object LightFxCatalog {
    const val OFF="OFF"
    data class Effect(val id:String,val name:String,val category:String,val mode:Int,
        val primary:Int,val secondary:Int,val ballLocal:Boolean,val speed:Float,val light:Float)
    val all=listOf(
        Effect("FAN_OF_GOD_RAYS","Fan of God Rays","Light Beams",1,0xffffc478.toInt(),0xfffff2c5.toInt(),false,1.0f,0.75f),
        Effect("WINDOW_SUN_SHAFTS","Window Sun Shafts","Light Beams",2,0xffffe2a7.toInt(),0xfffff7db.toInt(),false,0.8f,0.65f),
        Effect("CROSSING_SEARCHLIGHTS","Crossing Searchlights","Light Beams",3,0xff8adfff.toInt(),0xffdfb2ff.toInt(),false,1.1f,0.85f),
        Effect("LIGHTHOUSE_SWEEP","Lighthouse Sweep","Light Beams",4,0xffd6f2ff.toInt(),0xff83a4ff.toInt(),false,0.65f,0.8f),
        Effect("PRISM_SHAFTS","Prism Shafts","Light Beams",5,0xffff98e8.toInt(),0xff72f4ff.toInt(),false,0.8f,0.7f),
        Effect("LASER_FAN","Laser Fan","Lasers",6,0xff42faff.toInt(),0xff8467ff.toInt(),false,1.2f,0.9f),
        Effect("SCANNING_GRID","Scanning Grid","Lasers",7,0xff57ffad.toInt(),0xff5cd4ff.toInt(),false,0.85f,0.6f),
        Effect("LASER_X","Laser X","Lasers",8,0xffff427e.toInt(),0xff58e7ff.toInt(),false,1.1f,0.8f),
        Effect("LASER_TUNNEL","Laser Tunnel","Lasers",9,0xff85a2ff.toInt(),0xffff75ef.toInt(),false,1.0f,0.85f),
        Effect("LISSAJOUS_LASER","Lissajous Laser","Lasers",10,0xffa6ff64.toInt(),0xff6af3ff.toInt(),false,1.0f,0.75f),
        Effect("LIGHTNING_BOLT","Lightning Bolt","Electric",11,0xffc3ecff.toInt(),0xff8486ff.toInt(),true,1.0f,1.0f),
        Effect("FORKED_ELECTRICITY","Forked Electricity","Electric",12,0xffe1c1ff.toInt(),0xff54d9ff.toInt(),true,1.0f,1.1f),
        Effect("TESLA_ARCS","Tesla Arcs","Electric",13,0xff86b6ff.toInt(),0xffff86f6.toInt(),true,0.9f,1.0f),
        Effect("ELECTRIC_WEB","Electric Web","Electric",14,0xff78fbff.toInt(),0xffd2e1ff.toInt(),true,0.8f,0.95f),
        Effect("SHOCK_BRANCHES","Shock Branches","Electric",15,0xfff5e4ff.toInt(),0xff8d86ff.toInt(),true,1.1f,1.05f),
        Effect("ORBIT_HALO","Orbit Halo","Halos",16,0xffffdc8a.toInt(),0xfffff6c5.toInt(),true,0.75f,0.7f),
        Effect("DOUBLE_ORBIT","Double Orbit","Halos",17,0xff6dcbff.toInt(),0xffff8adb.toInt(),true,0.85f,0.75f),
        Effect("CROWN_HALO","Crown Halo","Halos",18,0xffffe2a0.toInt(),0xfffff5e4.toInt(),true,0.65f,0.65f),
        Effect("HELIX_RIBBON","Helix Ribbon","Halos",19,0xff91f2ff.toInt(),0xffd2a1ff.toInt(),true,1.0f,0.8f),
        Effect("ORBITAL_SATELLITES","Orbital Satellites","Halos",20,0xffb8ffdb.toInt(),0xffb5a6ff.toInt(),true,0.8f,0.7f),
        Effect("SHOCKWAVE_RINGS","Shockwave Rings","Impact Waves",21,0xfffff0ba.toInt(),0xffffae64.toInt(),true,1.0f,0.9f),
        Effect("TRIPLE_RIPPLE","Triple Ripple","Impact Waves",22,0xff91eaff.toInt(),0xffad9dff.toInt(),true,0.9f,0.85f),
        Effect("DIAMOND_PULSE","Diamond Pulse","Impact Waves",23,0xffffe69d.toInt(),0xffd0ffdd.toInt(),true,1.0f,0.9f),
        Effect("STARBURST_IMPACT","Starburst Impact","Impact Waves",24,0xfffff5d0.toInt(),0xffff8d50.toInt(),true,1.0f,1.0f),
        Effect("PETAL_SHOCKWAVE","Petal Shockwave","Impact Waves",25,0xffff9edb.toInt(),0xffa8d9ff.toInt(),true,0.9f,0.8f),
        Effect("MOVING_SPOTLIGHT_POOLS","Moving Spotlight Pools","Projections",26,0xffffe5b5.toInt(),0xff92d7ff.toInt(),false,0.75f,0.95f),
        Effect("ROTATING_GOBO","Rotating Gobo","Projections",27,0xfff7d896.toInt(),0xffbcabff.toInt(),false,0.7f,0.7f),
        Effect("DISCO_DOTS","Disco Dots","Projections",28,0xffff8cd0.toInt(),0xff83f1ff.toInt(),false,1.0f,0.9f),
        Effect("VENETIAN_SHADOWS","Venetian Shadows","Projections",29,0xffffebbc.toInt(),0xffe4e9ff.toInt(),false,0.6f,0.6f),
        Effect("PRISMATIC_WINDOW","Prismatic Window","Projections",30,0xffffbde9.toInt(),0xff78eaff.toInt(),false,0.75f,0.7f),
        Effect("WATER_CAUSTIC_PATTERN","Water Caustic Pattern","Water and Caustics",31,0xff8ef7ff.toInt(),0xff4cb7ff.toInt(),false,0.75f,0.75f),
        Effect("POOL_REFRACTION_PATTERN","Pool Refraction Pattern","Water and Caustics",32,0xff75ffd6.toInt(),0xffb6eaff.toInt(),false,0.65f,0.65f),
        Effect("OCEAN_RIPPLE_LIGHT","Ocean Ripple Light","Water and Caustics",33,0xff80caff.toInt(),0xffd4f9ff.toInt(),false,0.75f,0.7f),
        Effect("CRYSTAL_SPECTRUM","Crystal Spectrum","Water and Caustics",34,0xffe9faff.toInt(),0xffd1a4ff.toInt(),false,0.8f,0.8f),
        Effect("RAIN_REFRACTION","Rain Refraction","Water and Caustics",35,0xffb0e4ff.toInt(),0xff9cbbff.toInt(),false,0.9f,0.65f),
        Effect("AURORA_CURTAINS","Aurora Curtains","Atmosphere",36,0xff70ffb5.toInt(),0xffa385ff.toInt(),false,0.65f,0.7f),
        Effect("NEBULA_WISPS","Nebula Wisps","Atmosphere",37,0xffc18aff.toInt(),0xff6de2ff.toInt(),false,0.55f,0.65f),
        Effect("FLOATING_BOKEH","Floating Bokeh","Atmosphere",38,0xffffdb9b.toInt(),0xffb9e5ff.toInt(),false,0.7f,0.6f),
        Effect("STARLIGHT_FIELD","Starlight Field","Atmosphere",39,0xffd5e9ff.toInt(),0xfff5cbff.toInt(),false,0.75f,0.65f),
        Effect("DUST_IN_LIGHT","Dust in Light","Atmosphere",40,0xffffdfad.toInt(),0xfffff8db.toInt(),false,0.6f,0.6f),
        Effect("LED_EDGE_RAILS","LED Edge Rails","Neon Architecture",41,0xff66eaff.toInt(),0xffff78d1.toInt(),false,0.9f,0.8f),
        Effect("EQUALIZER_WALL","Equalizer Wall","Neon Architecture",42,0xff9cff80.toInt(),0xff82c7ff.toInt(),false,0.9f,0.9f),
        Effect("CHEVRON_FLOW","Chevron Flow","Neon Architecture",43,0xffff84cf.toInt(),0xff70efff.toInt(),false,1.0f,0.75f),
        Effect("HEX_NEON_CELLS","Hex Neon Cells","Neon Architecture",44,0xffb1a1ff.toInt(),0xff85ffde.toInt(),false,0.8f,0.75f),
        Effect("CIRCUIT_TRACES","Circuit Traces","Neon Architecture",45,0xff7dffdf.toInt(),0xff80adff.toInt(),false,0.9f,0.75f),
        Effect("SPIRAL_VORTEX","Spiral Vortex","Energy Shapes",46,0xff90a9ff.toInt(),0xffff9cf0.toInt(),true,0.95f,0.85f),
        Effect("SACRED_GEOMETRY","Sacred Geometry","Energy Shapes",47,0xffffda8d.toInt(),0xfffff1c2.toInt(),true,0.65f,0.65f),
        Effect("ENERGY_CROSS","Energy Cross","Energy Shapes",48,0xffa3edff.toInt(),0xfffff4d2.toInt(),true,0.9f,0.85f),
        Effect("RADIAL_DIAL","Radial Dial","Energy Shapes",49,0xffbafcff.toInt(),0xffc1a8ff.toInt(),true,0.7f,0.7f),
        Effect("KALEIDOSCOPE_BLOOM","Kaleidoscope Bloom","Energy Shapes",50,0xffffb0e1.toInt(),0xffb0fff0.toInt(),true,0.85f,0.8f)
    )
    private val byId=all.associateBy{it.id}
    fun find(id:String?):Effect?=byId[id]
    fun normalize(id:String?):String=find(id)?.id ?: OFF
}
