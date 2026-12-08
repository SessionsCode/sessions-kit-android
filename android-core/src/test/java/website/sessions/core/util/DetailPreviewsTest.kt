package website.sessions.core.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class DetailPreviewsTest {
    private data class Row(val title: String)
    private data class Other(val name: String)

    @Before fun reset() = DetailPreviews.clear()
    @After fun tidy() = DetailPreviews.clear()

    @Test
    fun aPutPreviewIsTakenOnce() {
        DetailPreviews.put("session:1", Row("Spin"))
        assertEquals(Row("Spin"), DetailPreviews.take<Row>("session:1"))
        assertNull(DetailPreviews.take<Row>("session:1"))
    }

    @Test
    fun peekLeavesItInPlace() {
        DetailPreviews.put("session:1", Row("Spin"))
        assertEquals(Row("Spin"), DetailPreviews.peek<Row>("session:1"))
        assertEquals(Row("Spin"), DetailPreviews.take<Row>("session:1"))
    }

    @Test
    fun keysAndTypesKeepPreviewsApart() {
        DetailPreviews.put("session:1", Row("Spin"))
        DetailPreviews.put("session:2", Row("Yoga"))
        DetailPreviews.put("customer:1", Other("Sam"))
        assertEquals(Row("Yoga"), DetailPreviews.take<Row>("session:2"))
        assertEquals(Other("Sam"), DetailPreviews.take<Other>("customer:1"))
        // The wrong type reads as no preview rather than a crash.
        assertNull(DetailPreviews.take<Other>("session:1"))
    }

    @Test
    fun aLaterPutReplacesTheEarlierOne() {
        DetailPreviews.put("session:1", Row("Spin"))
        DetailPreviews.put("session:1", Row("Spin at noon"))
        assertEquals(Row("Spin at noon"), DetailPreviews.take<Row>("session:1"))
    }

    @Test
    fun onlyTheMostRecentlyUsedAreKept() {
        repeat(DetailPreviews.CAPACITY) { DetailPreviews.put("session:$it", Row("$it")) }
        // Touching the oldest keeps it; the next oldest goes instead.
        DetailPreviews.peek<Row>("session:0")
        DetailPreviews.put("session:new", Row("new"))
        assertEquals(DetailPreviews.CAPACITY, DetailPreviews.size)
        assertEquals(Row("0"), DetailPreviews.peek<Row>("session:0"))
        assertNull(DetailPreviews.peek<Row>("session:1"))
        assertEquals(Row("new"), DetailPreviews.peek<Row>("session:new"))
    }

    @Test
    fun aPreviewLastsUntilTheScreenLoads() {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        try {
            val status = MutableStateFlow<LoadStatus<String>>(LoadStatus.Idle)
            val preview = previewUntilLoaded(status, Row("Spin"), scope)
            assertEquals(Row("Spin"), preview.value)
            status.value = LoadStatus.Loading
            assertEquals(Row("Spin"), preview.value)
            status.value = LoadStatus.Loaded("Spin, loaded")
            assertNull(preview.value)
            // Gone for good: a reload going back through Loading doesn't bring it back.
            status.value = LoadStatus.Loading
            assertNull(preview.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aKeptAnswerAlreadyOnScreenNeedsNoPreview() {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        try {
            val status = MutableStateFlow<LoadStatus<String>>(LoadStatus.Loaded("kept"))
            assertNull(previewUntilLoaded(status, Row("Spin"), scope).value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aFailureDropsThePreviewForTheError() {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        try {
            val status = MutableStateFlow<LoadStatus<String>>(LoadStatus.Loading)
            val preview = previewUntilLoaded(status, Row("Spin"), scope)
            status.value = LoadStatus.Failed("offline")
            assertNull(preview.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun theFadingSkeletonKeepsThePreviewItShowed() {
        // The skeleton branch's holder, across the frames of a load: the
        // preview goes null as the page lands, but the outgoing branch still
        // draws the row rather than the bare skeleton while it fades.
        val shown = LastPreview<Row>()
        assertEquals(Row("Spin"), shown.update(Row("Spin")))
        assertEquals(Row("Spin"), shown.update(null))
        assertEquals(Row("Spin"), shown.update(null))
        // A skeleton branch entered later (a retry) gets a fresh holder: nothing comes back.
        assertNull(LastPreview<Row>().update(null))
    }
}
