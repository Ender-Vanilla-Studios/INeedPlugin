package net.Mirik9724.iNeedPlugin.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PluginTrackerTest {

    @Test
    fun `missing and disabled required plugins are detected`() {
        val tracker = PluginTracker(listOf("AuthMeReloaded", "Vault"))
        val snapshot = tracker.snapshot(
            listOf(
                PluginRecord("Vault", "1.7.3", false),
                PluginRecord("EssentialsX", "2.20.0", true)
            ),
            0L
        )

        assertEquals(2, snapshot.totalPlugins)
        assertEquals(1, snapshot.enabledPlugins)
        assertEquals(listOf("AuthMeReloaded"), snapshot.missingRequired)
        assertEquals(listOf("Vault"), snapshot.disabledRequired)
        assertFalse(snapshot.healthy)
        assertEquals(
            listOf("AuthMeReloaded (не установлен)", "Vault (выключен)"),
            snapshot.problems()
        )
    }

    @Test
    fun `report tells the admin what is broken and keeps no secrets`() {
        val tracker = PluginTracker(listOf("AuthMeReloaded"))
        val snapshot = tracker.snapshot(listOf(PluginRecord("EssentialsX", "2.20.0", true)), 0L)

        val message = Report.render(
            template = MessageTemplates.DEFAULT_BODY,
            mode = ReactionMode.STRICT,
            platform = "Bukkit",
            serverVersion = "1.21.4-R0.1-SNAPSHOT",
            javaVersion = "21.0.9",
            snapshot = snapshot
        )

        assertTrue(message.contains("AuthMeReloaded"))
        assertTrue(message.contains("1.21.4-R0.1-SNAPSHOT"))
        assertTrue(message.contains("не установлен"))
        assertFalse(message.contains("webhook"))
    }

    @Test
    fun `config is parsed from a flat map`() {
        val config = PluginConfig.fromMap(
            mapOf(
                "required-plugins" to listOf("AuthMeReloaded"),
                "check-interval-seconds" to 42.0,
                "mode" to "soft",
                "discord" to mapOf("webhook-url" to " https://example.invalid/hook ")
            )
        )

        assertEquals(listOf("AuthMeReloaded"), config.requiredPlugins)
        assertEquals(42, config.checkIntervalSeconds)
        assertEquals(ReactionMode.SOFT, config.mode)
        assertEquals("https://example.invalid/hook", config.webhookUrl)
        assertTrue(config.webhookConfigured)
    }
}
