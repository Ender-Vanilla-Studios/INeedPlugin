package net.Mirik9724.iNeedPlugin.common

/**
 * Текст уведомления для админа: понятно, что случилось, но без секретов
 * (URL вебхука, IP, имена игроков и любые доступы туда не попадают).
 */
object Report {

    fun failureMessage(
        platform: String,
        serverVersion: String,
        javaVersion: String,
        snapshot: TrackerSnapshot
    ): String {
        val lines = ArrayList<String>()
        lines.add("Платформа: " + platform)
        lines.add("Версия: " + serverVersion)
        lines.add("Java: " + javaVersion)
        lines.add("Плагинов: " + snapshot.totalPlugins + " (включено " + snapshot.enabledPlugins + ")")
        lines.add("Обязательных: " + snapshot.requiredTotal)
        lines.add("Проблемные плагины:")
        val problems = snapshot.problems()
        if (problems.isEmpty()) {
            lines.add("- неизвестно")
        } else {
            problems.forEach { lines.add("- " + it) }
        }
        lines.add("Сервер останавливается, чтобы не остаться без защиты.")
        return lines.joinToString("\n")
    }
}
