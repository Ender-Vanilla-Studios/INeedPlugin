package net.Mirik9724.iNeedPlugin.velocity

import net.Mirik9724.iNeedPlugin.common.PluginLogger
import org.slf4j.Logger

/**
 * Обёртка над slf4j - прокси Velocity всегда предоставляет slf4j-api.
 */
class Slf4jLogger(private val logger: Logger) : PluginLogger {
    override fun info(message: String) {
        logger.info(message)
    }

    override fun warn(message: String) {
        logger.warn(message)
    }

    override fun error(message: String) {
        logger.error(message)
    }
}
