package mihon.dualscreen.input

/** Scales scrolling that comes from the second display's touchpad. */
object ReaderExternalScrollSensitivity {

    fun scaleDistance(distance: Float, sensitivityPercent: Int): Float {
        val clampedSensitivity = sensitivityPercent.coerceIn(
            ReaderInputPreferences.SECONDARY_DISPLAY_SCROLL_SENSITIVITY_MIN,
            ReaderInputPreferences.SECONDARY_DISPLAY_SCROLL_SENSITIVITY_MAX,
        )
        return distance * (clampedSensitivity / 100f)
    }
}
