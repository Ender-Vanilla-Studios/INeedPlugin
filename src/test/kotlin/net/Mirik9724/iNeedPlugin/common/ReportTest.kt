package net.Mirik9724.iNeedPlugin.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReportTest {

    private val snapshot = TrackerSnapshot(
        totalPlugins = 12,
        enabledPlugins = 11,
        requiredTotal = 2,
        missingRequired = listOf("AuthMeReloaded"),
        disabledRequired = listOf("Vault"),
        checkedAtMillis = 0L
    )

    @Test
    fun `placeholders are replaced in a custom template`() {
        val text = Report.render(
            template = "%platform% / %version% / %plugins% / %missing% / %disabled%",
            mode = ReactionMode.STRICT,
            platform = "Bukkit",
            serverVersion = "1.21.4",
            javaVersion = "21.0.9",
            snapshot = snapshot
        )

        assertEquals("Bukkit / 1.21.4 / 12 / AuthMeReloaded / Vault", text)
    }

    @Test
    fun `action depends on the mode`() {
        val strict = Report.render(
            template = "%action%",
            mode = ReactionMode.STRICT,
            platform = "Bukkit",
            serverVersion = "1.21.4",
            javaVersion = "21",
            snapshot = snapshot
        )
        val soft = Report.render(
            template = "%action%",
            mode = ReactionMode.SOFT,
            platform = "Bukkit",
            serverVersion = "1.21.4",
            javaVersion = "21",
            snapshot = snapshot
        )

        assertTrue(strict.contains("остановлен"))
        assertTrue(soft.contains("мягкий"))
        assertFalse(strict.contains("мягкий"))
    }

    @Test
    fun `missing plugin and crashed plugin are problems`() {
        val baseline = snapshot.copy(requiredEnabled = setOf("vault"))
        val text = Report.render(
            template = "%problems%",
            mode = ReactionMode.SOFT,
            platform = "Bukkit",
            serverVersion = "1.21.4",
            javaVersion = "21",
            snapshot = snapshot,
            baseline = baseline
        )

        assertTrue(text.contains("- AuthMeReloaded (не установлен)"))
        assertTrue(text.contains("- Vault (упал или был выключен)"))
    }

    @Test
    fun `plugin disabled since start is skipped and not a problem`() {
        val baseline = snapshot.copy(requiredEnabled = setOf("authmereloaded"))
        val text = Report.render(
            template = "%problems%",
            mode = ReactionMode.STRICT,
            platform = "Bukkit",
            serverVersion = "1.21.4",
            javaVersion = "21",
            snapshot = snapshot,
            baseline = baseline
        )

        assertFalse(text.contains("Vault"))
        assertEquals(listOf("Vault (выключен с самого старта)"), snapshot.skipped(baseline))
    }

    @Test
    fun `mode falls back to the legacy shutdown key`() {
        val strict = PluginConfig.fromMap(mapOf("shutdown-on-missing" to true))
        val soft = PluginConfig.fromMap(mapOf("shutdown-on-missing" to false))

        assertEquals(ReactionMode.STRICT, strict.mode)
        assertEquals(ReactionMode.SOFT, soft.mode)
    }
}
