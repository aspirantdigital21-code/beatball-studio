package com.pxr.beatball.theme.styles

/** Immutable selection snapshot shared by preview, capture and export. */
data class PresetSelection(
    val padPresetId: String = PadCatalog.AUTO,
    val ballPresetId: String = BallCatalog.AUTO,
    val backgroundPresetId: String = BackgroundCatalog.AUTO
) {
    val pad get() = PadCatalog.find(padPresetId)
    val ball get() = BallCatalog.find(ballPresetId)
    val background get() = BackgroundCatalog.find(backgroundPresetId)
    fun normalized() = PresetSelection(PadCatalog.normalize(padPresetId),
        BallCatalog.normalize(ballPresetId), BackgroundCatalog.normalize(backgroundPresetId))
}
