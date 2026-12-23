package net.Mirik9724.iNeedPlugin.common

/**
 * Минимальный JSON-писатель: в плагине нет и не будет внешних JSON-библиотек.
 * Gson убран - на Bukkit его нет в classpath, а в jar мы его не кладём.
 */
object Json {

    /** Экранирует строку по правилам JSON (кавычки, слэши, переводы строк). */
    fun escape(text: String): String {
        val out = StringBuilder(text.length + 16)
        for (ch in text) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                else -> if (ch < ' ') {
                    out.append("\\u")
                    out.append(String.format("%04x", ch.code))
                } else {
                    out.append(ch)
                }
            }
        }
        return out.toString()
    }

    /** Значение-строка в кавычках - готовый кусок JSON. */
    fun string(text: String): String = "\"" + escape(text) + "\""
}
