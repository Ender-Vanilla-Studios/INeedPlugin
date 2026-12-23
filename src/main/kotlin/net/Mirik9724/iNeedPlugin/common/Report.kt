package net.Mirik9724.iNeedPlugin.common

/**
 * Текст уведомления для админа: понятно, что случилось, но без секретов
 * (URL вебхука, IP, имена игроков и любые доступы туда не попадают).
 */
object Report {

    fun render(
        template: String,
        mode: ReactionMode,
        platform: String,
        serverVersion: String,
        javaVersion: String,
        snapshot: TrackerSnapshot,
        baseline: TrackerSnapshot? = null
    ): String {
        val problems = snapshot.problems(baseline)
        val values = mapOf(
            "%platform%" to platform,
            "%version%" to serverVersion,
            "%java%" to javaVersion,
            "%plugins%" to snapshot.totalPlugins.toString(),
            "%enabled%" to snapshot.enabledPlugins.toString(),
            "%required%" to snapshot.requiredTotal.toString(),
            "%problems%" to if (problems.isEmpty()) "- неизвестно" else problems.joinToString("\n") { "- " + it },
            "%missing%" to if (snapshot.missingRequired.isEmpty()) "нет" else snapshot.missingRequired.joinToString(", "),
            "%disabled%" to if (snapshot.disabledRequired.isEmpty()) "нет" else snapshot.disabledRequired.joinToString(", "),
            "%action%" to if (mode == ReactionMode.STRICT) {
                "Сервер будет остановлен."
            } else {
                "Сервер продолжает работу (мягкий режим)."
            },
            "%time%" to java.time.Instant.now().toString()
        )
        var out = template
        values.forEach { (key, value) -> out = out.replace(key, value) }
        return out
    }
}
