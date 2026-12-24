package mihon.dualscreen.guided

/** Where something is on the map, in pixels of the view. */
internal data class MapBox(val left: Float, val top: Float, val width: Float, val height: Float)

/** Where the panels are on the map. */
internal object PanelMapRules {

    /** The page is as large as the view allows and in the middle of it. Null while either has no size. */
    fun place(panel: PanelBox, pageWidth: Int, pageHeight: Int, viewWidth: Int, viewHeight: Int): MapBox? {
        if (minOf(pageWidth, pageHeight, viewWidth, viewHeight) <= 0) return null
        val scale = minOf(viewWidth / pageWidth.toFloat(), viewHeight / pageHeight.toFloat())
        return MapBox(
            left = (viewWidth - pageWidth * scale) / 2 + panel.left * scale,
            top = (viewHeight - pageHeight * scale) / 2 + panel.top * scale,
            width = panel.width * scale,
            height = panel.height * scale,
        )
    }

    /** The panels from the lowest to the topmost layer. A small one inside a large one has to get the tap. */
    fun layers(panels: List<PanelBox>): List<Int> = panels.indices.sortedByDescending { panels[it].area }
}
