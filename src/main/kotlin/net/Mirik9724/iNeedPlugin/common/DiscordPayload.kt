package net.Mirik9724.iNeedPlugin.common

/**
 * Тело запроса для Discord webhook. Собирается вручную, без внешних библиотек:
 * структура embed фиксированная, а лишняя зависимость в jar нам не нужна.
 */
object DiscordPayload {

    /** JSON для отправки в вебхук: embed с заголовком и текстом. */
    fun build(title: String, message: String): String {
        val embed = "{" +
            "\"title\":" + Json.string(title) + "," +
            "\"description\":" + Json.string(message.take(3500)) + "," +
            "\"color\":16750848," +
            "\"footer\":{\"text\":\"INeedPlugin\"}" +
            "}"
        return "{\"embeds\":[" + embed + "]}"
    }
}
