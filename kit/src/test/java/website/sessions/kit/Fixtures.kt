package website.sessions.kit

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.io.File

/** The fixtures both platforms' kit tests read, from `sessions-kit/` (the build passes the folder). */
internal object Fixtures {
    fun read(name: String): JsonElement {
        val folder = System.getProperty("sessionsKit.fixtures") ?: error("Run through Gradle: it passes sessionsKit.fixtures")
        val file = File(folder, name)
        check(file.exists()) { "Missing shared fixture $file" }
        return Json.parseToJsonElement(file.readText())
    }
}
