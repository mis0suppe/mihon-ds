package mihon.dualscreen.input

/** Pure edits of a [ReaderInputProfile], used by the settings. */
object ReaderInputProfileEditor {

    fun replace(
        profile: ReaderInputProfile,
        layer: ReaderInputLayer?,
        mapping: ReaderInputMapping,
    ): ReaderInputProfile {
        if (layer == null) {
            return profile.copy(
                customGlobal = profile.customGlobal
                    .filterNot {
                        ReaderInputProfileResolver.bindingsMatch(it.binding, mapping.binding) &&
                            it.trigger == mapping.trigger
                    } + mapping,
            )
        }

        val existing = profile.customOverrides.firstOrNull { it.layer == layer }
        val updatedLayer = if (existing == null) {
            ReaderInputLayerMappings(
                layer = layer,
                mappings = listOf(mapping),
            )
        } else {
            existing.copy(
                mappings = existing.mappings
                    .filterNot {
                        ReaderInputProfileResolver.bindingsMatch(it.binding, mapping.binding) &&
                            it.trigger == mapping.trigger
                    } + mapping,
            )
        }

        val updatedOverrides = if (existing == null) {
            profile.customOverrides + updatedLayer
        } else {
            profile.customOverrides.map {
                if (it.layer == layer) {
                    updatedLayer
                } else {
                    it
                }
            }
        }

        return profile.copy(customOverrides = updatedOverrides)
    }

    fun replaceCaptured(
        profile: ReaderInputProfile,
        defaultOptions: ReaderInputDefaultOptions,
        layer: ReaderInputLayer?,
        mapping: ReaderInputMapping,
    ): ReaderInputProfile {
        val sameLayerMappings = when (layer) {
            null -> ReaderInputProfileResolver.effectiveGlobalMappings(profile, defaultOptions)
            else -> ReaderInputProfileResolver.effectiveMappingsForLayer(profile, defaultOptions, layer)
        }
        val effectiveMapping = sameLayerMappings.lastOrNull {
            ReaderInputProfileResolver.bindingsMatch(it.binding, mapping.binding) &&
                it.trigger == mapping.trigger
        }
        if (effectiveMapping?.action == mapping.action && effectiveMapping.trigger == mapping.trigger) {
            return profile
        }
        val profileWithoutDefaultConflict = if (effectiveMapping?.id?.startsWith("default_") == true) {
            profile.copy(disabledDefaultIds = profile.disabledDefaultIds + effectiveMapping.id)
        } else {
            profile
        }

        return replace(
            profile = profileWithoutDefaultConflict,
            layer = layer,
            mapping = mapping,
        )
    }

    fun delete(
        profile: ReaderInputProfile,
        layer: ReaderInputLayer?,
        mappingId: String,
    ): ReaderInputProfile {
        if (layer == null) {
            return profile.copy(
                customGlobal = profile.customGlobal.filterNot { it.id == mappingId },
            )
        }

        return profile.copy(
            customOverrides = profile.customOverrides.map {
                if (it.layer == layer) {
                    it.copy(mappings = it.mappings.filterNot { mapping -> mapping.id == mappingId })
                } else {
                    it
                }
            },
        )
    }

    fun customMappingId(captured: CapturedReaderInput): String {
        val layer = captured.layer?.name?.lowercase() ?: "global"
        return buildString {
            append("custom_")
            append(layer)
            append('_')
            append(captured.action.name.lowercase())
            append('_')
            append(captured.trigger.name.lowercase())
            append('_')
            append(captured.binding.type.name.lowercase())
            append('_')
            append(captured.binding.keyCode)
            append('_')
            append(captured.binding.metaState)
            append('_')
            append(captured.binding.axis)
            append('_')
            append(captured.binding.direction.name.lowercase())
            append('_')
            append(captured.binding.threshold.toBits())
        }
    }
}
