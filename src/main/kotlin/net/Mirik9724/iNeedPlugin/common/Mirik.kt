package net.Mirik9724.iNeedPlugin.common

import net.Mirik9724.api.logInit
import org.slf4j.Logger

/**
 * Необязательная интеграция с MirikAPI (https://github.com/Mirik9724/MirikAPI).
 * Если MirikAPI на сервере нет - плагин работает как раньше, просто без его логгера.
 */
object Mirik {

    /** Логгер MirikAPI, если он доступен, иначе запасной. */
    fun logger(name: String, fallback: Logger): Logger = try {
        logInit(name)
    } catch (e: Throwable) {
        fallback
    }

    /** Версия MirikAPI, если он доступен. */
    fun version(): String? = try {
        net.Mirik9724.api.BuildConstants.VERSION
    } catch (e: Throwable) {
        null
    }
}
