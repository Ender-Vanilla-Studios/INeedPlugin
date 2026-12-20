package net.Mirik9724.iNeedPlugin.bukkit

import net.Mirik9724.iNeedPlugin.common.DiscordNotifier
import net.Mirik9724.iNeedPlugin.common.Notifier
import net.Mirik9724.iNeedPlugin.common.PluginConfig
import net.Mirik9724.iNeedPlugin.common.PluginRecord
import net.Mirik9724.iNeedPlugin.common.PluginTracker
import net.Mirik9724.iNeedPlugin.common.Report
import net.Mirik9724.iNeedPlugin.common.TrackerSnapshot
import org.bukkit.Bukkit
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.server.PluginDisableEvent
import org.bukkit.plugin.java.JavaPlugin
import java.lang.reflect.Method

/**
 * Bukkit/Spigot/Paper точка входа.
 * Используется только API 1.8.8, поэтому плагин работает на 1.8.8 - 1.21.x.
 *
 * Логика простая: следит за обязательными плагинами из конфига. Если какого-то нет,
 * он выключен или он упал - плагин пишет в Discord-вебхук (без секретов, но понятно
 * для админа) и останавливает сервер.
 */
class BukkitMain : JavaPlugin(), Listener {

    private lateinit var config: PluginConfig
    private lateinit var tracker: PluginTracker
    private lateinit var notifier: Notifier
    private var snapshot: TrackerSnapshot? = null
    private var failureHandled = false
    private var shuttingDown = false
    private var stoppingMethod: Method? = null

    override fun onEnable() {
        saveDefaultConfig()
        config = PluginConfig.fromMap(getConfig().getValues(false))
        tracker = PluginTracker(config.requiredPlugins)
        notifier = DiscordNotifier(config.webhookUrl, log = { logger.warning(it) })

        server.pluginManager.registerEvents(this, this)

        checkNow()

        val period = config.checkIntervalSeconds.coerceAtLeast(5).toLong() * 20L
        server.scheduler.runTaskTimer(this, Runnable { checkNow() }, period, period)
    }

    private fun collect(): TrackerSnapshot {
        val records = server.pluginManager.plugins.map {
            PluginRecord(it.name, it.description.version, it.isEnabled)
        }
        return tracker.snapshot(records, System.currentTimeMillis())
    }

    private fun checkNow() {
        val current = collect()
        val previous = snapshot
        snapshot = current
        if (!current.healthy && (previous == null || previous.healthy)) {
            handleFailure(current)
        }
    }

    /** Плагин упал или был выключен - реагируем сразу, не дожидаясь плановой проверки. */
    @EventHandler
    fun onPluginDisable(event: PluginDisableEvent) {
        if (shuttingDown || isServerStopping()) {
            return
        }
        val name = event.plugin.name ?: return
        if (config.requiredPlugins.none { it.equals(name, ignoreCase = true) }) {
            return
        }
        val current = collect()
        snapshot = current
        handleFailure(current)
    }

    private fun handleFailure(state: TrackerSnapshot) {
        if (failureHandled) {
            return
        }
        failureHandled = true
        val message = Report.failureMessage(
            platform = "Bukkit",
            serverVersion = server.bukkitVersion,
            javaVersion = System.getProperty("java.version"),
            snapshot = state
        )
        logger.severe("INeedPlugin: обязательный плагин недоступен, сервер будет остановлен")

        // Вебхук отправляем в фоне, чтобы не блокировать основной поток сервера.
        server.scheduler.runTaskAsynchronously(this, Runnable {
            notifier.send("INeedPlugin: требуемый плагин недоступен", message)
            server.scheduler.runTask(this, Runnable { stopServer() })
        })

        // Страховка: если отправка зависла, сервер всё равно гасим.
        val delay = config.shutdownDelaySeconds.coerceAtLeast(1).toLong() * 20L
        server.scheduler.runTaskLater(this, Runnable { stopServer() }, delay)
    }

    private fun stopServer() {
        if (shuttingDown) {
            return
        }
        shuttingDown = true
        logger.severe("INeedPlugin: останавливаю сервер")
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
