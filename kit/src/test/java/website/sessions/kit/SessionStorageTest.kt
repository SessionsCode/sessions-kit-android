package website.sessions.kit

import android.content.SharedPreferences
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import website.sessions.buyer.app.BuyerBuild
import website.sessions.core.auth.AuthSession
import website.sessions.core.auth.TokenStore
import website.sessions.core.model.Id
import website.sessions.core.push.PushConfig

/** Two businesses in one app keep a session each: every graph names its files for its business. */
class SessionStorageTest {
    private val files = mutableMapOf<String, MemoryPreferences>()
    private val json = Json { ignoreUnknownKeys = true }

    private fun build(handle: String) = BuyerBuild(
        push = PushConfig("", "", "", ""),
        isDebugBuild = false,
        appVersion = "1.0",
        passkeys = false,
        storagePrefix = KitRuntime.storagePrefix("go.sessions.website", handle, preview = false),
    )

    private fun store(build: BuyerBuild) =
        TokenStore(json, build.storageName("sessions_auth")) { name -> files.getOrPut(name) { MemoryPreferences() } }

    @Test fun eachBusinessReadsBackOnlyItsOwnToken() = runTest {
        val harbour = build("harbour-yoga-4f2a")
        val pulse = build("pulse-strength-demo")
        assertNotEquals(harbour.storageName("sessions_auth"), pulse.storageName("sessions_auth"))

        store(harbour).save(AuthSession("harbour-token", Id("user_1")))
        store(pulse).save(AuthSession("pulse-token", Id("user_2")))

        // Fresh stores, as a new launch reads them.
        assertEquals("harbour-token", store(harbour).current()?.token)
        assertEquals("pulse-token", store(pulse).current()?.token)
        store(pulse).clear()
        assertEquals("harbour-token", store(harbour).current()?.token)
        assertEquals(null, store(pulse).current())
    }

    @Test fun everyFileAGraphKeepsIsNamedForItsBusiness() {
        val a = build("harbour-yoga-4f2a")
        val b = build("pulse-strength-demo")
        listOf("sessions_auth", "sessions_app", "sessions_attribution", "sessions_spot_holds", "graphql-responses", "schedule").forEach {
            assertNotEquals(it, a.storageName(it), b.storageName(it))
        }
    }

    /** A plain in-memory [SharedPreferences]: enough for the token store. */
    private class MemoryPreferences : SharedPreferences {
        private val values = mutableMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = values.toMutableMap()
        override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defValues: MutableSet<String>?) = values[key] as MutableSet<String>? ?: defValues
        override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
        override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
        override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
        override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue
        override fun contains(key: String) = key in values
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val changes = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            private var clear = false
            override fun putString(key: String, value: String?) = apply { changes[key] = value }
            override fun putStringSet(key: String, values: MutableSet<String>?) = apply { changes[key] = values }
            override fun putInt(key: String, value: Int) = apply { changes[key] = value }
            override fun putLong(key: String, value: Long) = apply { changes[key] = value }
            override fun putFloat(key: String, value: Float) = apply { changes[key] = value }
            override fun putBoolean(key: String, value: Boolean) = apply { changes[key] = value }
            override fun remove(key: String) = apply { removals += key }
            override fun clear() = apply { clear = true }
            override fun commit(): Boolean {
                if (clear) values.clear()
                removals.forEach(values::remove)
                values.putAll(changes)
                return true
            }
            override fun apply() {
                commit()
            }
        }
    }
}
