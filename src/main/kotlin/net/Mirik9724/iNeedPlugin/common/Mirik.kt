package net.Mirik9724.iNeedPlugin.common

/**
 * MirikAPI (https://github.com/Mirik9724/MirikAPI) - обязательная зависимость плагина.
 * Конфиг читается через его кроссплатформенные yml-инструменты.
 */
object Mirik {

    /** Версия MirikAPI, если она доступна. */
    fun version(): String? = try {
        net.Mirik9724.api.BuildConstants.VERSION
    } catch (e: Throwable) {
        null
    }
}
