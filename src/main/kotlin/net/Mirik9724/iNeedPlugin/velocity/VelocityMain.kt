package net.Mirik9724.iNeedPlugin.velocity

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.google.inject.Inject
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent
import com.velocitypowered.api.plugin.Dependency
import com.velocitypowered.api.plugin.Plugin
import com.velocitypowered.api.proxy.ProxyServer
import net.Mirik9724.iNeedPlugin.common.DiscordNotifier
import net.Mirik9724.iNeedPlugin.common.Mirik
import net.Mirik9724.iNeedPlugin.common.Notifier
import net.Mirik9724.iNeedPlugin.common.PluginConfig
import net.Mirik9724.iNeedPlugin.common.PluginRecord
import net.Mirik9724.iNeedPlugin.common.PluginTracker
import net.Mirik9724.iNeedPlugin.common.ReactionMode
import net.Mirik9724.iNeedPlugin.common.Report
import net.Mirik9724.iNeedPlugin.common.TrackerSnapshot
import org.slf4j.Logger
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit

/**
 * Velocity точка входа. Velocity 3.x покрывает Minecraft 1.7.10 - 1.21+.
 *
 * Логика простая: следит за обязательными плагинами из конфига. Если какого-то нет,
 * он выключен или он упал - плагин пишет в Discord-вебхук (без секретов, но понятно
 * для админа) и останавливает прокси.
 */
@Plugin(
    id = "ineedplugin",
    name = "INeedPlugin",
    version = "0.5.0",
    description = "Следит за обязательными плагинами: при падении пишет в Discord и останавливает сервер",
    url = "https://github.com/Mirik9724",
    authors = ["Mirik9724"],
    dependencies = [Dependency(id = "mirikapi", optional = true)]
)
class VelocityMain @Inject constructor(
    private val logger: Logger,
    private val proxy: ProxyServer
) {

    private lateinit var log: Logger
    private lateinit var config: PluginConfig
    private lateinit var tracker: PluginTracker
    private lateinit var notifier: Notifier
    private var snapshot: TrackerSnapshot? = null
    private var failureHandled = false

    @Subscribe
    fun onProxyInitialization(event: ProxyInitializeEvent) {
        log = Mirik.logger("INeedPlugin", logger)
        config = loadConfig()
        tracker = PluginTracker(config.requiredPlugins)
        notifier = DiscordNotifier(config.webhookUrl, log = { log.warn(it) })

        log.info(
            "INeedPlugin: загружен, обязательных плагинов: " + config.requiredPlugins.size +
                ", режим: " + config.mode +
                ", вебхук: " + (if (config.webhookConfigured) "настроен" else "не настроен") +
                ", MirikAPI: " + (Mirik.version() ?: "не найден")
        )

        // Первая проверка - сразу после загрузки всех плагинов (Velocity грузит их до этого события).
        proxy.scheduler.buildTask(this, Runnable { check() })
            .delay(0, TimeUnit.SECONDS)
            .schedule()

        val period = config.checkIntervalSeconds.coerceAtLeast(5).toLong()
        proxy.scheduler.buildTask(this, Runnable { check() })
            .delay(period, TimeUnit.SECONDS)
            .repeat(period, TimeUnit.SECONDS)
            .schedule()
    }

    private fun collect(): TrackerSnapshot {
        val records = proxy.pluginManager.plugins.map {
            PluginRecord(
                it.description.id,
                it.description.version.orElse("unknown"),
                it.instance.isPresent
            )
        }
        return tracker.snapshot(records, System.currentTimeMillis())
    }

    private fun check() {
        val current = collect()
        val previous = snapshot
        snapshot = current
        if (current.healthy) {
            // Плагин вернулся - снова разрешаем реагировать на следующую поломку.
            failureHandled = false
            return
        }
        if (previous == null || previous.healthy) {
            handleFailure(current)
        }
    }

    private fun handleFailure(state: TrackerSnapshot) {
        if (failureHandled) {
            return
        }
        failureHandled = true
        val title = Report.render(
            template = config.titleTemplate,
            mode = config.mode,
            platform = "Velocity",
            serverVersion = proxy.version.name + " " + proxy.version.version,
            javaVersion = System.getProperty("java.version"),
            snapshot = state
        )
        val body = Report.render(
            template = config.bodyTemplate,
            mode = config.mode,
            platform = "Velocity",
            serverVersion = proxy.version.name + " " + proxy.version.version,
            javaVersion = System.getProperty("java.version"),
            snapshot = state
        )
        log.error("INeedPlugin: обязательный плагин недоступен, режим: " + config.mode)
        notifier.send(title, body)
        if (config.mode == ReactionMode.STRICT) {
            proxy.shutdown()
        }
    }

    private fun loadConfig(): PluginConfig {
        val path: Path = Paths.get("plugins", "ineedplugin", "config.json")
        val text = if (Files.exists(path)) {
            String(Files.readAllBytes(path), StandardCharsets.UTF_8)
        } else {
            Files.createDirectories(path.parent)
            val defaults = """
                {
                  "required-plugins": ["milogin", "whitelist-ultra", "luckperms", "limboapi", "mirikapi"],
                  "mode": "strict",
                  "check-interval-seconds": 30,
                  "shutdown-delay-seconds": 5,
                  "messages": {
                    "title": "INeedPlugin: требуемый плагин недоступен",
                    "body": "Платформа: %platform%\nВерсия: %version%\nJava: %java%\nПлагинов: %plugins% (включено %enabled%)\nОбязательных: %required%\nПроблемные плагины:\n%problems%\n%action%"
                  },
                  "discord": {
                    "webhook-url": ""
                  }
                }
            """.trimIndent()
            Files.write(path, defaults.toByteArray(StandardCharsets.UTF_8))
            defaults
        }
        val map: Map<String, Any?> = Gson().fromJson(
            text,
            object : TypeToken<Map<String, Any?>>() {}.type
        )
        return PluginConfig.fromMap(map)
    }
}
