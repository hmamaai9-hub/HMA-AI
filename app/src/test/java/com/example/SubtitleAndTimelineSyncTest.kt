package com.example

import com.example.data.media.ExternalSubtitleParser
import com.example.data.media.SubtitleTimelineSyncer
import com.example.data.model.ExternalSubtitleFormat
import com.example.data.model.ExternalSubtitleTrack
import com.example.data.model.GeneratedAudioClip
import com.example.data.model.GeneratedRecap
import com.example.data.model.RecapBeat
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapTone
import com.example.data.model.SubtitleCue
import com.example.data.model.TimelineClip
import com.example.data.model.VoicePersona
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SubtitleAndTimelineSyncTest {

    @Test
    fun `parseText parses SRT with html tags and deduplicates overlaps`() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,500
            <i>First line</i>

            2
            00:00:01,200 --> 00:00:03,600
            First line

            3
            00:00:04,000 --> 00:00:07,250
            {\an8}<b>Second</b> line
        """.trimIndent()

        val track = ExternalSubtitleParser.parseText(srt, "movie_clip.srt")
        assertEquals(ExternalSubtitleFormat.SRT, track.format)
        assertEquals(2, track.cueCount)
        assertEquals(1_000L, track.cues[0].startMs)
        assertEquals("First line", track.cues[0].text)
        assertEquals(4_000L, track.cues[1].startMs)
        assertEquals(7_250L, track.cues[1].endMs)
        assertEquals("Second line", track.cues[1].text)
    }

    @Test
    fun `parseText parses VTT and timed VUB formats`() {
        val vtt = """
            WEBVTT

            NOTE Header comment

            00:02.500 --> 00:05.000
            Opening scene

            00:06.000 --> 00:09.000
            Hero arrives
        """.trimIndent()

        val vttTrack = ExternalSubtitleParser.parseText(vtt, "subs.vtt")
        assertEquals(ExternalSubtitleFormat.VTT, vttTrack.format)
        assertEquals(2, vttTrack.cueCount)
        assertEquals(2_500L, vttTrack.cues.first().startMs)

        val vub = """
            [00:01 - 00:04] Ko Aung: Mingalaba
            00:05 Ma Su: Hello there
            00:09 Ko Aung: Let's go
        """.trimIndent()

        val vubTrack = ExternalSubtitleParser.parseText(vub, "notes.vub")
        assertEquals(ExternalSubtitleFormat.VUB, vubTrack.format)
        assertEquals(3, vubTrack.cueCount)
        assertEquals(1_000L, vubTrack.cues[0].startMs)
        assertEquals(4_000L, vubTrack.cues[0].endMs)
        assertEquals(5_000L, vubTrack.cues[1].startMs)
        assertTrue(vubTrack.cues[1].endMs > vubTrack.cues[1].startMs)

        val (speakerCount, summary) = ExternalSubtitleParser.extractSpeakerHints(vubTrack.cues)
        assertEquals(2, speakerCount)
        assertTrue(summary.contains("Ko Aung"))
        assertTrue(summary.contains("Ma Su"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `parseText rejects blank subtitle input`() {
        ExternalSubtitleParser.parseText("   \n\t ", "empty.srt")
    }

    @Test
    fun `external track adjustedCues applies offset and drops expired cues`() {
        val track = ExternalSubtitleTrack(
            fileName = "demo.srt",
            format = ExternalSubtitleFormat.SRT,
            cues = listOf(
                SubtitleCue(500L, 1_500L, "Early"),
                SubtitleCue(5_000L, 7_000L, "Later")
            ),
            offsetMs = -2_000L
        )
        val adjusted = track.adjustedCues()
        assertEquals(1, adjusted.size)
        assertEquals("Later", adjusted.single().text)
        assertEquals(3_000L, adjusted.single().startMs)
        assertEquals(5_000L, adjusted.single().endMs)
    }

    @Test
    fun `autoSyncClips aligns video speed to audio duration within drift tolerance`() {
        val clips = listOf(
            TimelineClip(
                id = "clip_0",
                orderIndex = 1,
                text = "Scene one narration",
                audioFilePath = "/tmp/a0.wav",
                audioDurationMs = 3_000L,
                sourceStartMs = 0L,
                sourceEndMs = 6_000L,
                voiceSpeed = 1.0f,
                videoSpeed = 1.0f
            ),
            TimelineClip(
                id = "clip_1",
                orderIndex = 2,
                text = "Scene two narration",
                audioFilePath = "/tmp/a1.wav",
                audioDurationMs = 4_000L,
                sourceStartMs = 6_050L,
                sourceEndMs = 8_050L,
                voiceSpeed = 1.0f,
                videoSpeed = 1.0f
            )
        )

        assertTrue(SubtitleTimelineSyncer.outOfSyncClipCount(clips) == 2)
        val synced = SubtitleTimelineSyncer.autoSyncClips(clips, totalVideoDurationMs = 20_000L)
        assertEquals(0, SubtitleTimelineSyncer.outOfSyncClipCount(synced))
        assertEquals(2.0f, synced[0].videoSpeed, 0.02f)
        assertEquals(0.5f, synced[1].videoSpeed, 0.02f)
        assertEquals(1, SubtitleTimelineSyncer.chainedAfterOrderIndex(synced, 1))
        assertNull(SubtitleTimelineSyncer.chainedAfterOrderIndex(synced, 0))
    }

    @Test
    fun `computeAutoSyncedVideoSpeed clamps extremes safely`() {
        assertEquals(
            SubtitleTimelineSyncer.MAX_VIDEO_SPEED,
            SubtitleTimelineSyncer.computeAutoSyncedVideoSpeed(60_000L, 1_000L),
            0.001f
        )
        assertEquals(
            SubtitleTimelineSyncer.MIN_VIDEO_SPEED,
            SubtitleTimelineSyncer.computeAutoSyncedVideoSpeed(300L, 15_000L),
            0.001f
        )
    }

    @Test
    fun `splitLineForReadableCaptions respects Burmese cluster boundaries`() {
        val burmeseSentence = "ဒီဇာတ်ကားထဲမှာ မင်းသားက အန္တရာယ်တွေကြားထဲကနေ မိသားစုကို ကယ်တင်ဖို့ အစွမ်းကုန် ကြိုးစားသွားတာကို တွေ့ရမှာပါ။"
        val parts = SubtitleTimelineSyncer.splitLineForReadableCaptions(burmeseSentence, maxCharsPerCue = 36)
        assertTrue(parts.size >= 2)
        parts.forEach { piece ->
            assertTrue(piece.isNotBlank())
            val firstCode = piece.first().code
            // Never begin a caption chunk with Myanmar combining dependent marks/virama/asat
            assertTrue(firstCode !in 0x102B..0x103E)
        }
        assertTrue(abs(parts.joinToString("").length - burmeseSentence.replace(" ", "").length) < 10)
    }

    @Test
    fun `remapRecapBeatsAndSubtitlesFromClips updates timecodes and subtitles sequentially`() {
        val recap = GeneratedRecap(
            title = "Test Recap",
            videoName = "clip.mp4",
            videoUri = null,
            outputLanguage = RecapOutputLanguage.BURMESE,
            tone = RecapTone.STORY_NARRATION,
            length = RecapLength.SHORT,
            estimatedDuration = "00:05",
            genreTags = listOf("Drama"),
            openingHook = "Hook",
            beats = listOf(
                RecapBeat("00:00 - 00:02", "Opening shot", "Line 1", "00:00 - 00:04")
            ),
            subtitles = emptyList(),
            closingCta = "Subscribe"
        )
        val clips = listOf(
            TimelineClip(
                id = "clip_0",
                orderIndex = 1,
                text = "Line 1 updated",
                audioFilePath = "/tmp/c0.wav",
                audioDurationMs = 2_000L,
                sourceStartMs = 0L,
                sourceEndMs = 4_000L,
                videoSpeed = 2.0f
            ),
            TimelineClip(
                id = "clip_1",
                orderIndex = 2,
                text = "Line 2 added",
                audioFilePath = "/tmp/c1.wav",
                audioDurationMs = 3_000L,
                sourceStartMs = 5_000L,
                sourceEndMs = 8_000L,
                videoSpeed = 1.0f
            )
        )

        val remapped = SubtitleTimelineSyncer.remapRecapBeatsAndSubtitlesFromClips(recap, clips)
        assertEquals(2, remapped.beats.size)
        assertEquals("00:00 - 00:02", remapped.beats[0].timecode)
        assertEquals("00:02 - 00:05", remapped.beats[1].timecode)
        assertEquals(2, remapped.subtitles.size)
        assertEquals(0L, remapped.subtitles[0].startMs)
        assertEquals(2_000L, remapped.subtitles[0].endMs)
        assertEquals(2_000L, remapped.subtitles[1].startMs)
        assertEquals(5_000L, remapped.subtitles[1].endMs)
        assertNotNull(GeneratedAudioClip(text = "x", voicePersona = VoicePersona.THIHA_FREE, speed = 1f, filePath = "", durationMs = 1000L))
    }
}
