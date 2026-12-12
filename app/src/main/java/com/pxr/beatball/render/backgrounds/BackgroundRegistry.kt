package com.pxr.beatball.render.backgrounds

import com.pxr.beatball.theme.*

object BackgroundRegistry {
    fun create(id: BackgroundId, theme: Theme): Background = when (id) {
        BackgroundId.TILES -> TilesBackground(theme)
        BackgroundId.MARBLE -> MarbleBackground(theme)
        BackgroundId.NEON_GRID -> NeonGridBackground(theme)
        BackgroundId.STARFIELD -> StarfieldBackground(theme)
        BackgroundId.SOFT_WAVES -> SoftWavesBackground(theme)
        BackgroundId.RANGOLI -> RangoliDotsBackground(theme)
        BackgroundId.BUBBLES -> BubbleFieldBackground(theme)
        BackgroundId.STUDIO_WALL -> StudioWallBackground(theme)
        BackgroundId.PURPLE_TILES -> PurpleTilesBackground(theme)
        BackgroundId.SPEAKER_WALL -> SpeakerWallBackground(theme)
        BackgroundId.CONCRETE_GRID -> ConcreteGridBackground(theme)
        BackgroundId.TOY_WALL -> ToyShelfBackground(theme)
        BackgroundId.WOOD_SLATS -> PatternWallBackground(BackgroundId.WOOD_SLATS,theme)
        BackgroundId.HEX_HONEYCOMB -> PatternWallBackground(BackgroundId.HEX_HONEYCOMB,theme)
        BackgroundId.TERRAZZO -> PatternWallBackground(BackgroundId.TERRAZZO,theme)
        BackgroundId.CYBER_CHEVRON -> PatternWallBackground(BackgroundId.CYBER_CHEVRON,theme)
    }
}
