package net.Mirik9724.iNeedPlugin.velocity

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.google.inject.Inject
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent
import com.velocitypowered.api.plugin.Plugin
import com.velocitypowered.api.proxy.ProxyServer
import net.Mirik9724.iNeedPlugin.common.DiscordNotifier
import net.Mirik9724.iNeedPlugin.common.Notifier
import net.Mirik9724.iNeedPlugin.common.PluginConfig
import net.Mirik9724.iNeedPlugin.common.PluginRecord
import net.Mirik9724.iNeedPlugin.common.PluginTracker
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
    version = "0.3.0",
    description = "Следит за обязательными плагинами: при падении пишет в Discord и останавливает сервер",
    url = "https://github.com/Mirik9724",
    authors = ["Mirik9724"]
)
class VelocityMain @Inject constructor(
    private val logger: Logger,
    private val proxy: ProxyServer
) {

    private lateinit var config: PluginConfig
    private lateinit var tracker: PluginTracker
    private lateinit var notifier: Notifier
    private var snapshot: TrackerSnapshot? = null
    private var failureHandled = false

    @Subscribe
    fun onProxyInitialization(event: ProxyInitializeEvent) {
        config = loadConfig()
        tracker = PluginTracker(config.requiredPlugins)
        notifier = DiscordNotifier(config.webhookUrl, log = { logger.warn(it) })

        // Первая проверка - отдельной задачей, чтобы не блокировать старт прокси.
        proxy.scheduler.buildTask(this, Runnable { check() })
            .delay(1, TimeUnit.SECONDS)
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
        if (!current.healthy && (previous == null || previous.healthy)) {
            handleFailure(current)
        }
    }

    private fun handleFailure(state: TrackerSnapshot) {
        if (failureHandled) {
            return
        }
        failureHandled = true
        val message = Report.failureMessage(
            platform = "Velocity",
            serverVersion = proxy.version.name + " " + proxy.version.version,
            javaVersion = System.getProperty("java.version"),
            snapshot = state
        )
        logger.error("INeedPlugin: обязательный плагин недоступен, останавливаю прокси")
        notifier.send("INeedPlugin: требуемый плагин недоступен", message)
        if (config.shutdownOnMissing) {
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
                  "required-plugins": [],
                  "check-interval-seconds": 30,
                  "shutdown-on-missing": true,
                  "shutdown-delay-seconds": 5,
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
