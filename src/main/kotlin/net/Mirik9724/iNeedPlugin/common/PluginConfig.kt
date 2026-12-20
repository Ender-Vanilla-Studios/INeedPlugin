package net.Mirik9724.iNeedPlugin.common

/**
 * Конфиг плагина. Секрет (URL вебхука) хранится здесь, но никогда не попадает
 * в лог и в сообщения об ошибках.
 */
data class PluginConfig(
    val requiredPlugins: List<String> = emptyList(),
    val checkIntervalSeconds: Int = 30,
    val mode: ReactionMode = ReactionMode.STRICT,
    val shutdownDelaySeconds: Int = 5,
    val webhookUrl: String = "",
    val titleTemplate: String = MessageTemplates.DEFAULT_TITLE,
    val bodyTemplate: String = MessageTemplates.DEFAULT_BODY
) {
    val webhookConfigured: Boolean get() = webhookUrl.isNotBlank()

    companion object {
        fun fromMap(raw: Map<String, Any?>): PluginConfig {
            val flat = flatten("", raw)
            val legacyShutdown = flat.bool("shutdown-on-missing", true)
            return PluginConfig(
                requiredPlugins = flat.list("required-plugins"),
                checkIntervalSeconds = flat.int("check-interval-seconds", 30),
                mode = ReactionMode.parse(flat.string("mode"), legacyShutdown),
                shutdownDelaySeconds = flat.int("shutdown-delay-seconds", 5),
                webhookUrl = flat.string("discord.webhook-url"),
                titleTemplate = flat.string("messages.title").ifBlank { MessageTemplates.DEFAULT_TITLE },
                bodyTemplate = flat.string("messages.body").ifBlank { MessageTemplates.DEFAULT_BODY }
            )
        }
    }
}

private fun flatten(prefix: String, raw: Map<*, *>): Map<String, Any?> {
    val out = HashMap<String, Any?>()
    raw.forEach { (key, value) ->
        val name = if (prefix.isEmpty()) key.toString() else "$prefix.$key"
        if (value is Map<*, *>) {
            out.putAll(flatten(name, value))
        } else {
            out[name] = value
        }
    }
    return out
}

private fun Map<String, Any?>.list(key: String): List<String> = when (val value = this[key]) {
    is Collection<*> -> value.mapNotNull { it?.toString()?.trim() }.filter { it.isNotEmpty() }
    is String -> if (value.isBlank()) emptyList() else value.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    else -> emptyList()
}

private fun Map<String, Any?>.bool(key: String, fallback: Boolean): Boolean = when (val value = this[key]) {
    is Boolean -> value
    is String -> value.trim().toBoolean()
    else -> fallback
}

private fun Map<String, Any?>.int(key: String, fallback: Int): Int = when (val value = this[key]) {
    is Number -> value.toInt()
    is String -> value.trim().toIntOrNull() ?: fallback
    else -> fallback
}

private fun Map<String, Any?>.string(key: String): String = this[key]?.toString()?.trim() ?: ""
