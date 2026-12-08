package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The same table as the web's `videoLink` tests. */
class VideoLinkTest {
    @Test
    fun readsEveryYouTubeLinkShape() {
        listOf(
            "https://www.youtube.com/watch?v=aBcDeF12345",
            "https://youtube.com/watch?list=PL1&v=aBcDeF12345&t=30s",
            "https://m.youtube.com/watch?v=aBcDeF12345",
            "https://music.youtube.com/watch?v=aBcDeF12345",
            "https://youtu.be/aBcDeF12345?si=abc",
            "https://www.youtube.com/embed/aBcDeF12345",
            "https://www.youtube-nocookie.com/embed/aBcDeF12345",
            "https://www.youtube.com/shorts/aBcDeF12345",
            "https://www.youtube.com/live/aBcDeF12345?feature=share",
        ).forEach { assertEquals(it, "aBcDeF12345", VideoLink.youTubeVideoId(it)) }
    }

    @Test
    fun findsNoVideoElsewhere() {
        listOf(
            "https://www.youtube.com/@afterglow",
            "https://www.youtube.com/playlist?list=PL1",
            "https://www.youtube.com/watch?v=short",
            "https://evil.example/watch?v=aBcDeF12345",
            "https://notyoutube.com/watch?v=aBcDeF12345",
            "not a url",
        ).forEach { assertNull(it, VideoLink.youTubeVideoId(it)) }
    }

    @Test
    fun givesYouTubeItsStillAndOtherHostsTheirName() {
        assertEquals(
            VideoLink("https://youtu.be/aBcDeF12345", "YouTube", "https://i.ytimg.com/vi/aBcDeF12345/hqdefault.jpg"),
            VideoLink.parse("https://youtu.be/aBcDeF12345"),
        )
        assertEquals(VideoLink("https://www.vimeo.com/123", "vimeo.com", null), VideoLink.parse("https://www.vimeo.com/123"))
    }

    @Test
    fun refusesAnythingButAWebLink() {
        assertNull(VideoLink.parse("javascript:alert(1)"))
        assertNull(VideoLink.parse("nope"))
    }
}
