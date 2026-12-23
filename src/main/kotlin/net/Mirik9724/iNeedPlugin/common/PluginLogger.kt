package net.Mirik9724.iNeedPlugin.common

import java.util.logging.Level

/**
 * Минимальный логгер плагина.
 * Нужен, чтобы Bukkit-часть не тянула slf4j (на старых серверах его нет),
 * а Velocity-часть - slf4j, который прокси всегда предоставляет.
 */
interface PluginLogger {
    fun info(message: String)
    fun warn(message: String)
    fun error(message: String)
}

/**
 * Обёртка над java.util.logging - доступна на любом Bukkit/Spigot/Paper.
 */
class JulLogger(private val logger: java.util.logging.Logger) : PluginLogger {
    override fun info(message: String) {
        logger.info(message)
    }

    override fun warn(message: String) {
        logger.warning(message)
    }

    override fun error(message: String) {
        logger.log(Level.SEVERE, message)
    }
}
