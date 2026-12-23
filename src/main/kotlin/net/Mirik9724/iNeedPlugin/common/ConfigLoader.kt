package net.Mirik9724.iNeedPlugin.common

import net.Mirik9724.api.copyFileFromJar
import net.Mirik9724.api.loadYmlFile
import net.Mirik9724.api.tryCreatePath
import java.io.File

/**
 * Единая логика конфига для Bukkit и Velocity.
 *
 * Основной файл - config.yml. Работа с yml идёт через MirikAPI
 * (https://github.com/Mirik9724/MirikAPI): он читает yml одинаково на любой платформе
 * и отдаёт уже плоскую карту с ключами через точку.
 *
 * Старый config.json на Velocity тоже читается, чтобы ничего не сломать у готовых конфигов.
 * JSON - валидный YAML, поэтому отдельный json-парсер плагину не нужен.
 */
object ConfigLoader {

    const val CONFIG_NAME = "config.yml"

    fun load(dataFolder: File, legacyJson: File? = null): PluginConfig {
        val file = File(dataFolder, CONFIG_NAME)
        prepare(dataFolder, file)

        val values = LinkedHashMap<String, Any?>()
        legacyJson?.takeIf { it.exists() }?.let { values.putAll(readJson(it)) }
        // Yml главнее, но пустые значения из него не затирают старые настройки.
        readYml(file).forEach { (key, value) ->
            val text = value?.toString()?.trim() ?: ""
            if (text.isNotEmpty()) {
                values[key] = value
            }
        }
        return PluginConfig.fromMap(values)
    }

    /** Папка и файл конфига: сперва через MirikAPI, иначе сами. */
    private fun prepare(dataFolder: File, file: File) {
        if (!file.exists()) {
            tryCreatePath(dataFolder)
            copyFileFromJar(CONFIG_NAME, dataFolder.absolutePath, ConfigLoader::class.java.classLoader)
        }
    }

    /** Чтение yml через MirikAPI: плоская карта, ключи вложенных секций - через точку. */
    private fun readYml(file: File): Map<String, Any?> {
        if (!file.exists()) {
            return emptyMap()
        }
        return loadYmlFile(file.path)
    }

    /**
     * Старый json-конфиг Velocity - читается тем же MirikAPI: json - валидный yaml,
     * поэтому отдельный json-парсер плагину не нужен.
     */
    private fun readJson(file: File): Map<String, Any?> {
        if (!file.exists()) {
            return emptyMap()
        }
        return try {
            loadYmlFile(file.path)
        } catch (e: Throwable) {
            emptyMap()
        }
    }
}
