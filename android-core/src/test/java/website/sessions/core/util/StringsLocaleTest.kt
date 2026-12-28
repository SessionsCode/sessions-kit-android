package website.sessions.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/** Lists of names join in the language the app's strings are drawn in, never a German phone's "und". */
class StringsLocaleTest {
    @Test
    fun theStringsLanguageWinsAndTheDevicesRegionStays() {
        assertEquals(Locale.forLanguageTag("en-DE"), stringsLocale("en", Locale.GERMANY))
        assertEquals(Locale.forLanguageTag("fr-DE"), stringsLocale("fr", Locale.GERMANY))
    }

    @Test
    fun aDeviceAlreadyInTheStringsLanguageIsKeptWhole() {
        assertEquals(Locale.CANADA_FRENCH, stringsLocale("fr", Locale.CANADA_FRENCH))
        assertEquals(Locale.UK, stringsLocale("en", Locale.UK))
    }

    @Test
    fun aDeviceWithNoRegionGetsTheBareLanguage() {
        assertEquals(Locale.ENGLISH, stringsLocale("en", Locale.GERMAN))
    }

    /**
     * Every language any Android module ships strings in has android-core's `strings_language`
     * naming it. Without it, `stringsLocale()` falls back to `values` ("en") on a phone in that
     * language, and its lists join with "and" inside translated copy.
     */
    @Test
    fun everyShippedLanguageNamesItself() {
        // Unit tests run from the module's directory, packages/android-core.
        val repo = File("").absoluteFile.parentFile.parentFile
        val core = File(repo, "packages/android-core/src/main/res")
        assertTrue("android-core's res folder at $core", core.isDirectory)
        val languageFolder = Regex("""values-([a-z]{2,3})(-r[A-Z]{2})?""")
        val modules = listOf("apps", "packages").flatMap { parent ->
            File(repo, parent).listFiles().orEmpty().filter { it.name.startsWith("android-") }
        }
        val shipped = modules
            .flatMap { module ->
                module.walkTopDown()
                    .onEnter { it.name != "build" && !it.name.startsWith(".") }
                    .filter { it.isDirectory && it.parentFile.name == "res" && it.parentFile.parentFile.name == "main" }
                    .toList()
            }
            .filter { folder -> folder.listFiles().orEmpty().any { it.name.startsWith("strings") && it.extension == "xml" } }
            .mapNotNull { languageFolder.matchEntire(it.name)?.groupValues?.get(1) }
            .toSortedSet()
        assertTrue("found the shipped languages", shipped.containsAll(listOf("fr", "es")))
        for (language in shipped) {
            val file = File(core, "values-$language/strings_language.xml")
            assertTrue("$file names $language", file.isFile && file.readText().contains(">$language</string>"))
        }
    }
}
