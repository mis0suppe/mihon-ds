package mihon.dualscreen.input

import android.view.KeyEvent

data class ReaderInputDefaultOptions(
    val volumeKeysEnabled: Boolean,
    val volumeKeysInverted: Boolean,
)

object ReaderInputDefaults {

    fun global(options: ReaderInputDefaultOptions): List<ReaderInputMapping> {
        return buildList {
            add(default("default_key_dpad_right_next", KeyEvent.KEYCODE_DPAD_RIGHT, ReaderAction.NEXT))
            add(default("default_key_dpad_down_next", KeyEvent.KEYCODE_DPAD_DOWN, ReaderAction.NEXT))
            add(default("default_key_page_down_next", KeyEvent.KEYCODE_PAGE_DOWN, ReaderAction.NEXT))
            add(default("default_key_dpad_left_previous", KeyEvent.KEYCODE_DPAD_LEFT, ReaderAction.PREVIOUS))
            add(default("default_key_dpad_up_previous", KeyEvent.KEYCODE_DPAD_UP, ReaderAction.PREVIOUS))
            add(default("default_key_page_up_previous", KeyEvent.KEYCODE_PAGE_UP, ReaderAction.PREVIOUS))
            add(default("default_key_menu_toggle", KeyEvent.KEYCODE_MENU, ReaderAction.TOGGLE_MENU))
            add(default("default_key_n_next_chapter", KeyEvent.KEYCODE_N, ReaderAction.NEXT_CHAPTER))
            add(default("default_key_p_previous_chapter", KeyEvent.KEYCODE_P, ReaderAction.PREVIOUS_CHAPTER))
            add(default("default_key_r1_next", KeyEvent.KEYCODE_BUTTON_R1, ReaderAction.NEXT))
            add(default("default_key_l1_previous", KeyEvent.KEYCODE_BUTTON_L1, ReaderAction.PREVIOUS))
            add(default("default_key_r2_next_panel", KeyEvent.KEYCODE_BUTTON_R2, ReaderAction.NEXT_PANEL))
            add(default("default_key_l2_previous_panel", KeyEvent.KEYCODE_BUTTON_L2, ReaderAction.PREVIOUS_PANEL))

            if (options.volumeKeysEnabled) {
                val downAction = if (options.volumeKeysInverted) ReaderAction.PREVIOUS else ReaderAction.NEXT
                val upAction = if (options.volumeKeysInverted) ReaderAction.NEXT else ReaderAction.PREVIOUS
                add(default("default_key_volume_down", KeyEvent.KEYCODE_VOLUME_DOWN, downAction))
                add(default("default_key_volume_up", KeyEvent.KEYCODE_VOLUME_UP, upAction))
            }
        }
    }

    fun overrides(options: ReaderInputDefaultOptions): List<ReaderInputLayerMappings> {
        return listOf(
            ReaderInputLayerMappings(
                layer = ReaderInputLayer.PAGED,
                mappings = readingOrderMappings(
                    options = options,
                    layerId = "paged",
                    unitId = "page",
                    next = ReaderAction.NEXT_PAGE,
                    previous = ReaderAction.PREVIOUS_PAGE,
                ),
            ),
            ReaderInputLayerMappings(
                layer = ReaderInputLayer.WEBTOON,
                mappings = listOf(
                    default(
                        "default_webtoon_key_r2_scroll_down",
                        KeyEvent.KEYCODE_BUTTON_R2,
                        ReaderAction.SCROLL_DOWN,
                    ),
                    default(
                        "default_webtoon_key_r2_hold_scroll_down",
                        KeyEvent.KEYCODE_BUTTON_R2,
                        ReaderAction.HOLD_SCROLL_DOWN,
                        trigger = ReaderInputTrigger.HOLD,
                    ),
                    default(
                        "default_webtoon_key_l2_scroll_up",
                        KeyEvent.KEYCODE_BUTTON_L2,
                        ReaderAction.SCROLL_UP,
                    ),
                    default(
                        "default_webtoon_key_l2_hold_scroll_up",
                        KeyEvent.KEYCODE_BUTTON_L2,
                        ReaderAction.HOLD_SCROLL_UP,
                        trigger = ReaderInputTrigger.HOLD,
                    ),
                ),
            ),
            ReaderInputLayerMappings(
                layer = ReaderInputLayer.GUIDED_READING,
                mappings = readingOrderMappings(
                    options = options,
                    layerId = "guided",
                    unitId = "panel",
                    next = ReaderAction.NEXT_PANEL,
                    previous = ReaderAction.PREVIOUS_PANEL,
                ),
            ),
        )
    }

    /**
     * Keys without a left or right meaning follow the reading order, so they also move forward in right-to-left manga.
     * The ids are stored in user profiles and must not change.
     */
    private fun readingOrderMappings(
        options: ReaderInputDefaultOptions,
        layerId: String,
        unitId: String,
        next: ReaderAction,
        previous: ReaderAction,
    ): List<ReaderInputMapping> {
        return buildList {
            add(default("default_${layerId}_key_dpad_down_next_$unitId", KeyEvent.KEYCODE_DPAD_DOWN, next))
            add(default("default_${layerId}_key_page_down_next_$unitId", KeyEvent.KEYCODE_PAGE_DOWN, next))
            add(default("default_${layerId}_key_r1_next_$unitId", KeyEvent.KEYCODE_BUTTON_R1, next))
            add(default("default_${layerId}_key_dpad_up_previous_$unitId", KeyEvent.KEYCODE_DPAD_UP, previous))
            add(default("default_${layerId}_key_page_up_previous_$unitId", KeyEvent.KEYCODE_PAGE_UP, previous))
            add(default("default_${layerId}_key_l1_previous_$unitId", KeyEvent.KEYCODE_BUTTON_L1, previous))

            if (options.volumeKeysEnabled) {
                val downAction = if (options.volumeKeysInverted) previous else next
                val upAction = if (options.volumeKeysInverted) next else previous
                add(default("default_${layerId}_key_volume_down", KeyEvent.KEYCODE_VOLUME_DOWN, downAction))
                add(default("default_${layerId}_key_volume_up", KeyEvent.KEYCODE_VOLUME_UP, upAction))
            }
        }
    }

    private fun default(
        id: String,
        keyCode: Int,
        action: ReaderAction,
        metaState: Int = 0,
        trigger: ReaderInputTrigger = ReaderInputTrigger.PRESS,
    ): ReaderInputMapping {
        return ReaderInputMapping(
            id = id,
            binding = InputBinding.key(keyCode, metaState),
            trigger = trigger,
            action = action,
        )
    }
}
