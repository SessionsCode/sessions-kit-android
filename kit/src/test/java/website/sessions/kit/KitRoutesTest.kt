package website.sessions.kit

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every route a buyer screen navigates to is one the kit registers — as a
 * sheet, or ignored. A nav host throws on a route it doesn't know, so a new
 * screen a buyer app pushes would otherwise crash a business's app.
 */
class KitRoutesTest {
    private val navigation = Regex("""\bnavigate\(\s*([A-Z]\w*Routes)\.(\w+)""")
    private val routeObject = Regex("""^(?:internal |private )?object (\w*Routes)\b""", RegexOption.MULTILINE)
    private val packageLine = Regex("""^package ([\w.]+)""", RegexOption.MULTILINE)

    @Test
    fun everyNavigatedRouteIsRegisteredOrIgnored() {
        val sources = File(System.getProperty("sessionsKit.buyerSources") ?: error("Run through Gradle"))
        val files = sources.walk().filter { it.extension == "kt" }.map { it.readText() }.toList()
        val objects = files.flatMap { text ->
            val pkg = packageLine.find(text)?.groupValues?.get(1) ?: return@flatMap emptyList()
            routeObject.findAll(text).map { it.groupValues[1] to "$pkg.${it.groupValues[1]}" }.toList()
        }.toMap()
        val references = files.flatMap { text -> navigation.findAll(text).map { it.groupValues[1] to it.groupValues[2] }.toList() }.toSet()
        assertTrue("found only ${references.size} navigations: is the scan broken?", references.size >= 10)

        val known = kitDestinations.map { it.route }.toSet() + ignoredRoutes
        val missing = references.mapNotNull { (owner, member) ->
            val type = Class.forName(objects[owner] ?: error("No route object $owner in the buyer sources"))
            // `Routes.session(id)` builds the `SESSION` route: the constant named for it.
            val field = type.getField(member.replace(Regex("([a-z])([A-Z])"), "$1_$2").uppercase())
            val route = field.get(null) as String
            "$owner.$member → $route".takeIf { route !in known }
        }
        assertTrue("Routes a buyer screen can go to that the kit neither shows nor ignores: $missing", missing.isEmpty())
    }
}
