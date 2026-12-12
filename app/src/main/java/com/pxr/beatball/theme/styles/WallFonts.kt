package com.pxr.beatball.theme.styles

/** Android font family/style recipes; no external font licenses or downloads required. */
object WallFonts {
    data class Font(val name:String,val family:String,val style:Int)
    val all=listOf(
        Font("Classic Luxury","serif",0),Font("Roman Bold","serif",1),Font("Editorial Italic","serif",2),
        Font("Modern Clean","sans-serif",0),Font("Cinema Bold","sans-serif",1),Font("Modern Italic","sans-serif",2),
        Font("Thin Gallery","sans-serif-thin",0),Font("Thin Slanted","sans-serif-thin",2),Font("Thin Display","sans-serif-thin",1),
        Font("Light Studio","sans-serif-light",0),Font("Light Italic","sans-serif-light",2),Font("Light Bold","sans-serif-light",1),
        Font("Condensed Cinema","sans-serif-condensed",0),Font("Condensed Heavy","sans-serif-condensed",1),Font("Condensed Slant","sans-serif-condensed",2),
        Font("Black Display","sans-serif-black",0),Font("Black Slant","sans-serif-black",2),Font("Black Bold","sans-serif-black",1),
        Font("Tech Mono","monospace",0),Font("Tech Bold","monospace",1),Font("Tech Slant","monospace",2),
        Font("Script Signature","cursive",0),Font("Script Bold","cursive",1),Font("Script Italic","cursive",2),
        Font("Casual Street","casual",0),Font("Casual Heavy","casual",1),Font("Casual Slant","casual",2),
        Font("Medium Studio","sans-serif-medium",0),Font("Medium Slant","sans-serif-medium",2),Font("Medium Bold","sans-serif-medium",1)
    )
}
