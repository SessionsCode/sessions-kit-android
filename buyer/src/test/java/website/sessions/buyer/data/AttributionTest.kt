package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The capture rules of the web's attribution. */
class AttributionLinksTest {
    @Test fun readsUtmsAndTheLandingPage() {
        val touch = AttributionLinks.touch(
            "https://go.sessions.website/@harbour-yoga?utm_source=instagram&utm_medium=social&utm_campaign=Spring%20Launch&utm_term=yoga&utm_content=reel",
        )!!
        assertEquals("instagram", touch.source)
        assertEquals("social", touch.medium)
        assertEquals("Spring Launch", touch.campaign)
        assertEquals("yoga", touch.term)
        assertEquals("reel", touch.content)
        assertEquals("go.sessions.website", touch.landingHost)
        assertEquals("/@harbour-yoga", touch.landingPath)
        assertNull(touch.referrerHost)
        assertNull(touch.click)
    }

    @Test fun keepsTheFirstClickIdInPrecedenceOrder() {
        // Both on one link: gclid outranks fbclid whatever order the query lists them in.
        val touch = AttributionLinks.touch("https://go.sessions.website/@a?fbclid=FB.1&gclid=G-2")!!
        assertEquals("gclid", touch.click?.parameter)
        assertEquals("G-2", touch.click?.id)
        val braid = AttributionLinks.touch("https://go.sessions.website/@a?wbraid=w1&gbraid=g1")!!
        assertEquals("gbraid", braid.click?.parameter)
    }

    @Test fun matchesClickIdKeysCaseInsensitively() {
        val touch = AttributionLinks.touch("https://go.sessions.website/@a?ScCid=abc123")!!
        assertEquals("sccid", touch.click?.parameter)
        assertEquals("abc123", touch.click?.id)
    }

    @Test fun dropsAnInvalidClickIdValue() {
        // A space (decoded `%20`) isn't a token character: that ID is skipped, the next one kept.
        val touch = AttributionLinks.touch("https://go.sessions.website/@a?gclid=bad%20value&msclkid=ok_1")!!
        assertEquals("msclkid", touch.click?.parameter)
        assertEquals("ok_1", touch.click?.id)
        // Too long, and nothing else sourced: no touch at all.
        assertNull(AttributionLinks.touch("https://go.sessions.website/@a?gclid=" + "x".repeat(513)))
        assertNull(AttributionLinks.touch("https://go.sessions.website/@a?fbclid=a%2Fb"))
    }

    @Test fun ignoresAnUnsourcedLink() {
        assertNull(AttributionLinks.touch("https://go.sessions.website/@harbour-yoga"))
        // A term or content alone isn't a campaign.
        assertNull(AttributionLinks.touch("https://go.sessions.website/@harbour-yoga?utm_term=yoga&utm_content=reel"))
        assertNull(AttributionLinks.touch("https://go.sessions.website/@harbour-yoga?utm_source=%20"))
        assertNull(AttributionLinks.touch("not a url"))
    }

    @Test fun aClickIdAloneIsSourced() {
        val touch = AttributionLinks.touch("https://go.sessions.website/invite/team/t1?ttclid=T.9")!!
        assertTrue(touch.isSourced)
        assertNull(touch.source)
    }
}

class AttributionStoreTest {
    private val day = 24L * 60 * 60 * 1000
    private val prefs = mutableMapOf<String, String>()
    private var clock = 1_000_000_000_000L
    private val store = AttributionStore(
        read = { prefs[it] },
        write = { k, v -> prefs[k] = v },
        remove = { prefs.remove(it) },
        now = { clock },
    )

    @Test fun nothingKeptSendsNothing() {
        assertNull(store.input())
        store.capture("https://go.sessions.website/@a")
        assertNull(store.input())
        assertTrue(prefs.isEmpty())
    }

    @Test fun setsTheFirstTouchOnceAndReplacesTheLast() {
        store.capture("https://go.sessions.website/@a?utm_source=flyer")
        clock += day
        store.capture("https://go.sessions.website/@a?utm_source=newsletter&utm_medium=email")
        val input = store.input()!!
        assertEquals("flyer", input.firstTouch?.source)
        assertEquals("newsletter", input.lastTouch?.source)
        assertEquals("email", input.lastTouch?.medium)
    }

    @Test fun dropsExpiredTouchesOnRead() {
        store.capture("https://go.sessions.website/@a?utm_source=flyer")
        // Past the last touch's 30 days, inside the first touch's 90.
        clock += 31 * day
        val input = store.input()!!
        assertEquals("flyer", input.firstTouch?.source)
        assertNull(input.lastTouch)
        assertNull(prefs[AttributionStore.LAST_KEY])
        // Past 90: gone, and the next touch becomes the first again.
        clock += 60 * day
        assertNull(store.input())
        store.capture("https://go.sessions.website/@a?gclid=abc")
        assertEquals("gclid", store.input()!!.firstTouch?.click?.parameter)
    }

    @Test fun anExpiredFirstTouchIsReplaced() {
        store.capture("https://go.sessions.website/@a?utm_source=old")
        clock += 91 * day
        store.capture("https://go.sessions.website/@a?utm_source=new")
        assertEquals("new", store.input()!!.firstTouch?.source)
    }

    @Test fun recordsADiscoveryHop() {
        store.recordDiscovery("go.sessions.website", "harbour-yoga")
        val touch = store.input()!!.lastTouch!!
        assertEquals("go.sessions.website", touch.referrerHost)
        assertEquals("go.sessions.website", touch.landingHost)
        assertEquals("/@harbour-yoga", touch.landingPath)
    }

    @Test fun encodesAsTheAttributionVariable() {
        store.capture("https://go.sessions.website/@a?utm_source=flyer")
        val json = Json { explicitNulls = false }
        val encoded = json.encodeToJsonElement(AttributionInput.serializer(), store.input()!!).jsonObject
        val first = encoded["firstTouch"]!!.jsonObject
        assertEquals(setOf("source", "landingPath", "landingHost"), first.keys)
    }

    @Test fun encodesTheClickAsOneNestedField() {
        store.capture("https://go.sessions.website/@a?gclid=G-1")
        val json = Json { explicitNulls = false }
        val first = json.encodeToJsonElement(AttributionInput.serializer(), store.input()!!).jsonObject["firstTouch"]!!.jsonObject
        assertEquals(setOf("parameter", "id"), first["click"]!!.jsonObject.keys)
        assertNull(first["clickId"])
    }

    @Test fun readsATouchStoredWithTheOldFlatClickId() {
        prefs[AttributionStore.FIRST_KEY] = """{"touch":{"landingPath":"/@a","clickIdParameter":"fbclid","clickId":"F.1"},"at":$clock}"""
        val click = store.input()!!.firstTouch!!.click!!
        assertEquals("fbclid", click.parameter)
        assertEquals("F.1", click.id)
    }

    @Test fun aPartialClickIsDroppedAndTheTouchKept() {
        prefs[AttributionStore.FIRST_KEY] = """{"touch":{"source":"google","click":{"parameter":"gclid"}},"at":$clock}"""
        val touch = store.input()!!.firstTouch!!
        assertEquals("google", touch.source)
        assertNull(touch.click)
    }

    @Test fun aCorruptEntryIsDropped() {
        prefs[AttributionStore.FIRST_KEY] = "{not json"
        assertNull(store.input())
        assertNull(prefs[AttributionStore.FIRST_KEY])
    }
}
