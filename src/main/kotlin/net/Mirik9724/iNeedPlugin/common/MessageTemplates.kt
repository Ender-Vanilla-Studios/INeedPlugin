package net.Mirik9724.iNeedPlugin.common

/**
 * Шаблоны текста уведомления. Переводятся в конфиге, поддерживаемые плейсхолдеры:
 * %platform%, %version%, %java%, %plugins%, %enabled%, %required%,
 * %problems%, %missing%, %disabled%, %action%, %time%
 */
object MessageTemplates {

    const val DEFAULT_TITLE = "INeedPlugin: требуемый плагин недоступен"

    val DEFAULT_BODY = """Платформа: %platform%
Версия: %version%
Java: %java%
Плагинов: %plugins% (включено %enabled%)
Обязательных: %required%
Проблемные плагины:
%problems%
%action%"""
}
