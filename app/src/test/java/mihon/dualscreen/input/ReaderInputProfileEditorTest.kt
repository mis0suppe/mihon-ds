package mihon.dualscreen.input

import android.view.KeyEvent
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ReaderInputProfileEditorTest {

    @Test
    fun `replace global binding removes conflicting mapping and keeps only new mapping`() {
        val binding = InputBinding.key(KeyEvent.KEYCODE_BUTTON_R1)
        val updated = ReaderInputProfileEditor.replace(
            profile = ReaderInputProfile(
                customGlobal = listOf(
                    ReaderInputMapping(
                        id = "old",
                        binding = binding,
                        action = ReaderAction.NEXT,
                    ),
                ),
            ),
            layer = null,
            mapping = ReaderInputMapping(
                id = "new",
                binding = binding,
                action = ReaderAction.PREVIOUS,
            ),
        )

        updated.customGlobal shouldBe listOf(
            ReaderInputMapping(
                id = "new",
                binding = binding,
                action = ReaderAction.PREVIOUS,
            ),
        )
    }

    @Test
    fun `replace global binding preserves mapping with different trigger`() {
        val binding = InputBinding.key(KeyEvent.KEYCODE_BUTTON_R1)
        val holdMapping = ReaderInputMapping(
            id = "hold",
            binding = binding,
            trigger = ReaderInputTrigger.HOLD,
            action = ReaderAction.HOLD_SCROLL_DOWN,
        )
        val updated = ReaderInputProfileEditor.replace(
            profile = ReaderInputProfile(
                customGlobal = listOf(
                    ReaderInputMapping(
                        id = "press-old",
                        binding = binding,
                        trigger = ReaderInputTrigger.PRESS,
                        action = ReaderAction.NEXT,
                    ),
                    holdMapping,
                ),
            ),
            layer = null,
            mapping = ReaderInputMapping(
                id = "press-new",
                binding = binding,
                trigger = ReaderInputTrigger.PRESS,
                action = ReaderAction.PREVIOUS,
            ),
        )

        updated.customGlobal shouldBe listOf(
            holdMapping,
            ReaderInputMapping(
                id = "press-new",
                binding = binding,
                trigger = ReaderInputTrigger.PRESS,
                action = ReaderAction.PREVIOUS,
            ),
        )
    }

    @Test
    fun `replace override binding only replaces selected layer mapping`() {
        val binding = InputBinding.key(KeyEvent.KEYCODE_BUTTON_R1)
        val pagedMapping = ReaderInputMapping(
            id = "paged",
            binding = binding,
            action = ReaderAction.NEXT,
        )

        val updated = ReaderInputProfileEditor.replace(
            profile = ReaderInputProfile(
                customOverrides = listOf(
                    ReaderInputLayerMappings(
                        layer = ReaderInputLayer.WEBTOON,
                        mappings = listOf(
                            ReaderInputMapping(
                                id = "webtoon-old",
                                binding = binding,
                                action = ReaderAction.FAST_SCROLL_DOWN,
                            ),
                        ),
                    ),
                    ReaderInputLayerMappings(
                        layer = ReaderInputLayer.PAGED,
                        mappings = listOf(pagedMapping),
                    ),
                ),
            ),
            layer = ReaderInputLayer.WEBTOON,
            mapping = ReaderInputMapping(
                id = "webtoon-new",
                binding = binding,
                action = ReaderAction.FAST_SCROLL_UP,
            ),
        )

        updated.customOverrides shouldBe listOf(
            ReaderInputLayerMappings(
                layer = ReaderInputLayer.WEBTOON,
                mappings = listOf(
                    ReaderInputMapping(
                        id = "webtoon-new",
                        binding = binding,
                        action = ReaderAction.FAST_SCROLL_UP,
                    ),
                ),
            ),
            ReaderInputLayerMappings(
                layer = ReaderInputLayer.PAGED,
                mappings = listOf(pagedMapping),
            ),
        )
    }

    @Test
    fun `replace captured mapping disables conflicting default binding`() {
        val binding = InputBinding.key(KeyEvent.KEYCODE_BUTTON_R2)

        val updated = ReaderInputProfileEditor.replaceCaptured(
            profile = ReaderInputProfile(),
            defaultOptions = ReaderInputDefaultOptions(
                volumeKeysEnabled = false,
                volumeKeysInverted = false,
            ),
            layer = null,
            mapping = ReaderInputMapping(
                id = "custom_global_toggle_menu_key_105",
                binding = binding,
                action = ReaderAction.TOGGLE_MENU,
            ),
        )

        updated.disabledDefaultIds shouldBe setOf("default_key_r2_next_panel")
        updated.customGlobal shouldBe listOf(
            ReaderInputMapping(
                id = "custom_global_toggle_menu_key_105",
                binding = binding,
                action = ReaderAction.TOGGLE_MENU,
            ),
        )
    }

    @Test
    fun `replace captured mapping keeps default enabled when replacing visible custom mapping`() {
        val binding = InputBinding.key(KeyEvent.KEYCODE_BUTTON_R2)
        val updated = ReaderInputProfileEditor.replaceCaptured(
            profile = ReaderInputProfile(
                customGlobal = listOf(
                    ReaderInputMapping(
                        id = "old-custom",
                        binding = binding,
                        action = ReaderAction.TOGGLE_MENU,
                    ),
                ),
            ),
            defaultOptions = ReaderInputDefaultOptions(
                volumeKeysEnabled = false,
                volumeKeysInverted = false,
            ),
            layer = null,
            mapping = ReaderInputMapping(
                id = "new-custom",
                binding = binding,
                action = ReaderAction.PREVIOUS,
            ),
        )

        updated.disabledDefaultIds shouldBe emptySet()
        updated.customGlobal shouldBe listOf(
            ReaderInputMapping(
                id = "new-custom",
                binding = binding,
                action = ReaderAction.PREVIOUS,
            ),
        )
    }

    @Test
    fun `replace captured mapping is a no op when binding already matches visible custom action`() {
        val binding = InputBinding.key(KeyEvent.KEYCODE_BUTTON_R2)
        val profile = ReaderInputProfile(
            customGlobal = listOf(
                ReaderInputMapping(
                    id = "custom",
                    binding = binding,
                    action = ReaderAction.TOGGLE_MENU,
                ),
            ),
        )

        val updated = ReaderInputProfileEditor.replaceCaptured(
            profile = profile,
            defaultOptions = ReaderInputDefaultOptions(
                volumeKeysEnabled = false,
                volumeKeysInverted = false,
            ),
            layer = null,
            mapping = ReaderInputMapping(
                id = "new-custom",
                binding = binding,
                action = ReaderAction.TOGGLE_MENU,
            ),
        )

        updated shouldBe profile
    }

    @Test
    fun `replace captured mapping is a no op when binding already matches default action`() {
        val updated = ReaderInputProfileEditor.replaceCaptured(
            profile = ReaderInputProfile(),
            defaultOptions = ReaderInputDefaultOptions(
                volumeKeysEnabled = false,
                volumeKeysInverted = false,
            ),
            layer = null,
            mapping = ReaderInputMapping(
                id = "custom_global_next_panel_key_105",
                binding = InputBinding.key(KeyEvent.KEYCODE_BUTTON_R2),
                action = ReaderAction.NEXT_PANEL,
            ),
        )

        updated shouldBe ReaderInputProfile()
    }

    @Test
    fun `delete custom mapping removes only matching id`() {
        val kept = ReaderInputMapping(
            id = "keep",
            binding = InputBinding.key(KeyEvent.KEYCODE_BUTTON_L1),
            action = ReaderAction.PREVIOUS,
        )
        val removed = ReaderInputMapping(
            id = "remove",
            binding = InputBinding.key(KeyEvent.KEYCODE_BUTTON_R1),
            action = ReaderAction.NEXT,
        )

        val updated = ReaderInputProfileEditor.delete(
            profile = ReaderInputProfile(customGlobal = listOf(kept, removed)),
            layer = null,
            mappingId = "remove",
        )

        updated.customGlobal shouldBe listOf(kept)
    }

    @Test
    fun `delete layer mapping removes only matching override mapping`() {
        val kept = ReaderInputMapping(
            id = "keep",
            binding = InputBinding.key(KeyEvent.KEYCODE_BUTTON_L1),
            action = ReaderAction.FAST_SCROLL_UP,
        )
        val removed = ReaderInputMapping(
            id = "remove",
            binding = InputBinding.key(KeyEvent.KEYCODE_BUTTON_R1),
            action = ReaderAction.FAST_SCROLL_DOWN,
        )
        val otherLayer = ReaderInputLayerMappings(
            layer = ReaderInputLayer.PAGED,
            mappings = listOf(
                ReaderInputMapping(
                    id = "paged",
                    binding = InputBinding.key(KeyEvent.KEYCODE_DPAD_RIGHT),
                    action = ReaderAction.NEXT,
                ),
            ),
        )

        val updated = ReaderInputProfileEditor.delete(
            profile = ReaderInputProfile(
                customOverrides = listOf(
                    ReaderInputLayerMappings(
                        layer = ReaderInputLayer.WEBTOON,
                        mappings = listOf(kept, removed),
                    ),
                    otherLayer,
                ),
            ),
            layer = ReaderInputLayer.WEBTOON,
            mappingId = "remove",
        )

        updated.customOverrides shouldBe listOf(
            ReaderInputLayerMappings(
                layer = ReaderInputLayer.WEBTOON,
                mappings = listOf(kept),
            ),
            otherLayer,
        )
    }
}
