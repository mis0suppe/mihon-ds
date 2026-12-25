package mihon.dualscreen.display

/** Which display is the upper one. Asked once, because Android does not tell where a panel is built in. */
object UpperDisplayQuestion {

    /** Only while one display is above the other, so not while the device is held like a book. */
    fun isOpen(state: SecondaryDisplayState, setting: ArrangementSetting, side: AutoSide): Boolean =
        state is SecondaryDisplayState.Active &&
            (state.arrangement == DisplayArrangement.BELOW || state.arrangement == DisplayArrangement.ABOVE) &&
            setting == ArrangementSetting.AUTO &&
            side == AutoSide.NOT_ASKED

    /** @param assumed Where Auto sees the second display while nobody has answered. */
    fun answer(assumed: DisplayArrangement, mainIsUpper: Boolean): AutoSide {
        val actual = if (mainIsUpper) DisplayArrangement.BELOW else DisplayArrangement.ABOVE
        return if (assumed == actual) AutoSide.AS_ASSUMED else AutoSide.OPPOSITE
    }
}
