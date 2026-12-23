package net.Mirik9724.iNeedPlugin

import org.yaml.snakeyaml.Yaml
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DescriptorTest {
    private fun resource(name: String): String {
        val stream = DescriptorTest::class.java.getResourceAsStream("/" + name)
        assertNotNull(stream, "Ресурс $name не найден")
        return stream.bufferedReader().use { it.readText() }
    }

    @Test
    fun pluginYmlIsValidYaml() {
        val map = Yaml().load<Map<String, Any>>(resource("plugin.yml"))
        assertEquals("INeedPlugin", map["name"])
        assertEquals("net.Mirik9724.iNeedPlugin.bukkit.BukkitMain", map["main"])
        assertTrue(map["version"].toString().isNotBlank())
        assertTrue(map.containsKey("api-version"))
    }

    @Test
    fun velocityPluginJsonIsValid() {
        val map = Yaml().load<Map<String, Any>>(resource("velocity-plugin.json"))
        assertEquals("ineedplugin", map["id"])
        assertEquals("net.Mirik9724.iNeedPlugin.velocity.VelocityMain", map["main"])
        assertTrue(map["version"].toString().isNotBlank())
    }

    @Test
    fun dependenciesDeclared() {
        val yaml = Yaml().load<Map<String, Any>>(resource("plugin.yml"))
        val depends = yaml["depend"] as List<*>
        assertTrue(depends.contains("MirikAPI"))
        val velocityMap = Yaml().load<Map<String, Any>>(resource("velocity-plugin.json"))
        val dependencies = velocityMap["dependencies"] as List<*>
        val dep = dependencies[0] as Map<*, *>
        assertEquals("mirikapi", dep["id"])
    }
}
