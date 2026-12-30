package com.fluxget.manager.downloads.ytdlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class YtFbUrlMatcherTest {

    @Test
    fun matchesStandardYouTubeWatchAndStripsPlaylistParams() {
        val raw = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL1234567890&index=3&start_radio=1"
        val result = YtFbUrlMatcher.extractYouTube(raw)
        assertNotNull(result)
        assertEquals(MediaPlatform.YOUTUBE, result!!.platform)
        assertEquals("dQw4w9WgXcQ", result.videoId)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", result.url)
    }

    @Test
    fun matchesYouTubeShortsLiveAndShortLinks() {
        val shorts = YtFbUrlMatcher.extractYouTube("https://youtube.com/shorts/abcDEF12345?feature=share")
        assertEquals(MediaPlatform.YOUTUBE, shorts?.platform)
        assertEquals("https://www.youtube.com/shorts/abcDEF12345", shorts?.url)

        val live = YtFbUrlMatcher.extractYouTube("https://m.youtube.com/live/xyz98765432")
        assertEquals(MediaPlatform.YOUTUBE, live?.platform)
        assertEquals("https://www.youtube.com/live/xyz98765432", live?.url)

        val short = YtFbUrlMatcher.extractYouTube("https://youtu.be/dQw4w9WgXcQ?si=abcdef123")
        assertEquals(MediaPlatform.YOUTUBE, short?.platform)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", short?.url)
    }

    @Test
    fun extractsFromMessyArabicShareText() {
        val arabicShare = "شاهد هذا الفيديو الرائع! \u200Fhttps://youtu.be/dQw4w9WgXcQ?list=PL99&index=1،"
        val yt = YtFbUrlMatcher.extractYouTube(arabicShare)
        assertNotNull(yt)
        assertEquals(MediaPlatform.YOUTUBE, yt!!.platform)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", yt.url)
    }

    @Test
    fun rejectsFacebookTikTokAndNonVideoUrls() {
        assertNull(YtFbUrlMatcher.extract("https://www.facebook.com/reel/123456789012345/"))
        assertNull(YtFbUrlMatcher.extract("https://fb.watch/ab12CD34ef/"))
        assertNull(YtFbUrlMatcher.extract("https://www.tiktok.com/@user/video/1234567890123456789"))
        assertNull(YtFbUrlMatcher.extract("https://vimeo.com/123456789"))
        assertNull(YtFbUrlMatcher.extract("https://example.com/video.mp4"))
        assertNull(YtFbUrlMatcher.extract("https://www.youtube.com/"))
        assertNull(YtFbUrlMatcher.extract("https://www.youtube.com/results?search_query=music"))
        assertNull(YtFbUrlMatcher.extract("plain text with no link"))
        assertNull(YtFbUrlMatcher.extract(null))
    }
}
