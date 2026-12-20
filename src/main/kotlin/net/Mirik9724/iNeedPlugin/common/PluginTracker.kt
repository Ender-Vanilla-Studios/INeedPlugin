package net.Mirik9724.iNeedPlugin.common

/** Описание одного установленного плагина. */
data class PluginRecord(
    val name: String,
    val version: String,
    val enabled: Boolean
)

/**
 * Снимок состояния плагинов. Используется только внутри плагина:
 * наружу (в Discord) уходит понятный админу текст без секретов.
 */
data class TrackerSnapshot(
    val totalPlugins: Int,
    val enabledPlugins: Int,
    val requiredTotal: Int,
    val missingRequired: List<String>,
    val disabledRequired: List<String>,
    val checkedAtMillis: Long
) {
    val healthy: Boolean get() = missingRequired.isEmpty() && disabledRequired.isEmpty()

    /** Список проблемных плагинов с причиной. */
    fun problems(): List<String> =
        missingRequired.map { "$it (не установлен)" } + disabledRequired.map { "$it (выключен)" }
}

/** Собирает снимок по списку установленных плагинов и списку обязательных. */
class PluginTracker(private val requiredPlugins: List<String>) {

    fun snapshot(plugins: List<PluginRecord>, nowMillis: Long): TrackerSnapshot {
        val installed = plugins.associateBy { it.name.lowercase() }
        val missing = ArrayList<String>()
        val disabled = ArrayList<String>()
        requiredPlugins.forEach { required ->
            val found = installed[required.lowercase()]
            if (found == null) {
                missing.add(required)
            } else if (!found.enabled) {
                disabled.add(required)
            }
        }
        return TrackerSnapshot(
            totalPlugins = plugins.size,
            enabledPlugins = plugins.count { it.enabled },
            requiredTotal = requiredPlugins.size,
            missingRequired = missing,
            disabledRequired = disabled,
            checkedAtMillis = nowMillis
        )
    }
}
