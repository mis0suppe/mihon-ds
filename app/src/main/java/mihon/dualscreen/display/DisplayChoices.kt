package mihon.dualscreen.display

/** A display besides the main one, as Android names it. */
data class ConnectedDisplay(val id: Int, val name: String)

/** An entry in the list of displays that the user can choose from. */
sealed interface DisplayChoice {
    val id: Int

    data object Automatic : DisplayChoice {
        override val id = DualScreenOptions.AUTO_DISPLAY_ID
    }

    data class Connected(override val id: Int, val label: String) : DisplayChoice

    /** Chosen earlier. The choice is kept, another display takes over until this one is back. */
    data class Disconnected(override val id: Int) : DisplayChoice
}

object DisplayChoices {

    /** Empty when there is nothing to choose. */
    fun of(displays: List<ConnectedDisplay>, chosenId: Int): List<DisplayChoice> {
        val automatic = chosenId == DualScreenOptions.AUTO_DISPLAY_ID
        if (automatic && displays.size < 2) return emptyList()

        val connected = displays.map { display ->
            val unique = displays.count { it.name == display.name } == 1
            DisplayChoice.Connected(display.id, if (unique) display.name else "${display.name} (${display.id})")
        }
        val gone = !automatic && displays.none { it.id == chosenId }
        return buildList {
            add(DisplayChoice.Automatic)
            addAll(connected)
            if (gone) add(DisplayChoice.Disconnected(chosenId))
        }
    }
}
