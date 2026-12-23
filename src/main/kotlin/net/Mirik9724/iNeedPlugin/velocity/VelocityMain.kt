package net.Mirik9724.iNeedPlugin.velocity

import com.google.inject.Inject
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent
import com.velocitypowered.api.plugin.Dependency
import com.velocitypowered.api.plugin.Plugin
import com.velocitypowered.api.proxy.ProxyServer
import net.Mirik9724.iNeedPlugin.common.ConfigLoader
import net.Mirik9724.iNeedPlugin.common.DiscordNotifier
import net.Mirik9724.iNeedPlugin.common.Mirik
import net.Mirik9724.iNeedPlugin.common.Notifier
import net.Mirik9724.iNeedPlugin.common.PluginConfig
import net.Mirik9724.iNeedPlugin.common.PluginLogger
import net.Mirik9724.iNeedPlugin.common.PluginRecord
import net.Mirik9724.iNeedPlugin.common.PluginTracker
import net.Mirik9724.iNeedPlugin.common.ReactionMode
import net.Mirik9724.iNeedPlugin.common.Report
import net.Mirik9724.iNeedPlugin.common.TrackerSnapshot
import org.slf4j.Logger
import java.io.File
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
    version = "0.8.1",
    description = "Следит за обязательными плагинами: при падении пишет в Discord и останавливает сервер",
    url = "https://github.com/Mirik9724",
    authors = ["Mirik9724"],
    dependencies = [Dependency(id = "mirikapi", optional = false)]
)
class VelocityMain @Inject constructor(
    private val logger: Logger,
    private val proxy: ProxyServer
) {

    private lateinit var log: PluginLogger
    private lateinit var config: PluginConfig
    private lateinit var tracker: PluginTracker
    private lateinit var notifier: DiscordNotifier
    private var snapshot: TrackerSnapshot? = null
    /** Снимок первой проверки: какие обязательные плагины были включены при старте. */
    private var baseline: TrackerSnapshot? = null
    private var lastProblems: List<String> = emptyList()
    private var lastSkipped: List<String> = emptyList()
    private var failureHandled = false
    private var shuttingDown = false

    @Subscribe
    fun onProxyInitialization(event: ProxyInitializeEvent) {
        log = Slf4jLogger(logger)
        val configDir = File("plugins/ineedplugin")
        config = ConfigLoader.load(configDir, File(configDir, "config.json"))
        tracker = PluginTracker(config.requiredPlugins)
        notifier = DiscordNotifier(
            webhookUrl = config.webhookUrl,
            timeoutSeconds = config.webhookTimeoutSeconds,
            attempts = config.webhookAttempts,
            logger = log
        )

        log.info(
            "INeedPlugin: загружен, обязательных плагинов: " + config.requiredPlugins.size +
                ", режим: " + config.mode +
                ", вебхук: " + (if (config.webhookConfigured) "настроен" else "не настроен") +
                ", MirikAPI: " + (Mirik.version() ?: "не найден")
        )

        if (config.webhookConfigured) {
            notifier.warnIfUrlLooksWrong()
            if (config.testMessageOnStart) {
                notifier.sendTestMessage()
            }
        } else {
            log.error("INeedPlugin: Discord webhook не настроен (discord.webhook-url в config.json) - уведомления в Discord не придут")
        }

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
        val byName = HashMap<String, PluginRecord>()
        proxy.pluginManager.plugins.forEach { container ->
            val id = container.description.id
            val name = container.description.name.orElse(id)
            val record = PluginRecord(id, container.description.version.orElse("unknown"), container.instance.isPresent)
            byName[id.lowercase()] = record
            byName[name.lowercase()] = record
        }
        // Обязательные ищем ещё и по id / name - на случай если плагина нет в общем списке.
        config.requiredPlugins.forEach { required ->
            val key = required.lowercase()
            if (!byName.containsKey(key)) {
                val found = proxy.pluginManager.getPlugin(required)
                if (found.isPresent) {
                    val container = found.get()
                    val id = container.description.id
                    val name = container.description.name.orElse(id)
                    val record = PluginRecord(id, container.description.version.orElse("unknown"), container.instance.isPresent)
                    byName[id.lowercase()] = record
                    byName[name.lowercase()] = record
                }
            }
        }
        return tracker.snapshot(byName.values.toList(), System.currentTimeMillis())
    }

    private fun check() {
        val current = collect()
        val base = baseline ?: current
        // Плагин, который включился позже, тоже считаем "был включён" - его падение ловим.
        baseline = base.copy(requiredEnabled = base.requiredEnabled + current.requiredEnabled)
        snapshot = current

        val problems = current.problems(base)
        if (problems.isEmpty()) {
            val skipped = current.skipped(base)
            if (skipped != lastSkipped) {
                lastSkipped = skipped
                if (skipped.isNotEmpty()) {
                    log.warn("INeedPlugin: обязательные плагины выключены с самого старта, пропускаю: " + skipped.joinToString(", "))
                }
            }
            lastProblems = emptyList()
            failureHandled = false
            return
        }
        if (problems != lastProblems) {
            lastProblems = problems
            handleFailure(current, base)
        }
    }

    private fun handleFailure(state: TrackerSnapshot, base: TrackerSnapshot) {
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
            snapshot = state,
            baseline = base
        )
        val body = Report.render(
            template = config.bodyTemplate,
            mode = config.mode,
            platform = "Velocity",
            serverVersion = proxy.version.name + " " + proxy.version.version,
            javaVersion = System.getProperty("java.version"),
            snapshot = state,
            baseline = base
        )
        val problemText = state.problems(base).joinToString(", ")
        log.error("INeedPlugin: обязательный плагин недоступен (" + problemText + "), режим: " + config.mode)
        if (!config.webhookConfigured && !config.shutdownWithoutWebhook) {
            log.error("INeedPlugin: Discord webhook не настроен, прокси НЕ останавливаю - уведомить нечем. Исправь discord.webhook-url или включи shutdown-without-webhook")
            return
        }

        // Асинхронная отправка в Discord через планировщик Velocity, в STRICT режиме — с гарантированной остановкой после отправки
        if (config.webhookConfigured) {
            proxy.scheduler.buildTask(this, Runnable {
                try {
                    notifier.send(title, body)
                } finally {
                    if (config.mode == ReactionMode.STRICT) {
                        proxy.scheduler.buildTask(this, Runnable { shutdownProxy() }).schedule()
                    }
                }
            }).schedule()

            if (config.mode == ReactionMode.STRICT) {
                val delay = config.shutdownDelaySeconds.coerceAtLeast(1).toLong()
                proxy.scheduler.buildTask(this, Runnable { shutdownProxy() })
                    .delay(delay, TimeUnit.SECONDS)
                    .schedule()
            }
        } else {
            if (config.mode == ReactionMode.STRICT) {
                shutdownProxy()
            }
        }
    }

    private fun shutdownProxy() {
        if (shuttingDown) {
            return
        }
        shuttingDown = true
        log.error("INeedPlugin: останавливаю прокси")
        proxy.shutdown()
    }
}
