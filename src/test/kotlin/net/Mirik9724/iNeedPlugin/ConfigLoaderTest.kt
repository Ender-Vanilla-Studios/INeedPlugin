package net.Mirik9724.iNeedPlugin

import net.Mirik9724.iNeedPlugin.common.ConfigLoader
import net.Mirik9724.iNeedPlugin.common.ReactionMode
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Общая логика конфига: yml одинаково читается на Bukkit и Velocity.
 * MirikAPI может отсутствовать - тогда используется встроенный SnakeYAML.
 */
class ConfigLoaderTest {

    @Test
    fun `yml is read with nested sections flattened`() {
        val dir = Files.createTempDirectory("ineedplugin").toFile()
        File(dir, "config.yml").writeText(
            """
            required-plugins:
              - LuckPerms
              - WorldGuard
            mode: soft
            check-interval-seconds: 45
            shutdown-without-webhook: true
            discord:
              webhook-url: 'https://discord.com/api/webhooks/1/token'
            messages:
              title: 'Тема'
            """.trimIndent()
        )

        val config = ConfigLoader.load(dir)

        assertEquals(listOf("LuckPerms", "WorldGuard"), config.requiredPlugins)
        assertEquals(ReactionMode.SOFT, config.mode)
        assertEquals(45, config.checkIntervalSeconds)
        assertTrue(config.shutdownWithoutWebhook)
        assertEquals("https://discord.com/api/webhooks/1/token", config.webhookUrl)
        assertEquals("Тема", config.titleTemplate)

        dir.deleteRecursively()
    }

    @Test
    fun `legacy json keeps working when yml has no values`() {
        val dir = Files.createTempDirectory("ineedplugin").toFile()
        File(dir, "config.yml").writeText("""required-plugins: []""")
        File(dir, "config.json").writeText(
            """{"required-plugins":["Vault"],"discord":{"webhook-url":"https://legacy.invalid/hook"}}"""
        )

        val config = ConfigLoader.load(dir, File(dir, "config.json"))

        assertEquals(listOf("Vault"), config.requiredPlugins)
        assertEquals("https://legacy.invalid/hook", config.webhookUrl)

        dir.deleteRecursively()
    }
}
