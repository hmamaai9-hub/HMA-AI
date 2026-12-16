package com.example

import com.example.data.media.SocialVideoLinkResolver
import com.example.data.media.VideoLinkPlatform
import com.example.data.model.AppUiLanguage
import com.example.data.model.EditorCaptionBoxShape
import com.example.data.model.EditorCaptionStyle
import com.example.data.model.EditorExportSettings
import com.example.data.model.GeneratedRecap
import com.example.data.model.RecapBeat
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapTone
import com.example.data.model.SubtitleCue
import com.example.ui.i18n.studioStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialLinkAndLocalizationTest {

    @Test
    fun `extractFirstUrl strips trailing punctuation`() {
        val raw = "Watch this clip (https://vt.tiktok.com/ZS12345/?is_from_webapp=1)."
        assertEquals(
            "https://vt.tiktok.com/ZS12345/?is_from_webapp=1",
            SocialVideoLinkResolver.extractFirstUrl(raw)
        )
        assertNull(SocialVideoLinkResolver.extractFirstUrl("no link here"))
    }

    @Test
    fun `detectPlatform classifies supported hosts and rejects YouTube`() {
        assertEquals(
            VideoLinkPlatform.TIKTOK,
            SocialVideoLinkResolver.detectPlatform("https://www.tiktok.com/@creator/video/123456")
        )
        assertEquals(
            VideoLinkPlatform.FACEBOOK,
            SocialVideoLinkResolver.detectPlatform("https://fb.watch/abc123/")
        )
        assertEquals(
            VideoLinkPlatform.INSTAGRAM,
            SocialVideoLinkResolver.detectPlatform("https://www.instagram.com/reel/Cx123/")
        )
        assertEquals(
            VideoLinkPlatform.DIRECT,
            SocialVideoLinkResolver.detectPlatform("https://cdn.example.com/clip.mp4?token=abc")
        )
        assertEquals(
            VideoLinkPlatform.UNSUPPORTED,
            SocialVideoLinkResolver.detectPlatform("https://youtu.be/dQw4w9WgXcQ")
        )
        assertEquals(
            VideoLinkPlatform.UNSUPPORTED,
            SocialVideoLinkResolver.detectPlatform("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        )

        assertTrue(SocialVideoLinkResolver.isSupportedClipboardCandidate("https://vt.tiktok.com/abc/"))
        assertFalse(SocialVideoLinkResolver.isSupportedClipboardCandidate("https://youtube.com/shorts/xyz"))
        assertFalse(SocialVideoLinkResolver.isSupportedClipboardCandidate("plain text"))
    }

    @Test
    fun `studioStrings Burmese and English parity has no blank strings or format mismatches`() {
        val mm = studioStrings(AppUiLanguage.BURMESE)
        val en = studioStrings(AppUiLanguage.ENGLISH)

        val placeholderRegex = Regex("""%(?:\d+\$)?[sdf]""")
        val mmLeafMap = collectStringFields(mm)
        val enLeafMap = collectStringFields(en)

        assertEquals(mmLeafMap.keys, enLeafMap.keys)
        assertTrue(mmLeafMap.size > 150)

        mmLeafMap.forEach { (key, mmVal) ->
            val enVal = enLeafMap.getValue(key)
            assertTrue("Burmese string '$key' must not be blank", mmVal.isNotBlank())
            assertTrue("English string '$key' must not be blank", enVal.isNotBlank())

            val mmPlaceholders = placeholderRegex.findAll(mmVal).map { it.value }.toList()
            val enPlaceholders = placeholderRegex.findAll(enVal).map { it.value }.toList()
            assertEquals(
                "Format placeholder count mismatch on '$key': MM='$mmVal' vs EN='$enVal'",
                enPlaceholders.size,
                mmPlaceholders.size
            )
        }
    }

    @Test
    fun `generatedRecap formats clean SRT and plain script`() {
        val recap = GeneratedRecap(
            title = "Mystery Night",
            videoName = "night.mp4",
            videoUri = null,
            outputLanguage = RecapOutputLanguage.BURMESE,
            tone = RecapTone.STORY_NARRATION,
            length = RecapLength.SHORT,
            estimatedDuration = "00:10",
            genreTags = listOf("Thriller"),
            openingHook = "A strange knock echoed.",
            beats = listOf(
                RecapBeat("00:00 - 00:05", "Hallway", "He opens the door.", "00:00 - 00:05")
            ),
            subtitles = listOf(
                SubtitleCue(0L, 2_500L, "A strange knock echoed."),
                SubtitleCue(2_600L, 5_000L, "He opens the door.")
            ),
            closingCta = "Follow for part 2"
        )

        val srt = recap.toSrtString()
        assertTrue(srt.contains("1\n00:00:00,000 --> 00:00:02,500\nA strange knock echoed."))
        assertTrue(srt.contains("2\n00:00:02,600 --> 00:00:05,000\nHe opens the door."))

        val script = recap.toPlainScript()
        assertTrue(script.contains("Mystery Night"))
        assertTrue(script.contains("[HOOK] A strange knock echoed."))
        assertTrue(script.contains("[OUTRO] Follow for part 2"))
    }

    @Test
    fun `editorExportSettings withPreset applies cohesive style tokens`() {
        val cleanOutline = EditorExportSettings().withPreset(EditorCaptionStyle.CLEAN_OUTLINE)
        assertEquals(EditorCaptionBoxShape.NONE, cleanOutline.boxShape)
        assertEquals(0.0f, cleanOutline.boxOpacity, 0.001f)
        assertTrue(cleanOutline.outlineWidthDp >= 5.0f)

        val broadcast = cleanOutline.withPreset(EditorCaptionStyle.BROADCAST_BAR)
        assertEquals(EditorCaptionBoxShape.FULL_BAR, broadcast.boxShape)
        assertTrue(broadcast.boxOpacity > 0.8f)
    }

    private fun collectStringFields(root: Any, prefix: String = ""): Map<String, String> {
        val out = linkedMapOf<String, String>()
        root.javaClass.declaredFields.forEach { field ->
            field.isAccessible = true
            val value = field.get(root) ?: return@forEach
            val key = if (prefix.isEmpty()) field.name else "$prefix.${field.name}"
            when (value) {
                is String -> out[key] = value
                else -> if (value.javaClass.name.startsWith("com.example.ui.i18n.")) {
                    out.putAll(collectStringFields(value, key))
                }
            }
        }
        return out
    }
}
