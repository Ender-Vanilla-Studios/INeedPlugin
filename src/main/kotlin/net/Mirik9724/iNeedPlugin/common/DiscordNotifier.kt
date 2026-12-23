package net.Mirik9724.iNeedPlugin.common

import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/** Отправка уведомлений. */
interface Notifier {
    /** Возвращает true, если уведомление доставлено. */
    fun send(title: String, message: String): Boolean
}

/**
 * Отправка в Discord через webhook. Только стандартная библиотека Java,
 * чтобы плагин не тянул за собой лишние зависимости.
 * URL вебхука никогда не пишется в лог.
 */
class DiscordNotifier(
    private val webhookUrl: String,
    private val timeoutSeconds: Int = 5,
    private val attempts: Int = 3,
    private val logger: PluginLogger
) : Notifier {

    /** Предупреждаем, если URL не похож на вебхук Discord. */
    fun warnIfUrlLooksWrong() {
        if (webhookUrl.isBlank()) {
            return
        }
        val local = webhookUrl.contains("127.0.0.1") || webhookUrl.contains("localhost")
        if (!local && !webhookUrl.contains("/api/webhooks/")) {
            logger.warn("INeedPlugin: webhook-url не похож на Discord (нет /api/webhooks/) - проверь config.yml")
        }
    }

    /** Тестовое сообщение: проверяем, что доставка вообще работает. */
    fun sendTestMessage() {
        send("INeedPlugin: тестовое уведомление", "Плагин загружен и видит Discord. Всё работает.")
    }

    override fun send(title: String, message: String): Boolean {
        if (webhookUrl.isBlank()) {
            logger.warn("Discord webhook не настроен, уведомление пропущено")
            return false
        }
        val payload = buildPayload(title, message)
        var lastError = "нет ответа"
        for (attempt in 1..attempts) {
            try {
                if (post(payload)) {
                    logger.info("Discord уведомление отправлено: " + title)
                    return true
                }
            } catch (e: Exception) {
                lastError = e.javaClass.simpleName + ": " + (e.message ?: "")
            }
            if (attempt < attempts) {
                try {
                    Thread.sleep(1000L)
                } catch (ignored: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }
        logger.warn("Не удалось отправить уведомление в Discord ($lastError)")
        return false
    }

    private fun post(payload: String): Boolean {
        val connection = URL(webhookUrl).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = timeoutSeconds * 1000
            connection.readTimeout = timeoutSeconds * 1000
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("User-Agent", "INeedPlugin")
            val bytes = payload.toByteArray(StandardCharsets.UTF_8)
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use { it.write(bytes) }
            val code = connection.responseCode
            if (code in 200..299) {
                return true
            }
            logger.warn("Discord webhook вернул код $code")
            return false
        } finally {
            connection.disconnect()
        }
    }

    private fun buildPayload(title: String, message: String): String {
        return DiscordPayload.build(title, message)
    }
}
