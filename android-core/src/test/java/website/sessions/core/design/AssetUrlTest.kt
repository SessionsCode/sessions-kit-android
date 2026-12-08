package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

/** Uploads arrive host-relative (`profileImage { url }`); images resolve them against the site. */
class AssetUrlTest {
    @Test fun resolvesAHostRelativeUpload() {
        assertEquals(
            "https://go.sessions.website/assets/images/01M84E?w=96&format=webp",
            SessionsImageLoader.resolve("/assets/images/01M84E?w=96&format=webp", "https://go.sessions.website/"),
        )
    }

    @Test fun leavesAbsoluteAndOtherUrlsAlone() {
        val origin = "https://go.sessions.website"
        assertEquals("https://cdn.example/a.png", SessionsImageLoader.resolve("https://cdn.example/a.png", origin))
        assertEquals("/data/user/0/cache/a.png", SessionsImageLoader.resolve("/data/user/0/cache/a.png", origin))
        assertEquals("/assets/images/x", SessionsImageLoader.resolve("/assets/images/x", null))
    }
}
