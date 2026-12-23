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
    val checkedAtMillis: Long,
    /** Обязательные плагины, включённые в момент снимка (в нижнем регистре). */
    val requiredEnabled: Set<String> = emptySet()
) {
    val healthy: Boolean get() = missingRequired.isEmpty() && disabledRequired.isEmpty()

    /**
     * Проблемные плагины:
     *  - обязательный плагин вообще не установлен;
     *  - обязательный плагин был включён при старте, но сейчас выключен (упал или выключен).
     * Плагины, выключенные с самого старта, проблемой не считаются - это решение админа.
     */
    fun problems(baseline: TrackerSnapshot?): List<String> {
        val enabledAtStart = baseline?.requiredEnabled ?: emptySet()
        val crashed = disabledRequired.filter { it.lowercase() in enabledAtStart }
        return missingRequired.map { "$it (не установлен)" } +
            crashed.map { "$it (упал или был выключен)" }
    }

    /** Обязательные плагины, выключенные с самого старта - их пропускаем. */
    fun skipped(baseline: TrackerSnapshot?): List<String> {
        val enabledAtStart = baseline?.requiredEnabled ?: emptySet()
        return disabledRequired.filter { it.lowercase() !in enabledAtStart }
            .map { "$it (выключен с самого старта)" }
    }
}

/** Собирает снимок по списку установленных плагинов и списку обязательных. */
class PluginTracker(private val requiredPlugins: List<String>) {

    fun snapshot(plugins: List<PluginRecord>, nowMillis: Long): TrackerSnapshot {
        val installed = plugins.associateBy { it.name.lowercase() }
        val missing = ArrayList<String>()
        val disabled = ArrayList<String>()
        val enabledRequired = HashSet<String>()
        requiredPlugins.forEach { required ->
            val found = installed[required.lowercase()]
            if (found == null) {
                missing.add(required)
            } else if (!found.enabled) {
                disabled.add(required)
            } else {
                enabledRequired.add(required.lowercase())
            }
        }
        return TrackerSnapshot(
            totalPlugins = plugins.size,
            enabledPlugins = plugins.count { it.enabled },
            requiredTotal = requiredPlugins.size,
            missingRequired = missing,
            disabledRequired = disabled,
            checkedAtMillis = nowMillis,
            requiredEnabled = enabledRequired
        )
    }
}
