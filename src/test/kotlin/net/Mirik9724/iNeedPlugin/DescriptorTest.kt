package net.Mirik9724.iNeedPlugin

import com.google.gson.JsonParser
import org.yaml.snakeyaml.Yaml
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Проверка дескрипторов: Bukkit отказывается грузить плагин с битым plugin.yml
 * (InvalidDescriptionException), поэтому валидируем его в тестах.
 */
class DescriptorTest {

    private fun resource(name: String): String {
        val stream = DescriptorTest::class.java.getResourceAsStream("/" + name)
        assertNotNull(stream, "Ресурс $name не найден")
        return stream.bufferedReader().use { it.readText() }
    }

    @Test
    fun `plugin yml is valid yaml and has the required fields`() {
        val map = Yaml().load<Map<String, Any>>(resource("plugin.yml"))

        assertEquals("INeedPlugin", map["name"])
        assertEquals("net.Mirik9724.iNeedPlugin.bukkit.BukkitMain", map["main"])
        assertTrue(map["version"].toString().isNotBlank(), "version не задан")
        assertTrue(map.containsKey("api-version"), "api-version не задан")
        assertTrue(map.containsKey("description"), "description не задан")
    }

    @Test
    fun `velocity plugin json is valid json and points to the velocity entry point`() {
        val json = JsonParser.parseString(resource("velocity-plugin.json")).asJsonObject

        assertEquals("ineedplugin", json["id"].getAsString())
        assertEquals("net.Mirik9724.iNeedPlugin.velocity.VelocityMain", json["main"].getAsString())
        assertTrue(json["version"].getAsString().isNotBlank())
    }

    @Test
    fun `plugin name and dependencies follow bukkit rules`() {
        val map = Yaml().load<Map<String, Any>>(resource("plugin.yml"))

        // PluginNameValidator: только буквы, цифры, пробел, _ . -
        val valid = Regex("^[A-Za-z0-9 _.-]+$")
        assertTrue(valid.matches(map["name"].toString()), "Имя плагина невалидно для Bukkit")
        assertTrue(valid.matches(map["main"].toString().replace(".", "")), "main невалидно")

        val softDepends = map["softdepend"] as List<*>
        softDepends.forEach {
            assertTrue(valid.matches(it.toString()), "Имя зависимости невалидно: " + it)
        }
    }

    @Test
    fun `mirikapi dependency is declared on both platforms`() {
        val yaml = Yaml().load<Map<String, Any>>(resource("plugin.yml"))
        val softDepends = yaml["softdepend"] as? List<*>
        assertNotNull(softDepends, "softdepend не задан в plugin.yml")
        assertTrue(softDepends.contains("MirikAPI"), "MirikAPI не указан в softdepend")

        val json = JsonParser.parseString(resource("velocity-plugin.json")).asJsonObject
        val dependencies = json.getAsJsonArray("dependencies")
        assertTrue(dependencies.size() > 0, "dependencies пуст в velocity-plugin.json")
        assertEquals("mirikapi", dependencies[0].asJsonObject["id"].getAsString())
    }
}
