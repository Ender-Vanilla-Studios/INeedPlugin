package net.Mirik9724.iNeedPlugin.common

/**
 * Режим реакции на пропавший обязательный плагин.
 * SOFT - только уведомление в Discord, сервер продолжает работать.
 * STRICT - уведомление в Discord и остановка сервера.
 */
enum class ReactionMode {

    SOFT,
    STRICT;

    companion object {
        /**
         * Разбирает значение из конфига.
         * Если ключа mode нет, используется старый ключ shutdown-on-missing.
         */
        fun parse(value: String?, legacyShutdown: Boolean): ReactionMode {
            return when (value?.trim()?.lowercase()) {
                "soft", "мягкий" -> SOFT
                "strict", "жёсткий", "жесткий" -> STRICT
                else -> if (legacyShutdown) STRICT else SOFT
            }
        }
    }
}
