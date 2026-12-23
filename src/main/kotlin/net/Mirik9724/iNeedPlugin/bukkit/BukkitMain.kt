package net.Mirik9724.iNeedPlugin.bukkit

import net.Mirik9724.iNeedPlugin.common.ConfigLoader
import net.Mirik9724.iNeedPlugin.common.DiscordNotifier
import net.Mirik9724.iNeedPlugin.common.JulLogger
import net.Mirik9724.iNeedPlugin.common.MessageTemplates
import net.Mirik9724.iNeedPlugin.common.Mirik
import net.Mirik9724.iNeedPlugin.common.Notifier
import net.Mirik9724.iNeedPlugin.common.PluginConfig
import net.Mirik9724.iNeedPlugin.common.PluginRecord
import net.Mirik9724.iNeedPlugin.common.PluginTracker
import net.Mirik9724.iNeedPlugin.common.ReactionMode
import net.Mirik9724.iNeedPlugin.common.Report
import net.Mirik9724.iNeedPlugin.common.TrackerSnapshot
import org.bukkit.Bukkit
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.server.PluginDisableEvent
import org.bukkit.plugin.java.JavaPlugin
import net.Mirik9724.iNeedPlugin.common.PluginLogger
import java.lang.reflect.Method
import java.util.ArrayDeque

/**
 * Bukkit/Spigot/Paper точка входа.
 * Используется только API 1.8.8, поэтому плагин работает на 1.8.8 - 1.21.x.
 *
 * Логика простая: следит за обязательными плагинами из конфига. Если какого-то нет,
 * он выключен или он упал - плагин пишет в Discord-вебхук (без секретов, но понятно
 * для админа) и останавливает сервер.
 */
class BukkitMain : JavaPlugin(), Listener {

    private lateinit var log: PluginLogger
    private lateinit var config: PluginConfig
    private lateinit var tracker: PluginTracker
    private lateinit var notifier: DiscordNotifier
    private var snapshot: TrackerSnapshot? = null
    /** Снимок первого тика: какие обязательные плагины были включены при старте. */
    private var baseline: TrackerSnapshot? = null
    private var lastProblems: List<String> = emptyList()
    private var lastSkipped: List<String> = emptyList()
    private val disableEvents = ArrayDeque<Long>()
    private var failureHandled = false
    private var shuttingDown = false
    private var stoppingMethod: Method? = null

    override fun onEnable() {
        log = JulLogger(getLogger())
        config = ConfigLoader.load(dataFolder)
        tracker = PluginTracker(config.requiredPlugins)
        notifier = DiscordNotifier(
            webhookUrl = config.webhookUrl,
            timeoutSeconds = config.webhookTimeoutSeconds,
            attempts = config.webhookAttempts,
            logger = log
        )

        server.pluginManager.registerEvents(this, this)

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
            log.error("INeedPlugin: Discord webhook не настроен (discord.webhook-url в config.yml) - уведомления в Discord не придут")
        }

        val period = config.checkIntervalSeconds.coerceAtLeast(5).toLong() * 20L
        // Первая проверка - на следующем тике: к этому моменту включены ВСЕ плагины.
        server.scheduler.runTaskTimer(this, Runnable { checkNow() }, 1L, period)
    }

    private fun collect(): TrackerSnapshot {
        val byName = HashMap<String, PluginRecord>()
        server.pluginManager.plugins.forEach {
            byName[it.name.lowercase()] = PluginRecord(it.name, it.description.version, it.isEnabled)
        }
        // Часть плагинов (на Paper - легаси и paperweight) может не попасть в общий список,
        // поэтому каждый обязательный ищем ещё и по имени.
        config.requiredPlugins.forEach { required ->
            val key = required.lowercase()
            if (!byName.containsKey(key)) {
                val plugin = server.pluginManager.getPlugin(required)
                if (plugin != null) {
                    byName[key] = PluginRecord(plugin.name, plugin.description.version, plugin.isEnabled)
                }
            }
        }
        return tracker.snapshot(byName.values.toList(), System.currentTimeMillis())
    }

    private fun checkNow() {
        val current = collect()
        val base = baseline ?: current
        // Плагин, который включился позже, тоже считаем "был включён" - его падение ловим.
        baseline = base.copy(requiredEnabled = base.requiredEnabled + current.requiredEnabled)
        snapshot = current

        val problems = current.problems(base)
        if (problems.isEmpty()) {
            // Обязательные плагины, выключенные с самого старта, - это решение админа, не поломка.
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

    /** Плагин упал или был выключен - реагируем сразу, не дожидаясь плановой проверки. */
    @EventHandler
    fun onPluginDisable(event: PluginDisableEvent) {
        if (shuttingDown || isServerStopping()) {
            return
        }
        // Массовое отключение = reload или остановка сервера, а не падение плагина.
        val now = System.currentTimeMillis()
        disableEvents.addLast(now)
        while (disableEvents.isNotEmpty() && now - disableEvents.first() > 1500L) {
            disableEvents.removeFirst()
        }
        if (disableEvents.size > 1) {
            return
        }
        val name = event.plugin.name ?: return
        val base = baseline ?: return
        // Плагин, который не был включён при старте, падением не считаем.
        if (!base.requiredEnabled.contains(name.lowercase())) {
            return
        }
        val current = collect()
        val problems = current.problems(base)
        if (problems.isEmpty()) {
            return
        }
        snapshot = current
        lastProblems = problems
        handleFailure(current, base)
    }

    private fun handleFailure(state: TrackerSnapshot, base: TrackerSnapshot) {
        if (failureHandled) {
            return
        }
        failureHandled = true
        val title = Report.render(
            template = config.titleTemplate,
            mode = config.mode,
            platform = "Bukkit",
            serverVersion = server.bukkitVersion,
            javaVersion = System.getProperty("java.version"),
            snapshot = state,
            baseline = base
        )
        val body = Report.render(
            template = config.bodyTemplate,
            mode = config.mode,
            platform = "Bukkit",
            serverVersion = server.bukkitVersion,
            javaVersion = System.getProperty("java.version"),
            snapshot = state,
            baseline = base
        )
        val problemText = state.problems(base).joinToString(", ")
        log.error("INeedPlugin: обязательный плагин недоступен (" + problemText + "), режим: " + config.mode)
        if (!config.webhookConfigured && !config.shutdownWithoutWebhook) {
            log.error("INeedPlugin: Discord webhook не настроен, сервер НЕ останавливаю - уведомить нечем. Исправь discord.webhook-url или включи shutdown-without-webhook")
            return
        }

        // Вебхук отправляем в фоне, а в STRICT режиме гарантируем остановку ПОСЛЕ завершения попыток отправки,
        // с защитным тайм-аутом на случай зависания сети.
        server.scheduler.runTaskAsynchronously(this, Runnable {
            try {
                if (config.webhookConfigured) {
                    notifier.send(title, body)
                }
            } finally {
                if (config.mode == ReactionMode.STRICT) {
                    server.scheduler.runTask(this, Runnable { stopServer() })
                }
            }
        })

        if (config.mode == ReactionMode.STRICT) {
            val delay = config.shutdownDelaySeconds.coerceAtLeast(1).toLong() * 20L
            server.scheduler.runTaskLater(this, Runnable { stopServer() }, delay)
        }
    }

    private fun stopServer() {
        if (shuttingDown) {
            return
        }
        shuttingDown = true
        log.error("INeedPlugin: останавливаю сервер")
        Bukkit.shutdown()
    }

    /** На 1.13+ есть Server#isStopping, на старых версиях метода нет - тогда просто false. */
    private fun isServerStopping(): Boolean {
        try {
            var method = stoppingMethod
            if (method == null) {
                method = server.javaClass.getMethod("isStopping")
                stoppingMethod = method
            }
            return method.invoke(server) as? Boolean ?: false
        } catch (e: Exception) {
            return false
        }
    }
}
