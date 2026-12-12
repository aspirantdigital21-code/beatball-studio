package com.pxr.beatball.theme.styles

data class PadPreset(val id: String, val name: String, val category: String, val shape: PadShape,
    val colors: IntArray, val edgeColor: Int, val metallic: Float, val roughness: Float,
    val clearCoat: Float, val emissiveStrength: Float, val patternMode: Float, val patternScale: Float,
    val mountHint: String, val scaleHint: Float) {
    fun style(base: PadStyle) = base.copy(shape=shape, colors=colors, edge=edgeColor)
}

object PadCatalog {
    const val AUTO = "AUTO"
    val all: List<PadPreset> = listOf(
        PadPreset("ROSEWOOD_MARIMBA", "Rosewood Marimba", "Musical keys", PadShape.PIANO_BAR, intArrayOf(0xff9d492b.toInt(), 0xfff7ba70.toInt()), 0xffc68d42.toInt(), 0.10f, 0.46f, 0.28f, 0.65f, 80f, 3f, "Build 84 piano_bar mount", 1f),
        PadPreset("IVORY_PIANO_KEY", "Ivory Piano Key", "Musical keys", PadShape.MECHANICAL, intArrayOf(0xfffff4d6.toInt(), 0xff29252a.toInt()), 0xffe8d9b8.toInt(), 0.05f, 0.22f, 0.85f, 0.35f, 81f, 4f, "Build 84 mechanical mount", 1f),
        PadPreset("STEEL_GLOCKENSPIEL", "Steel Glockenspiel", "Musical keys", PadShape.PIANO_BAR, intArrayOf(0xffaabbd0.toInt(), 0xffffffff.toInt()), 0xff84d9ff.toInt(), 0.9f, 0.18f, 0.65f, 1.0f, 82f, 5f, "Build 84 piano_bar mount", 1f),
        PadPreset("BAMBOO_XYLOPHONE", "Bamboo Xylophone", "Musical keys", PadShape.ROUNDED, intArrayOf(0xffc59d53.toInt(), 0xff668d42.toInt()), 0xffe5cb85.toInt(), 0.05f, 0.68f, 0.10f, 0.4f, 83f, 6f, "Build 84 rounded mount", 1f),
        PadPreset("BRASS_VIBRAPHONE", "Brass Vibraphone", "Musical keys", PadShape.PIANO_BAR, intArrayOf(0xffc5a046.toInt(), 0xff6c421b.toInt()), 0xffffde8c.toInt(), 0.85f, 0.27f, 0.5f, 1.0f, 84f, 7f, "Build 84 piano_bar mount", 1f),
        PadPreset("BLACK_EBONY_KEY", "Black Ebony Key", "Musical keys", PadShape.MECHANICAL, intArrayOf(0xff242326.toInt(), 0xff8f6f46.toInt()), 0xffe0b46a.toInt(), 0.15f, 0.3f, 0.65f, 0.7f, 85f, 3f, "Build 84 mechanical mount", 1f),
        PadPreset("CANDY_SYNTH_KEY", "Candy Synth Key", "Musical keys", PadShape.PILL, intArrayOf(0xfff447a3.toInt(), 0xff7939f0.toInt()), 0xff8fffff.toInt(), 0.05f, 0.18f, 0.8f, 1.4f, 86f, 4f, "Build 84 pill mount", 1f),
        PadPreset("CARBON_MIDI_BAR", "Carbon MIDI Bar", "Musical keys", PadShape.PIANO_BAR, intArrayOf(0xff182331.toInt(), 0xff46566b.toInt()), 0xff43f4df.toInt(), 0.45f, 0.4f, 0.32f, 1.1f, 87f, 5f, "Build 84 piano_bar mount", 1f),
        PadPreset("PEARL_ACCORDION", "Pearl Accordion", "Musical keys", PadShape.MECHANICAL, intArrayOf(0xffece4f0.toInt(), 0xffb8b1d5.toInt()), 0xfff8c4ff.toInt(), 0.25f, 0.25f, 0.85f, 0.8f, 88f, 6f, "Build 84 mechanical mount", 1f),
        PadPreset("COPPER_TONGUE_KEY", "Copper Tongue Key", "Musical keys", PadShape.ROUNDED, intArrayOf(0xffb45d33.toInt(), 0xff387e73.toInt()), 0xffffb57d.toInt(), 0.8f, 0.34f, 0.4f, 0.9f, 89f, 7f, "Build 84 rounded mount", 1f),
        PadPreset("AQUA_HOLLOW_PIPE", "Aqua Hollow Pipe", "Tubes and cylinders", PadShape.TUBE, intArrayOf(0xff159eac.toInt(), 0xffb1f9ff.toInt()), 0xff74ffec.toInt(), 0.12f, 0.16f, 0.85f, 1.5f, 90f, 3f, "Build 84 tube mount", 1f),
        PadPreset("AMBER_RESONATOR", "Amber Resonator", "Tubes and cylinders", PadShape.BOOMWHACKER, intArrayOf(0xffb75913.toInt(), 0xffffdb91.toInt()), 0xffffab42.toInt(), 0.26f, 0.25f, 0.74f, 1.5f, 91f, 4f, "Build 84 boomwhacker mount", 1f),
        PadPreset("ULTRAVIOLET_CYLINDER", "Ultraviolet Cylinder", "Tubes and cylinders", PadShape.NEON_CYLINDER, intArrayOf(0xff4821a9.toInt(), 0xffef4bff.toInt()), 0xffef90ff.toInt(), 0.22f, 0.2f, 0.8f, 2.4f, 92f, 5f, "Build 84 neon_cylinder mount", 1f),
        PadPreset("FROSTED_TUBE", "Frosted Tube", "Tubes and cylinders", PadShape.TUBE, intArrayOf(0xffc5e6ee.toInt(), 0xff5d9cb6.toInt()), 0xffe9ffff.toInt(), 0.08f, 0.35f, 0.6f, 0.65f, 93f, 6f, "Build 84 tube mount", 1f),
        PadPreset("CANDY_BOOMWHACKER", "Candy Boomwhacker", "Tubes and cylinders", PadShape.BOOMWHACKER, intArrayOf(0xfffe2868.toInt(), 0xffffde42.toInt()), 0xffffffff.toInt(), 0.0f, 0.3f, 0.7f, 1.0f, 94f, 7f, "Build 84 boomwhacker mount", 1f),
        PadPreset("CHROME_EXHAUST", "Chrome Exhaust", "Tubes and cylinders", PadShape.TUBE, intArrayOf(0xffa2b0bc.toInt(), 0xff253844.toInt()), 0xffeff9ff.toInt(), 0.96f, 0.14f, 0.7f, 0.6f, 95f, 3f, "Build 84 tube mount", 1f),
        PadPreset("REACTOR_CAPSULE", "Reactor Capsule", "Tubes and cylinders", PadShape.NEON_CYLINDER, intArrayOf(0xff1d393b.toInt(), 0xff54ff4b.toInt()), 0xffb5ff65.toInt(), 0.45f, 0.22f, 0.65f, 2.6f, 96f, 4f, "Build 84 neon_cylinder mount", 1f),
        PadPreset("CORAL_ORGAN_PIPE", "Coral Organ Pipe", "Tubes and cylinders", PadShape.BOOMWHACKER, intArrayOf(0xffff766a.toInt(), 0xfffce3bd.toInt()), 0xffffcebc.toInt(), 0.06f, 0.35f, 0.55f, 0.8f, 97f, 5f, "Build 84 boomwhacker mount", 1f),
        PadPreset("SAPPHIRE_LIGHT_ROD", "Sapphire Light Rod", "Tubes and cylinders", PadShape.NEON_CYLINDER, intArrayOf(0xff1032a2.toInt(), 0xff39a7ff.toInt()), 0xffa9efff.toInt(), 0.32f, 0.12f, 0.85f, 2.5f, 98f, 6f, "Build 84 neon_cylinder mount", 1f),
        PadPreset("OBSIDIAN_RING_TUBE", "Obsidian Ring Tube", "Tubes and cylinders", PadShape.TUBE, intArrayOf(0xff20232e.toInt(), 0xff7b4e8c.toInt()), 0xffca72ff.toInt(), 0.65f, 0.28f, 0.7f, 1.2f, 99f, 7f, "Build 84 tube mount", 1f),
        PadPreset("BRONZE_CYMBAL", "Bronze Cymbal", "Discs and bumpers", PadShape.DRUM_DISC, intArrayOf(0xffbb8b42.toInt(), 0xffffe2a0.toInt()), 0xffffecc1.toInt(), 0.92f, 0.3f, 0.4f, 0.7f, 100f, 3f, "Build 84 drum_disc mount", 1f),
        PadPreset("RUBBER_DRUM_HEAD", "Rubber Drum Head", "Discs and bumpers", PadShape.DRUM_DISC, intArrayOf(0xff2a2c32.toInt(), 0xfff15840.toInt()), 0xffd0d0d0.toInt(), 0.05f, 0.8f, 0.05f, 0.3f, 101f, 4f, "Build 84 drum_disc mount", 1f),
        PadPreset("SILVER_SNARE_PLATE", "Silver Snare Plate", "Discs and bumpers", PadShape.PLATE, intArrayOf(0xffbdc8d6.toInt(), 0xff404d62.toInt()), 0xffeaf4ff.toInt(), 0.85f, 0.25f, 0.55f, 0.8f, 102f, 5f, "Build 84 plate mount", 1f),
        PadPreset("ARCADE_BUMPER", "Arcade Bumper", "Discs and bumpers", PadShape.DRUM_DISC, intArrayOf(0xffea254c.toInt(), 0xffffe4a5.toInt()), 0xfffff56d.toInt(), 0.18f, 0.25f, 0.8f, 2.0f, 103f, 6f, "Build 84 drum_disc mount", 1f),
        PadPreset("VINYL_RECORD", "Vinyl Record", "Discs and bumpers", PadShape.PLATE, intArrayOf(0xff1b1b22.toInt(), 0xffecbb4f.toInt()), 0xfff5f2ed.toInt(), 0.05f, 0.3f, 0.65f, 0.5f, 104f, 7f, "Build 84 plate mount", 1f),
        PadPreset("PORCELAIN_SAUCER", "Porcelain Saucer", "Discs and bumpers", PadShape.PLATE, intArrayOf(0xfff8efe2.toInt(), 0xff4d7a9c.toInt()), 0xffc7e0eb.toInt(), 0.02f, 0.23f, 0.88f, 0.5f, 105f, 3f, "Build 84 plate mount", 1f),
        PadPreset("JADE_GONG", "Jade Gong", "Discs and bumpers", PadShape.DRUM_DISC, intArrayOf(0xff1d7352.toInt(), 0xffc1cf68.toInt()), 0xffd2f9a7.toInt(), 0.35f, 0.35f, 0.55f, 0.8f, 106f, 4f, "Build 84 drum_disc mount", 1f),
        PadPreset("CARBON_RACING_DISC", "Carbon Racing Disc", "Discs and bumpers", PadShape.PLATE, intArrayOf(0xff293137.toInt(), 0xffe52d38.toInt()), 0xffe9ecec.toInt(), 0.45f, 0.42f, 0.35f, 1.2f, 107f, 5f, "Build 84 plate mount", 1f),
        PadPreset("DISCO_DRUM", "Disco Drum", "Discs and bumpers", PadShape.DRUM_DISC, intArrayOf(0xffcf9cf6.toInt(), 0xff49cfe2.toInt()), 0xfffff2cb.toInt(), 0.72f, 0.17f, 0.85f, 1.7f, 108f, 6f, "Build 84 drum_disc mount", 1f),
        PadPreset("SUNBURST_BUMPER", "Sunburst Bumper", "Discs and bumpers", PadShape.PLATE, intArrayOf(0xffd85e15.toInt(), 0xfff9cf38.toInt()), 0xffffec99.toInt(), 0.48f, 0.32f, 0.6f, 1.7f, 109f, 7f, "Build 84 plate mount", 1f),
        PadPreset("AMETHYST_PRISM", "Amethyst Prism", "Geometric", PadShape.HEXAGON, intArrayOf(0xff61279a.toInt(), 0xffcf9bfa.toInt()), 0xffe6cfff.toInt(), 0.30f, 0.14f, 0.9f, 1.4f, 110f, 3f, "Build 84 hexagon mount", 1f),
        PadPreset("BASALT_HEX", "Basalt Hex", "Geometric", PadShape.ROCK, intArrayOf(0xff3b4248.toInt(), 0xff777c82.toInt()), 0xffec8d43.toInt(), 0.08f, 0.84f, 0.04f, 0.6f, 111f, 4f, "Build 84 rock mount", 1f),
        PadPreset("EMERALD_FACET", "Emerald Facet", "Geometric", PadShape.HEXAGON, intArrayOf(0xff0e7551.toInt(), 0xff75f9a9.toInt()), 0xffb9ffdb.toInt(), 0.34f, 0.19f, 0.85f, 1.3f, 112f, 5f, "Build 84 hexagon mount", 1f),
        PadPreset("METEOR_STONE", "Meteor Stone", "Geometric", PadShape.ROCK, intArrayOf(0xff52463e.toInt(), 0xffa79784.toInt()), 0xffff854a.toInt(), 0.18f, 0.88f, 0.04f, 1.0f, 113f, 6f, "Build 84 rock mount", 1f),
        PadPreset("DIAMOND_TILE", "Diamond Tile", "Geometric", PadShape.HEXAGON, intArrayOf(0xffb9d6df.toInt(), 0xffffffff.toInt()), 0xff92daff.toInt(), 0.52f, 0.12f, 0.95f, 1.1f, 114f, 7f, "Build 84 hexagon mount", 1f),
        PadPreset("INDUSTRIAL_GEAR", "Industrial Gear", "Geometric", PadShape.MECHANICAL, intArrayOf(0xff596678.toInt(), 0xffc2c9ce.toInt()), 0xfff8a34d.toInt(), 0.88f, 0.32f, 0.4f, 0.7f, 115f, 3f, "Build 84 mechanical mount", 1f),
        PadPreset("LAPIS_MONOLITH", "Lapis Monolith", "Geometric", PadShape.ROCK, intArrayOf(0xff1a3488.toInt(), 0xffd2a43e.toInt()), 0xff90b1ff.toInt(), 0.28f, 0.48f, 0.35f, 0.9f, 116f, 4f, "Build 84 rock mount", 1f),
        PadPreset("HOLOGRAM_HEX", "Hologram Hex", "Geometric", PadShape.HEXAGON, intArrayOf(0xff2ad2ca.toInt(), 0xffc247ff.toInt()), 0xffe4f6ff.toInt(), 0.52f, 0.17f, 0.85f, 2.1f, 117f, 5f, "Build 84 hexagon mount", 1f),
        PadPreset("SANDSTONE_BLOCK", "Sandstone Block", "Geometric", PadShape.ROCK, intArrayOf(0xffc69d72.toInt(), 0xff7d5234.toInt()), 0xfff3d5a2.toInt(), 0.02f, 0.91f, 0.02f, 0.35f, 118f, 6f, "Build 84 rock mount", 1f),
        PadPreset("CIRCUIT_MODULE", "Circuit Module", "Geometric", PadShape.MECHANICAL, intArrayOf(0xff164d38.toInt(), 0xffc3a448.toInt()), 0xff6bff9e.toInt(), 0.38f, 0.35f, 0.45f, 1.9f, 119f, 7f, "Build 84 mechanical mount", 1f),
        PadPreset("LOTUS_PETAL", "Lotus Petal", "Organic and festive", PadShape.PETAL, intArrayOf(0xffea73ae.toInt(), 0xfffff1d1.toInt()), 0xfffdc4e7.toInt(), 0.03f, 0.42f, 0.45f, 0.8f, 120f, 3f, "Build 84 petal mount", 1f),
        PadPreset("MINT_JELLY", "Mint Jelly", "Organic and festive", PadShape.PILL, intArrayOf(0xff5ee1ae.toInt(), 0xffd2ffcc.toInt()), 0xffe5ffff.toInt(), 0.02f, 0.21f, 0.9f, 1.0f, 121f, 4f, "Build 84 pill mount", 1f),
        PadPreset("PUMPKIN_CUSHION", "Pumpkin Cushion", "Organic and festive", PadShape.ROUNDED, intArrayOf(0xffe87521.toInt(), 0xff577d36.toInt()), 0xffffd3a0.toInt(), 0.04f, 0.63f, 0.16f, 0.8f, 122f, 5f, "Build 84 rounded mount", 1f),
        PadPreset("OCEAN_SHELL", "Ocean Shell", "Organic and festive", PadShape.PETAL, intArrayOf(0xffeac7a0.toInt(), 0xffbc8cc3.toInt()), 0xfffdf0eb.toInt(), 0.2f, 0.38f, 0.62f, 0.5f, 123f, 6f, "Build 84 petal mount", 1f),
        PadPreset("PEPPERMINT_CANDY", "Peppermint Candy", "Organic and festive", PadShape.PILL, intArrayOf(0xffe62545.toInt(), 0xfffff5e8.toInt()), 0xffffb7c8.toInt(), 0.03f, 0.25f, 0.85f, 1.2f, 124f, 7f, "Build 84 pill mount", 1f),
        PadPreset("LAVA_PEBBLE", "Lava Pebble", "Organic and festive", PadShape.ROCK, intArrayOf(0xff442323.toInt(), 0xffe35e24.toInt()), 0xffffa636.toInt(), 0.10f, 0.8f, 0.08f, 2.0f, 125f, 3f, "Build 84 rock mount", 1f),
        PadPreset("GILDED_DIYA_PETAL", "Gilded Diya Petal", "Organic and festive", PadShape.PETAL, intArrayOf(0xffb77426.toInt(), 0xfffbcc59.toInt()), 0xfffff0a6.toInt(), 0.68f, 0.29f, 0.55f, 1.7f, 126f, 4f, "Build 84 petal mount", 1f),
        PadPreset("CLOUD_MARSHMALLOW", "Cloud Marshmallow", "Organic and festive", PadShape.ROUNDED, intArrayOf(0xfff5f6fc.toInt(), 0xffa8bdeb.toInt()), 0xffffffff.toInt(), 0.0f, 0.8f, 0.06f, 0.35f, 127f, 5f, "Build 84 rounded mount", 1f),
        PadPreset("DRAGON_SCALE", "Dragon Scale", "Organic and festive", PadShape.HEXAGON, intArrayOf(0xff235d61.toInt(), 0xff79a748.toInt()), 0xffd0ed91.toInt(), 0.45f, 0.45f, 0.55f, 1.0f, 128f, 6f, "Build 84 hexagon mount", 1f),
        PadPreset("FESTIVAL_CONFETTI_KEY", "Festival Confetti Key", "Organic and festive", PadShape.PILL, intArrayOf(0xfff12d79.toInt(), 0xff2ac5e8.toInt()), 0xfffbe243.toInt(), 0.12f, 0.28f, 0.8f, 1.5f, 129f, 7f, "Build 84 pill mount", 1f)
    )
    private val byId = all.associateBy { it.id }
    fun find(id: String): PadPreset? = byId[id]
    fun normalize(id: String): String = if (id in byId) id else AUTO
}
