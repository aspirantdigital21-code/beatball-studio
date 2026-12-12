package com.pxr.beatball.theme.styles

data class BackgroundPreset(val id: String, val name: String, val category: String,
    val a: Int, val b: Int, val accent: Int, val mode: Float, val scale: Float,
    val roughness: Float, val metallic: Float, val clearCoat: Float, val pulseStrength: Float)

object BackgroundCatalog {
    const val AUTO = "AUTO"
    val all: List<BackgroundPreset> = listOf(
        BackgroundPreset("SLATE_ACOUSTIC_PANELS", "Slate Acoustic Panels", "Architecture", 0xff253241.toInt(), 0xff465868.toInt(), 0xffa8c9d9.toInt(), 30f, 18f, 0.76f, 0.08f, 0.12f, 0.08f),
        BackgroundPreset("VELVET_THEATER", "Velvet Theater", "Architecture", 0xff3a183a.toInt(), 0xff712b4b.toInt(), 0xffd48a9b.toInt(), 31f, 14f, 0.92f, 0.0f, 0.0f, 0.12f),
        BackgroundPreset("WHITE_GALLERY_SLATS", "White Gallery Slats", "Architecture", 0xffecece8.toInt(), 0xffa4adb4.toInt(), 0xffffffff.toInt(), 32f, 22f, 0.68f, 0.0f, 0.10f, 0.16f),
        BackgroundPreset("ART_DECO_BRASS", "Art Deco Brass", "Architecture", 0xff2c333b.toInt(), 0xff8c713d.toInt(), 0xffe8bc69.toInt(), 33f, 14f, 0.42f, 0.45f, 0.45f, 0.20f),
        BackgroundPreset("CONCRETE_BRUTALIST", "Concrete Brutalist", "Architecture", 0xff8a9193.toInt(), 0xff555d62.toInt(), 0xffbdc5c5.toInt(), 34f, 13f, 0.91f, 0.0f, 0.0f, 0.24f),
        BackgroundPreset("BLUE_SOUND_FOAM", "Blue Sound Foam", "Architecture", 0xff183c60.toInt(), 0xff376e89.toInt(), 0xff7ebad3.toInt(), 35f, 24f, 0.91f, 0.0f, 0.0f, 0.08f),
        BackgroundPreset("INDUSTRIAL_RIVETS", "Industrial Rivets", "Architecture", 0xff485461.toInt(), 0xff232a34.toInt(), 0xffa6b8c8.toInt(), 36f, 18f, 0.42f, 0.65f, 0.3f, 0.12f),
        BackgroundPreset("GLASS_OFFICE_GRID", "Glass Office Grid", "Architecture", 0xff527b8b.toInt(), 0xff173b50.toInt(), 0xffc9f0f9.toInt(), 37f, 16f, 0.25f, 0.25f, 0.8f, 0.16f),
        BackgroundPreset("WARM_BRICKWORK", "Warm Brickwork", "Architecture", 0xffa36347.toInt(), 0xff673d35.toInt(), 0xffe7b69c.toInt(), 38f, 22f, 0.9f, 0.0f, 0.0f, 0.20f),
        BackgroundPreset("JAPANESE_SHOJI", "Japanese Shoji", "Architecture", 0xffd5c7a7.toInt(), 0xff5d4837.toInt(), 0xfffff2d9.toInt(), 39f, 12f, 0.75f, 0.0f, 0.12f, 0.24f),
        BackgroundPreset("COBALT_CERAMIC", "Cobalt Ceramic", "Materials", 0xff2c51a0.toInt(), 0xffe1edf1.toInt(), 0xfff4f5ea.toInt(), 40f, 19f, 0.32f, 0.02f, 0.62f, 0.08f),
        BackgroundPreset("CALACATTA_VEINS", "Calacatta Veins", "Materials", 0xfff1ede5.toInt(), 0xffc7c2b8.toInt(), 0xff8d8375.toInt(), 41f, 11f, 0.24f, 0.0f, 0.65f, 0.12f),
        BackgroundPreset("BLACK_NERO_MARBLE", "Black Nero Marble", "Materials", 0xff26272e.toInt(), 0xff41444d.toInt(), 0xffdbb97e.toInt(), 42f, 15f, 0.22f, 0.05f, 0.75f, 0.16f),
        BackgroundPreset("CONFETTI_TERRAZZO", "Confetti Terrazzo", "Materials", 0xffe8dac8.toInt(), 0xff567c7d.toInt(), 0xffbe6b6a.toInt(), 43f, 32f, 0.69f, 0.0f, 0.23f, 0.20f),
        BackgroundPreset("WALNUT_GRAIN", "Walnut Grain", "Materials", 0xff734827.toInt(), 0xffb7804b.toInt(), 0xffdca878.toInt(), 44f, 15f, 0.55f, 0.0f, 0.32f, 0.24f),
        BackgroundPreset("WEATHERED_OAK", "Weathered Oak", "Materials", 0xffb19c75.toInt(), 0xff70684f.toInt(), 0xffe0d7b7.toInt(), 45f, 16f, 0.78f, 0.0f, 0.12f, 0.08f),
        BackgroundPreset("CORK_MOSAIC", "Cork Mosaic", "Materials", 0xff9f7248.toInt(), 0xffc89d67.toInt(), 0xff65482c.toInt(), 46f, 28f, 0.9f, 0.0f, 0.0f, 0.12f),
        BackgroundPreset("POLISHED_GRANITE", "Polished Granite", "Materials", 0xff343942.toInt(), 0xff8c8d97.toInt(), 0xffcdd3d2.toInt(), 47f, 40f, 0.35f, 0.08f, 0.5f, 0.16f),
        BackgroundPreset("TRAVERTINE", "Travertine", "Materials", 0xffd6c1a1.toInt(), 0xffab977c.toInt(), 0xfff4e6cc.toInt(), 48f, 15f, 0.75f, 0.0f, 0.15f, 0.20f),
        BackgroundPreset("SANDBLASTED_CONCRETE", "Sandblasted Concrete", "Materials", 0xff93968f.toInt(), 0xff757c79.toInt(), 0xffcbd3d1.toInt(), 49f, 42f, 0.98f, 0.0f, 0.0f, 0.24f),
        BackgroundPreset("CYAN_CIRCUIT_BOARD", "Cyan Circuit Board", "Cyber and neon", 0xff0f263b.toInt(), 0xff1b4654.toInt(), 0xff33f7f1.toInt(), 50f, 21f, 0.42f, 0.23f, 0.4f, 0.08f),
        BackgroundPreset("MAGENTA_LASER_GRID", "Magenta Laser Grid", "Cyber and neon", 0xff20142f.toInt(), 0xff41204e.toInt(), 0xfff94ecf.toInt(), 51f, 19f, 0.4f, 0.2f, 0.5f, 0.12f),
        BackgroundPreset("HEX_REACTOR", "Hex Reactor", "Cyber and neon", 0xff132e34.toInt(), 0xff2f5a5f.toInt(), 0xffa1f76b.toInt(), 52f, 18f, 0.45f, 0.35f, 0.32f, 0.16f),
        BackgroundPreset("CYBER_CHEVRON", "Cyber Chevron", "Cyber and neon", 0xff263651.toInt(), 0xff161f36.toInt(), 0xff74ecd9.toInt(), 53f, 19f, 0.36f, 0.48f, 0.35f, 0.20f),
        BackgroundPreset("MATRIX_RAIN", "Matrix Rain", "Cyber and neon", 0xff0d2017.toInt(), 0xff1f4d31.toInt(), 0xff7cfc82.toInt(), 54f, 28f, 0.76f, 0.04f, 0.18f, 0.24f),
        BackgroundPreset("SYNTHWAVE_HORIZON", "Synthwave Horizon", "Cyber and neon", 0xff221a43.toInt(), 0xffa23c87.toInt(), 0xfff7bc76.toInt(), 55f, 13f, 0.48f, 0.08f, 0.4f, 0.08f),
        BackgroundPreset("HOLOGRAM_SCANLINES", "Hologram Scanlines", "Cyber and neon", 0xff162e4d.toInt(), 0xff3e6482.toInt(), 0xff88f9e7.toInt(), 56f, 23f, 0.35f, 0.3f, 0.55f, 0.12f),
        BackgroundPreset("BINARY_PIXEL_MOSAIC", "Binary Pixel Mosaic", "Cyber and neon", 0xff191d33.toInt(), 0xff3d59a1.toInt(), 0xffc6e9fc.toInt(), 57f, 35f, 0.55f, 0.1f, 0.32f, 0.16f),
        BackgroundPreset("OPTICAL_INTERFERENCE", "Optical Interference", "Cyber and neon", 0xff231a45.toInt(), 0xff78449d.toInt(), 0xffe3aaff.toInt(), 58f, 16f, 0.36f, 0.18f, 0.5f, 0.20f),
        BackgroundPreset("PULSE_EQUALIZER", "Pulse Equalizer", "Cyber and neon", 0xff15252d.toInt(), 0xff1c5663.toInt(), 0xffffd24a.toInt(), 59f, 22f, 0.45f, 0.2f, 0.4f, 0.24f),
        BackgroundPreset("DEEP_STARFIELD", "Deep Starfield", "Space", 0xff080f2a.toInt(), 0xff252f59.toInt(), 0xffe0e9ff.toInt(), 60f, 32f, 0.78f, 0.0f, 0.1f, 0.08f),
        BackgroundPreset("PURPLE_NEBULA", "Purple Nebula", "Space", 0xff1c1539.toInt(), 0xff813c90.toInt(), 0xfff1a6da.toInt(), 61f, 8f, 0.75f, 0.0f, 0.05f, 0.12f),
        BackgroundPreset("AURORA_BOREALIS", "Aurora Borealis", "Space", 0xff09293b.toInt(), 0xff147b79.toInt(), 0xffa5f5a8.toInt(), 62f, 9f, 0.65f, 0.0f, 0.15f, 0.16f),
        BackgroundPreset("METEOR_SHOWER", "Meteor Shower", "Space", 0xff121929.toInt(), 0xff3e5172.toInt(), 0xffffd5a3.toInt(), 63f, 17f, 0.78f, 0.0f, 0.1f, 0.20f),
        BackgroundPreset("LUNAR_CRATERS", "Lunar Craters", "Space", 0xff555a62.toInt(), 0xff90969e.toInt(), 0xffc5c8c9.toInt(), 64f, 19f, 0.94f, 0.0f, 0.0f, 0.24f),
        BackgroundPreset("SATURN_RINGS", "Saturn Rings", "Space", 0xff29223c.toInt(), 0xffa68774.toInt(), 0xffe7cda5.toInt(), 65f, 10f, 0.7f, 0.0f, 0.12f, 0.08f),
        BackgroundPreset("GALAXY_SPIRAL", "Galaxy Spiral", "Space", 0xff101b3a.toInt(), 0xff5b438e.toInt(), 0xffd9a5ff.toInt(), 66f, 8f, 0.72f, 0.0f, 0.12f, 0.12f),
        BackgroundPreset("SOLAR_FLARE", "Solar Flare", "Space", 0xff4b1a2a.toInt(), 0xffcf5827.toInt(), 0xffffd96a.toInt(), 67f, 11f, 0.58f, 0.0f, 0.22f, 0.16f),
        BackgroundPreset("OCEAN_RIPPLES", "Ocean Ripples", "Nature", 0xff0c5676.toInt(), 0xff368eac.toInt(), 0xffb4f4ea.toInt(), 68f, 17f, 0.38f, 0.0f, 0.5f, 0.20f),
        BackgroundPreset("DESERT_DUNES", "Desert Dunes", "Nature", 0xffc89458.toInt(), 0xffe5c597.toInt(), 0xfffce6b6.toInt(), 69f, 11f, 0.85f, 0.0f, 0.0f, 0.24f),
        BackgroundPreset("SNOW_CRYSTALS", "Snow Crystals", "Nature", 0xffb5cbd9.toInt(), 0xffe8f4f7.toInt(), 0xffffffff.toInt(), 70f, 24f, 0.7f, 0.0f, 0.22f, 0.08f),
        BackgroundPreset("TROPICAL_LEAVES", "Tropical Leaves", "Nature", 0xff173c37.toInt(), 0xff3d7751.toInt(), 0xffa6d685.toInt(), 71f, 16f, 0.68f, 0.0f, 0.25f, 0.12f),
        BackgroundPreset("MOUNTAIN_SILHOUETTES", "Mountain Silhouettes", "Nature", 0xff34495c.toInt(), 0xff748a97.toInt(), 0xffd9d8be.toInt(), 72f, 8f, 0.85f, 0.0f, 0.0f, 0.16f),
        BackgroundPreset("CHERRY_BLOSSOM", "Cherry Blossom", "Nature", 0xfff2c6cf.toInt(), 0xffb56e92.toInt(), 0xfffff0ec.toInt(), 73f, 19f, 0.78f, 0.0f, 0.12f, 0.20f),
        BackgroundPreset("RANGOLI_MANDALA", "Rangoli Mandala", "Festive and graphic", 0xff4b2357.toInt(), 0xffd15d63.toInt(), 0xffffd477.toInt(), 74f, 13f, 0.62f, 0.0f, 0.25f, 0.24f),
        BackgroundPreset("FESTIVAL_LANTERNS", "Festival Lanterns", "Festive and graphic", 0xff571b2b.toInt(), 0xffa74132.toInt(), 0xfffbd276.toInt(), 75f, 15f, 0.5f, 0.1f, 0.4f, 0.08f),
        BackgroundPreset("CONFETTI_PARADE", "Confetti Parade", "Festive and graphic", 0xff342f64.toInt(), 0xffea5c8c.toInt(), 0xff56e9d2.toInt(), 76f, 30f, 0.52f, 0.08f, 0.35f, 0.12f),
        BackgroundPreset("MEMPHIS_GEOMETRY", "Memphis Geometry", "Festive and graphic", 0xfff2d8b5.toInt(), 0xff5379c2.toInt(), 0xffdf5a8d.toInt(), 77f, 19f, 0.76f, 0.0f, 0.1f, 0.16f),
        BackgroundPreset("ART_NOUVEAU_VINES", "Art Nouveau Vines", "Festive and graphic", 0xff234b47.toInt(), 0xff8da168.toInt(), 0xffddc994.toInt(), 78f, 17f, 0.72f, 0.05f, 0.2f, 0.20f),
        BackgroundPreset("KALEIDOSCOPE", "Kaleidoscope", "Festive and graphic", 0xff35255a.toInt(), 0xff9e4b91.toInt(), 0xfff7d58a.toInt(), 79f, 12f, 0.45f, 0.15f, 0.5f, 0.24f)
    ) + IndianBackgroundPack.all
    private val byId = all.associateBy { it.id }
    fun find(id: String): BackgroundPreset? = byId[id]
    fun normalize(id: String): String = if (id in byId) id else AUTO
}
