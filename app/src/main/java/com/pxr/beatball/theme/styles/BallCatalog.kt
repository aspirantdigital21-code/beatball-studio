package com.pxr.beatball.theme.styles

data class BallPreset(val id: String, val name: String, val category: String, val materialType: BallMaterial,
    val shape: BallShape, val colors: IntArray, val glowColor: Int, val radiusScale: Float,
    val metallic: Float, val roughness: Float, val clearCoat: Float, val transmission: Float,
    val ior: Float, val emissiveStrength: Float, val patternMode: Float, val patternScale: Float) {
    fun style(base: BallStyle) = base.copy(material=materialType, shape=shape, colors=colors, glow=glowColor)
}

object BallCatalog {
    const val AUTO = "AUTO"
    val all: List<BallPreset> = listOf(
        BallPreset("CLEAR_QUARTZ", "Clear Quartz", "Glass and gemstones", BallMaterial.GLASS, BallShape.CIRCLE, intArrayOf(0xffe8f8ff.toInt(), 0xffffffff.toInt()), 0xffafe8ff.toInt(), 1f, 0.0f, 0.04f, 0.9f, 0.95f, 1.46f, 0.0f, 130f, 3f),
        BallPreset("RUBY_CUT", "Ruby Cut", "Glass and gemstones", BallMaterial.RUBY, BallShape.DIAMOND, intArrayOf(0xffc91044.toInt(), 0xffff738b.toInt()), 0xffff3467.toInt(), 1f, 0.05f, 0.07f, 0.9f, 0.65f, 1.76f, 0.2f, 131f, 4f),
        BallPreset("SAPPHIRE_GLASS", "Sapphire Glass", "Glass and gemstones", BallMaterial.GLASS, BallShape.CIRCLE, intArrayOf(0xff1249c9.toInt(), 0xff8ed4ff.toInt()), 0xff3d9cff.toInt(), 1f, 0.02f, 0.05f, 0.95f, 0.83f, 1.77f, 0.15f, 132f, 5f),
        BallPreset("EMERALD_GEM", "Emerald Gem", "Glass and gemstones", BallMaterial.CRYSTAL, BallShape.DIAMOND, intArrayOf(0xff087f4a.toInt(), 0xffbcffd4.toInt()), 0xff42ff9f.toInt(), 1f, 0.05f, 0.09f, 0.85f, 0.72f, 1.57f, 0.2f, 133f, 6f),
        BallPreset("AMETHYST_CRYSTAL", "Amethyst Crystal", "Glass and gemstones", BallMaterial.CRYSTAL, BallShape.DIAMOND, intArrayOf(0xff8130ad.toInt(), 0xfff0c0ff.toInt()), 0xffd88fff.toInt(), 1f, 0.05f, 0.08f, 0.9f, 0.76f, 1.54f, 0.2f, 134f, 7f),
        BallPreset("SMOKY_TOPAZ", "Smoky Topaz", "Glass and gemstones", BallMaterial.GLASS, BallShape.CIRCLE, intArrayOf(0xffa36838.toInt(), 0xfff4c987.toInt()), 0xffffb465.toInt(), 1f, 0.04f, 0.13f, 0.72f, 0.7f, 1.62f, 0.08f, 135f, 3f),
        BallPreset("OPAL_MARBLE", "Opal Marble", "Glass and gemstones", BallMaterial.RAINBOW_MARBLE, BallShape.CIRCLE, intArrayOf(0xfff4ebff.toInt(), 0xff71dce2.toInt()), 0xffff96ce.toInt(), 1f, 0.06f, 0.14f, 0.93f, 0.62f, 1.45f, 0.2f, 136f, 4f),
        BallPreset("OBSIDIAN_GLASS", "Obsidian Glass", "Glass and gemstones", BallMaterial.GLASS, BallShape.CIRCLE, intArrayOf(0xff242337.toInt(), 0xff78659b.toInt()), 0xffaa9bff.toInt(), 1f, 0.1f, 0.08f, 0.85f, 0.35f, 1.52f, 0.05f, 137f, 5f),
        BallPreset("AQUAMARINE", "Aquamarine", "Glass and gemstones", BallMaterial.CRYSTAL, BallShape.DIAMOND, intArrayOf(0xff4bbfbf.toInt(), 0xffd7ffef.toInt()), 0xff77ffe7.toInt(), 1f, 0.03f, 0.06f, 0.9f, 0.84f, 1.58f, 0.1f, 138f, 6f),
        BallPreset("AMBER_INCLUSION", "Amber Inclusion", "Glass and gemstones", BallMaterial.EMBER_GLASS, BallShape.CIRCLE, intArrayOf(0xffe0851f.toInt(), 0xff73340f.toInt()), 0xffffb746.toInt(), 1f, 0.02f, 0.1f, 0.9f, 0.67f, 1.54f, 0.35f, 139f, 7f),
        BallPreset("MIRROR_CHROME", "Mirror Chrome", "Metals and alloys", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xffc7d0d7.toInt(), 0xffffffff.toInt()), 0xffa9cfff.toInt(), 1f, 1.0f, 0.08f, 0.8f, 0.0f, 1.45f, 0.0f, 140f, 3f),
        BallPreset("BRUSHED_STEEL", "Brushed Steel", "Metals and alloys", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xff677988.toInt(), 0xffd0d8e0.toInt()), 0xffeef3ff.toInt(), 1f, 0.95f, 0.32f, 0.25f, 0.0f, 1.45f, 0.0f, 141f, 4f),
        BallPreset("POLISHED_GOLD", "Polished Gold", "Metals and alloys", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xffd8a338.toInt(), 0xfffff0a0.toInt()), 0xffffd16a.toInt(), 1f, 1.0f, 0.12f, 0.75f, 0.0f, 1.45f, 0.0f, 142f, 5f),
        BallPreset("OXIDIZED_COPPER", "Oxidized Copper", "Metals and alloys", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xffa45533.toInt(), 0xff438b79.toInt()), 0xffc98b62.toInt(), 1f, 0.82f, 0.45f, 0.18f, 0.0f, 1.45f, 0.0f, 143f, 6f),
        BallPreset("BLACK_TITANIUM", "Black Titanium", "Metals and alloys", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xff252b36.toInt(), 0xff596d88.toInt()), 0xff7cb9ff.toInt(), 1f, 0.95f, 0.26f, 0.45f, 0.0f, 1.45f, 0.0f, 144f, 7f),
        BallPreset("ROSE_GOLD", "Rose Gold", "Metals and alloys", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xffd59183.toInt(), 0xffffe2cc.toInt()), 0xffffb5a1.toInt(), 1f, 0.93f, 0.15f, 0.85f, 0.0f, 1.45f, 0.0f, 145f, 3f),
        BallPreset("DAMASCUS_ALLOY", "Damascus Alloy", "Metals and alloys", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xff4d5563.toInt(), 0xffc5cdd3.toInt()), 0xff97afcb.toInt(), 1f, 0.85f, 0.3f, 0.55f, 0.0f, 1.45f, 0.0f, 146f, 4f),
        BallPreset("BRONZE_PATINA", "Bronze Patina", "Metals and alloys", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xff7a5a31.toInt(), 0xff56957a.toInt()), 0xffb8be71.toInt(), 1f, 0.7f, 0.55f, 0.2f, 0.0f, 1.45f, 0.0f, 147f, 5f),
        BallPreset("LIQUID_MERCURY", "Liquid Mercury", "Metals and alloys", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xff9badc5.toInt(), 0xffedf4ff.toInt()), 0xffc5ddff.toInt(), 1f, 1.0f, 0.045f, 0.95f, 0.0f, 1.45f, 0.0f, 148f, 6f),
        BallPreset("IRIDESCENT_NIOBIUM", "Iridescent Niobium", "Metals and alloys", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xff4769d7.toInt(), 0xffd52ab0.toInt()), 0xff7ffff0.toInt(), 1f, 0.85f, 0.19f, 0.8f, 0.0f, 1.45f, 0.1f, 149f, 7f),
        BallPreset("PLASMA_CORE", "Plasma Core", "Energy and fire", BallMaterial.NEON, BallShape.CIRCLE, intArrayOf(0xff2639d4.toInt(), 0xffab3cff.toInt()), 0xffc4a2ff.toInt(), 1f, 0.15f, 0.25f, 0.65f, 0.0f, 1.45f, 2.1f, 150f, 3f),
        BallPreset("SOLAR_FIREBALL", "Solar Fireball", "Energy and fire", BallMaterial.FLAME, BallShape.CIRCLE, intArrayOf(0xffda290a.toInt(), 0xffffe86b.toInt()), 0xffff8c19.toInt(), 1f, 0.05f, 0.27f, 0.5f, 0.0f, 1.45f, 2.6f, 151f, 4f),
        BallPreset("MAGMA_CRUST", "Magma Crust", "Energy and fire", BallMaterial.LAVA, BallShape.CIRCLE, intArrayOf(0xff321c23.toInt(), 0xfff15a18.toInt()), 0xffffb12f.toInt(), 1f, 0.1f, 0.65f, 0.15f, 0.0f, 1.45f, 2.2f, 152f, 5f),
        BallPreset("TOXIC_REACTOR", "Toxic Reactor", "Energy and fire", BallMaterial.NEON, BallShape.CIRCLE, intArrayOf(0xff07382a.toInt(), 0xff86f626.toInt()), 0xffb9ff4f.toInt(), 1f, 0.25f, 0.22f, 0.75f, 0.0f, 1.45f, 2.4f, 153f, 6f),
        BallPreset("LIGHTNING_ORB", "Lightning Orb", "Energy and fire", BallMaterial.NEON, BallShape.CIRCLE, intArrayOf(0xff20377c.toInt(), 0xffe3f4ff.toInt()), 0xff8bdbff.toInt(), 1f, 0.1f, 0.2f, 0.8f, 0.0f, 1.45f, 2.2f, 154f, 7f),
        BallPreset("PINK_LASER", "Pink Laser", "Energy and fire", BallMaterial.NEON, BallShape.CIRCLE, intArrayOf(0xff65134f.toInt(), 0xffff48b5.toInt()), 0xffffa4e9.toInt(), 1f, 0.3f, 0.18f, 0.8f, 0.0f, 1.45f, 2.4f, 155f, 3f),
        BallPreset("ICE_ENERGY", "Ice Energy", "Energy and fire", BallMaterial.NEON, BallShape.CIRCLE, intArrayOf(0xff317baf.toInt(), 0xffc5f7ff.toInt()), 0xff9fffff.toInt(), 1f, 0.12f, 0.16f, 0.85f, 0.0f, 1.45f, 1.5f, 156f, 4f),
        BallPreset("VOID_SINGULARITY", "Void Singularity", "Energy and fire", BallMaterial.SWIRL, BallShape.CIRCLE, intArrayOf(0xff100b24.toInt(), 0xff6959dd.toInt()), 0xffc584ff.toInt(), 1f, 0.25f, 0.28f, 0.65f, 0.0f, 1.45f, 1.5f, 157f, 5f),
        BallPreset("MOLTEN_METAL", "Molten Metal", "Energy and fire", BallMaterial.MOLTEN, BallShape.CIRCLE, intArrayOf(0xffac350f.toInt(), 0xffffe19f.toInt()), 0xffffaf2c.toInt(), 1f, 0.68f, 0.3f, 0.65f, 0.0f, 1.45f, 1.9f, 158f, 6f),
        BallPreset("AURORA_ORB", "Aurora Orb", "Energy and fire", BallMaterial.NEON, BallShape.CIRCLE, intArrayOf(0xff14446d.toInt(), 0xff4fe3ba.toInt()), 0xffa4ffcc.toInt(), 1f, 0.2f, 0.24f, 0.75f, 0.0f, 1.45f, 1.6f, 159f, 7f),
        BallPreset("BASKETBALL", "Basketball", "Sports and iconic", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xffc96925.toInt(), 0xff28201e.toInt()), 0xffe9aa6c.toInt(), 1f, 0.0f, 0.85f, 0.05f, 0.0f, 1.45f, 0.0f, 160f, 3f),
        BallPreset("FOOTBALL", "Football", "Sports and iconic", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xfff1f1e5.toInt(), 0xff222731.toInt()), 0xffdce5e7.toInt(), 1f, 0.0f, 0.6f, 0.2f, 0.0f, 1.45f, 0.0f, 161f, 4f),
        BallPreset("TENNIS_BALL", "Tennis Ball", "Sports and iconic", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xffcde34b.toInt(), 0xfff5f5db.toInt()), 0xffeeffab.toInt(), 1f, 0.0f, 0.95f, 0.02f, 0.0f, 1.45f, 0.0f, 162f, 5f),
        BallPreset("BASEBALL", "Baseball", "Sports and iconic", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xfffaedda.toInt(), 0xffa82a32.toInt()), 0xfffff9ed.toInt(), 1f, 0.0f, 0.68f, 0.15f, 0.0f, 1.45f, 0.0f, 163f, 6f),
        BallPreset("GOLF_BALL", "Golf Ball", "Sports and iconic", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xfff1f3f4.toInt(), 0xffbec6d1.toInt()), 0xffffffff.toInt(), 1f, 0.0f, 0.45f, 0.4f, 0.0f, 1.45f, 0.0f, 164f, 7f),
        BallPreset("BOWLING_BALL", "Bowling Ball", "Sports and iconic", BallMaterial.SWIRL, BallShape.CIRCLE, intArrayOf(0xff44268b.toInt(), 0xffe150a8.toInt()), 0xffc2baff.toInt(), 1f, 0.15f, 0.16f, 0.95f, 0.0f, 1.45f, 0.03f, 165f, 3f),
        BallPreset("BILLIARD_EIGHT", "Billiard Eight", "Sports and iconic", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xff171a21.toInt(), 0xfff3f0dc.toInt()), 0xffffffff.toInt(), 1f, 0.05f, 0.13f, 0.9f, 0.0f, 1.45f, 0.0f, 166f, 4f),
        BallPreset("VOLLEYBALL", "Volleyball", "Sports and iconic", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xfff7ebd2.toInt(), 0xff2d72d0.toInt()), 0xfff2d44f.toInt(), 1f, 0.0f, 0.5f, 0.3f, 0.0f, 1.45f, 0.0f, 167f, 5f),
        BallPreset("RED_CRICKET_BALL", "Red Cricket Ball", "Sports and iconic", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xff9e252b.toInt(), 0xffe8d9b9.toInt()), 0xffcf8b86.toInt(), 1f, 0.02f, 0.45f, 0.55f, 0.0f, 1.45f, 0.0f, 168f, 6f),
        BallPreset("MONSTER_CAPTURE_BALL", "Monster Capture Ball", "Sports and iconic", BallMaterial.POKE, BallShape.CIRCLE, intArrayOf(0xffe52b32.toInt(), 0xfff4f4f4.toInt()), 0xff171b25.toInt(), 1f, 0.08f, 0.17f, 0.9f, 0.0f, 1.45f, 0.05f, 7f, 7f),
        BallPreset("EARTH_MARBLE", "Earth Marble", "Art and planets", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xff2564b1.toInt(), 0xff548d48.toInt()), 0xffe5f5ff.toInt(), 1f, 0.03f, 0.45f, 0.35f, 0.0f, 1.45f, 0.0f, 170f, 3f),
        BallPreset("JUPITER_BANDS", "Jupiter Bands", "Art and planets", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xffd4ad86.toInt(), 0xff9e6146.toInt()), 0xfffae0b5.toInt(), 1f, 0.02f, 0.52f, 0.25f, 0.0f, 1.45f, 0.0f, 171f, 4f),
        BallPreset("LUNAR_STONE", "Lunar Stone", "Art and planets", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xff81858a.toInt(), 0xff454b54.toInt()), 0xffd7d9d9.toInt(), 1f, 0.02f, 0.9f, 0.03f, 0.0f, 1.45f, 0.0f, 172f, 5f),
        BallPreset("OCEAN_PLANET", "Ocean Planet", "Art and planets", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xff0d537f.toInt(), 0xff50b9d2.toInt()), 0xffe4ffff.toInt(), 1f, 0.04f, 0.2f, 0.85f, 0.0f, 1.45f, 0.05f, 173f, 6f),
        BallPreset("PORCELAIN_KINTSUGI", "Porcelain Kintsugi", "Art and planets", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xfff6e7d0.toInt(), 0xffca9d40.toInt()), 0xffffda88.toInt(), 1f, 0.18f, 0.24f, 0.7f, 0.0f, 1.45f, 0.0f, 174f, 7f),
        BallPreset("DISCO_MIRROR", "Disco Mirror", "Art and planets", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xffa0b2cd.toInt(), 0xfff0d2fe.toInt()), 0xffeaf8ff.toInt(), 1f, 0.95f, 0.13f, 0.85f, 0.0f, 1.45f, 0.4f, 175f, 3f),
        BallPreset("CANDY_SWIRL", "Candy Swirl", "Art and planets", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xfff33d76.toInt(), 0xfffffae7.toInt()), 0xffffc9d9.toInt(), 1f, 0.02f, 0.25f, 0.9f, 0.0f, 1.45f, 0.05f, 176f, 4f),
        BallPreset("FESTIVE_LANTERN", "Festive Lantern", "Art and planets", BallMaterial.NEON, BallShape.CIRCLE, intArrayOf(0xffce3d29.toInt(), 0xfff9be47.toInt()), 0xffffe79d.toInt(), 1f, 0.08f, 0.4f, 0.5f, 0.0f, 1.45f, 1.8f, 177f, 5f),
        BallPreset("CONFETTI_MARBLE", "Confetti Marble", "Art and planets", BallMaterial.GLOSSY, BallShape.CIRCLE, intArrayOf(0xfff6eada.toInt(), 0xffa84bd5.toInt()), 0xff2ce0c0.toInt(), 1f, 0.08f, 0.25f, 0.8f, 0.0f, 1.45f, 0.2f, 178f, 6f),
        BallPreset("PEARLESCENT_SHELL", "Pearlescent Shell", "Art and planets", BallMaterial.PEARL, BallShape.CIRCLE, intArrayOf(0xfff4e4de.toInt(), 0xffafc5d8.toInt()), 0xfffff1d3.toInt(), 1f, 0.28f, 0.19f, 0.9f, 0.0f, 1.45f, 0.05f, 179f, 7f)
    )
    private val byId = all.associateBy { it.id }
    fun find(id: String): BallPreset? = byId[id]
    fun normalize(id: String): String = if (id in byId) id else AUTO
}
