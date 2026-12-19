package com.pxr.beatball.theme.styles

import kotlin.math.*

/** Authored lighting rigs, independent from camera, geometry and audio. RGB swatches are sRGB. */
object LightingCatalog {
    const val AUTO = "AUTO"
    data class Direction(val x:Float,val y:Float,val z:Float)
    data class Color(val r:Float,val g:Float,val b:Float)
    data class Rig(val key:Float,val fill:Float,val ambient:Float,
        val keyDirection:Direction,val fillDirection:Direction,
        val keyColor:Color,val fillColor:Color,val ev:Float,val bloom:Float,
        val ao:Float,val penumbra:Float,val impact:Float)
    data class Preset(val id:String,val name:String,val category:String,val swatches:List<Int>,val rig:Rig)
    private fun direction(azimuth:Float,elevation:Float):Direction {
        val a=azimuth.toDouble()*PI/180.0
        val e=elevation.toDouble()*PI/180.0
        return Direction((sin(a)*cos(e)).toFloat(),(-sin(e)).toFloat(),(-cos(a)*cos(e)).toFloat())
    }
    private fun linear(v:Int):Float {
        val s=v/255f
        return if(s<=.04045f) s/12.92f else ((s+.055f)/1.055f).pow(2.4f)
    }
    private fun color(rgb:Int)=Color(linear((rgb shr 16) and 255),linear((rgb shr 8) and 255),linear(rgb and 255))
    private fun preset(id:String,name:String,category:String,keyRgb:Int,fillRgb:Int,
        key:Float,fill:Float,ambient:Float,az:Float,el:Float,fillAz:Float,fillEl:Float,
        ev:Float,bloom:Float,ao:Float,penumbra:Float,impact:Float)=Preset(id,name,category,
        listOf(0xff18202a.toInt(),fillRgb or 0xff000000.toInt(),keyRgb or 0xff000000.toInt()),
        Rig(key*1000f,fill*1000f,ambient*1000f,direction(az,el),direction(fillAz,fillEl),
            color(keyRgb),color(fillRgb),ev,bloom,ao,penumbra,impact))
    val all:List<Preset> = listOf(
        preset("PREMIUM_SOFTBOX", "Premium Softbox", "Studio", 0xfff3e4, 0xdceaff, 92.0f, 38.0f, 40.0f, -28.0f, 30.0f, 35.0f, 18.0f, 0.0f, 0.13f, 1.05f, 1.0f, 0.8f),
        preset("HIGH_KEY_WHITE", "High Key White", "Studio", 0xffffff, 0xf4fbff, 115.0f, 62.0f, 60.0f, -18.0f, 38.0f, 45.0f, 24.0f, 0.3f, 0.07f, 0.65f, 1.5f, 0.6f),
        preset("PRODUCT_PHOTOGRAPHY", "Product Photography", "Studio", 0xfffaf0, 0xcbdfff, 105.0f, 27.0f, 35.0f, -45.0f, 35.0f, 48.0f, 20.0f, 0.0f, 0.09f, 1.2f, 0.8f, 0.65f),
        preset("BEAUTY_DISH", "Beauty Dish", "Studio", 0xffe4d4, 0xf5e9ff, 83.0f, 42.0f, 42.0f, 0.0f, 48.0f, 45.0f, 12.0f, 0.15f, 0.12f, 0.8f, 1.7f, 0.7f),
        preset("EDITORIAL_CONTRAST", "Editorial Contrast", "Studio", 0xfff5e6, 0xa5c7ff, 105.0f, 12.0f, 20.0f, -58.0f, 25.0f, 52.0f, 18.0f, -0.25f, 0.1f, 1.35f, 0.5f, 0.9f),
        preset("DARK_CINEMATIC", "Dark Cinematic", "Cinema", 0xffe0ab, 0x7699ff, 70.0f, 12.0f, 15.0f, -48.0f, 29.0f, 60.0f, 12.0f, -0.45f, 0.17f, 1.4f, 0.7f, 1.2f),
        preset("FILM_NOIR", "Film Noir", "Cinema", 0xffffff, 0xb6c9df, 85.0f, 5.0f, 10.0f, -65.0f, 20.0f, 60.0f, 8.0f, -0.55f, 0.03f, 1.45f, 0.32f, 0.45f),
        preset("TEAL_AND_AMBER", "Teal and Amber", "Cinema", 0xffb970, 0x65dcff, 84.0f, 38.0f, 24.0f, -36.0f, 32.0f, 55.0f, 18.0f, -0.1f, 0.18f, 1.15f, 0.8f, 1.2f),
        preset("MIDNIGHT_MOVIE", "Midnight Movie", "Cinema", 0xb1cbff, 0x6b80ff, 58.0f, 18.0f, 19.0f, -52.0f, 48.0f, 50.0f, 20.0f, -0.3f, 0.16f, 1.2f, 0.8f, 1.0f),
        preset("DRAMATIC_SPOTLIGHT", "Dramatic Spotlight", "Cinema", 0xfff1cf, 0xb4ccff, 110.0f, 8.0f, 12.0f, 12.0f, 57.0f, -52.0f, 10.0f, -0.35f, 0.11f, 1.45f, 0.45f, 0.75f),
        preset("GOLDEN_HOUR", "Golden Hour", "Natural", 0xffd095, 0xb9daff, 90.0f, 28.0f, 29.0f, -58.0f, 16.0f, 48.0f, 30.0f, 0.05f, 0.13f, 1.05f, 1.1f, 0.8f),
        preset("MORNING_SUN", "Morning Sun", "Natural", 0xfff0c2, 0xc4e1ff, 108.0f, 35.0f, 43.0f, -35.0f, 24.0f, 55.0f, 20.0f, 0.1f, 0.08f, 0.85f, 1.1f, 0.65f),
        preset("CLOUDY_DAY", "Cloudy Day", "Natural", 0xe2ecff, 0xf2f6ff, 70.0f, 47.0f, 63.0f, -12.0f, 55.0f, 40.0f, 32.0f, 0.1f, 0.04f, 0.7f, 1.8f, 0.45f),
        preset("DESERT_SUN", "Desert Sun", "Natural", 0xffdb9e, 0xffead1, 130.0f, 16.0f, 28.0f, -40.0f, 59.0f, 52.0f, 15.0f, -0.25f, 0.05f, 1.25f, 0.35f, 0.65f),
        preset("MOONLIGHT", "Moonlight", "Natural", 0xb7d5ff, 0x718fff, 58.0f, 12.0f, 17.0f, -35.0f, 52.0f, 55.0f, 16.0f, -0.35f, 0.15f, 1.3f, 0.9f, 0.8f),
        preset("CYBERPUNK_PINK_BLUE", "Cyberpunk Pink Blue", "Neon", 0xff53cc, 0x36aaff, 79.0f, 52.0f, 21.0f, -42.0f, 25.0f, 52.0f, 20.0f, 0.1f, 0.25f, 1.15f, 0.8f, 1.5f),
        preset("ELECTRIC_VIOLET", "Electric Violet", "Neon", 0xa475ff, 0x5ad8ff, 90.0f, 34.0f, 22.0f, -30.0f, 42.0f, 42.0f, 18.0f, 0.0f, 0.24f, 1.2f, 0.9f, 1.4f),
        preset("LASER_RED_CYAN", "Laser Red Cyan", "Neon", 0xff565c, 0x54f9ff, 87.0f, 46.0f, 16.0f, -55.0f, 20.0f, 55.0f, 18.0f, -0.1f, 0.22f, 1.3f, 0.55f, 1.5f),
        preset("ACID_GREEN", "Acid Green", "Neon", 0xc0ff50, 0x7a73ff, 92.0f, 28.0f, 21.0f, -38.0f, 33.0f, 52.0f, 20.0f, 0.0f, 0.2f, 1.1f, 0.7f, 1.3f),
        preset("ARCADE_SUNSET", "Arcade Sunset", "Neon", 0xff8d44, 0xeb66ff, 94.0f, 45.0f, 25.0f, -48.0f, 25.0f, 50.0f, 28.0f, 0.05f, 0.25f, 1.05f, 0.8f, 1.4f),
        preset("CHAMPAGNE_GOLD", "Champagne Gold", "Luxury", 0xffe2a0, 0xfff3dd, 100.0f, 38.0f, 45.0f, -30.0f, 40.0f, 48.0f, 22.0f, 0.05f, 0.12f, 0.95f, 1.35f, 0.8f),
        preset("DIAMOND_ICE", "Diamond Ice", "Luxury", 0xe5faff, 0x9bd7ff, 115.0f, 49.0f, 56.0f, -42.0f, 35.0f, 48.0f, 25.0f, 0.15f, 0.19f, 1.05f, 0.9f, 1.0f),
        preset("ROSE_GOLD", "Rose Gold", "Luxury", 0xffb5a7, 0xead9ff, 90.0f, 40.0f, 38.0f, -32.0f, 29.0f, 50.0f, 22.0f, 0.05f, 0.13f, 0.9f, 1.25f, 0.8f),
        preset("PLATINUM", "Platinum", "Luxury", 0xf5fbff, 0xa9c5e3, 104.0f, 34.0f, 48.0f, -49.0f, 38.0f, 45.0f, 16.0f, 0.0f, 0.09f, 1.1f, 0.85f, 0.65f),
        preset("BLACK_AND_GOLD", "Black and Gold", "Luxury", 0xffc978, 0xa9a0d6, 85.0f, 13.0f, 16.0f, -55.0f, 31.0f, 55.0f, 16.0f, -0.25f, 0.17f, 1.4f, 0.6f, 1.05f),
        preset("TEMPLE_AARTI", "Temple Aarti", "Devotional", 0xffb65b, 0xffdf9b, 87.0f, 30.0f, 31.0f, -31.0f, 30.0f, 49.0f, 14.0f, 0.0f, 0.19f, 1.05f, 1.1f, 0.85f),
        preset("DIVINE_SUNRISE", "Divine Sunrise", "Devotional", 0xffdb87, 0xe1c7ff, 104.0f, 37.0f, 41.0f, -30.0f, 45.0f, 50.0f, 26.0f, 0.1f, 0.17f, 0.85f, 1.4f, 0.75f),
        preset("LOTUS_SERENITY", "Lotus Serenity", "Devotional", 0xffbddc, 0xb0e6d3, 78.0f, 40.0f, 40.0f, -25.0f, 40.0f, 50.0f, 23.0f, 0.1f, 0.12f, 0.8f, 1.65f, 0.65f),
        preset("VRINDAVAN_DAWN", "Vrindavan Dawn", "Devotional", 0xffe4a2, 0x9ed4b3, 93.0f, 34.0f, 41.0f, -42.0f, 24.0f, 45.0f, 23.0f, 0.05f, 0.13f, 0.95f, 1.25f, 0.75f),
        preset("SACRED_BLUE", "Sacred Blue", "Devotional", 0x9fbeff, 0xffe2a0, 78.0f, 31.0f, 27.0f, -32.0f, 47.0f, 50.0f, 22.0f, -0.05f, 0.19f, 1.1f, 1.15f, 0.9f),
        preset("AURORA", "Aurora", "Fantasy", 0x8fffc8, 0xa686ff, 83.0f, 46.0f, 34.0f, -42.0f, 35.0f, 48.0f, 28.0f, 0.05f, 0.23f, 0.9f, 1.25f, 1.2f),
        preset("GALAXY", "Galaxy", "Fantasy", 0x9ea7ff, 0xf895ff, 66.0f, 35.0f, 20.0f, -58.0f, 35.0f, 55.0f, 17.0f, -0.15f, 0.26f, 1.2f, 0.85f, 1.25f),
        preset("ENCHANTED_FOREST", "Enchanted Forest", "Fantasy", 0xcaffaa, 0x6eafe6, 82.0f, 26.0f, 28.0f, -36.0f, 53.0f, 50.0f, 19.0f, -0.1f, 0.16f, 1.15f, 1.3f, 0.9f),
        preset("FAIRY_DUST", "Fairy Dust", "Fantasy", 0xffe1f5, 0x9feaff, 78.0f, 45.0f, 45.0f, -20.0f, 43.0f, 48.0f, 28.0f, 0.2f, 0.23f, 0.75f, 1.6f, 1.15f),
        preset("OCEAN_DREAM", "Ocean Dream", "Fantasy", 0x73e3ff, 0xb7e9ff, 80.0f, 43.0f, 33.0f, -41.0f, 49.0f, 50.0f, 25.0f, 0.0f, 0.21f, 0.95f, 1.15f, 1.0f),
        preset("VAPORWAVE", "Vaporwave", "Retro", 0xff9ac8, 0x8e9cff, 83.0f, 49.0f, 30.0f, -35.0f, 31.0f, 48.0f, 22.0f, 0.05f, 0.23f, 0.85f, 1.15f, 1.25f),
        preset("80S_SYNTHWAVE", "80s Synthwave", "Retro", 0xff9862, 0x8668ff, 91.0f, 43.0f, 23.0f, -47.0f, 24.0f, 53.0f, 22.0f, -0.05f, 0.26f, 1.05f, 0.8f, 1.4f),
        preset("VINTAGE_SEPIA", "Vintage Sepia", "Retro", 0xefd0a0, 0xd4c3ae, 78.0f, 24.0f, 31.0f, -38.0f, 36.0f, 45.0f, 20.0f, -0.1f, 0.04f, 1.0f, 1.25f, 0.5f),
        preset("RETRO_TECHNICOLOR", "Retro Technicolor", "Retro", 0xffd37a, 0x86d9e8, 100.0f, 40.0f, 37.0f, -38.0f, 29.0f, 55.0f, 21.0f, 0.05f, 0.14f, 1.0f, 0.95f, 1.0f),
        preset("ANALOG_COOL", "Analog Cool", "Retro", 0xb8cde0, 0xead5b7, 77.0f, 35.0f, 35.0f, -24.0f, 42.0f, 50.0f, 25.0f, -0.05f, 0.07f, 0.85f, 1.3f, 0.65f),
        preset("FIRE_AND_ICE", "Fire and Ice", "Elements", 0xff8651, 0x70cfff, 94.0f, 46.0f, 22.0f, -48.0f, 27.0f, 55.0f, 24.0f, -0.05f, 0.22f, 1.25f, 0.8f, 1.4f),
        preset("LAVA_CHAMBER", "Lava Chamber", "Elements", 0xff8f41, 0xffca8d, 76.0f, 19.0f, 16.0f, -25.0f, 10.0f, 55.0f, 18.0f, -0.2f, 0.27f, 1.35f, 0.55f, 1.5f),
        preset("ARCTIC_GLOW", "Arctic Glow", "Elements", 0xd7f6ff, 0x76b4ff, 105.0f, 38.0f, 49.0f, -30.0f, 42.0f, 50.0f, 24.0f, 0.15f, 0.18f, 0.85f, 1.4f, 0.9f),
        preset("TROPICAL_LAGOON", "Tropical Lagoon", "Elements", 0x83ffe1, 0xffe7a2, 96.0f, 42.0f, 40.0f, -39.0f, 30.0f, 48.0f, 19.0f, 0.1f, 0.15f, 0.9f, 1.25f, 0.9f),
        preset("STORM_SILVER", "Storm Silver", "Elements", 0xc0d4f5, 0x889caf, 73.0f, 18.0f, 26.0f, -60.0f, 47.0f, 52.0f, 13.0f, -0.15f, 0.09f, 1.3f, 0.5f, 0.8f),
        preset("CONCERT_STAGE", "Concert Stage", "Performance", 0xfff0d2, 0x8e8aff, 105.0f, 32.0f, 20.0f, -20.0f, 58.0f, 58.0f, 20.0f, -0.15f, 0.25f, 1.3f, 0.8f, 1.6f),
        preset("ARENA_BLUE", "Arena Blue", "Performance", 0x8ab5ff, 0xb4eaff, 98.0f, 37.0f, 25.0f, -45.0f, 40.0f, 52.0f, 26.0f, -0.05f, 0.22f, 1.15f, 0.9f, 1.5f),
        preset("FESTIVAL_RGB", "Festival RGB", "Performance", 0xff87c2, 0x86ffdb, 99.0f, 50.0f, 30.0f, -38.0f, 33.0f, 53.0f, 20.0f, 0.05f, 0.25f, 1.0f, 1.0f, 1.6f),
        preset("PIANO_LOUNGE", "Piano Lounge", "Performance", 0xffe0b4, 0xa7baff, 73.0f, 22.0f, 28.0f, -30.0f, 40.0f, 48.0f, 18.0f, -0.1f, 0.09f, 1.0f, 1.5f, 0.5f),
        preset("GRAND_FINALE", "Grand Finale", "Performance", 0xfff1b7, 0x77dfff, 118.0f, 54.0f, 41.0f, -30.0f, 42.0f, 55.0f, 28.0f, 0.1f, 0.28f, 1.15f, 1.1f, 1.8f)
    )
    private val byId=all.associateBy { it.id }
    fun find(id:String?):Preset?=byId[id]
    fun normalize(id:String?):String=if(byId.containsKey(id)) requireNotNull(id) else AUTO
}
