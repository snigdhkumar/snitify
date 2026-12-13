package com.snitrix.snitify.data.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicRepositoryTest {

    private val repo = MusicRepository()

    @Test
    fun isCallRecordingOrNonMusic_filtersWhatsAppAudioAndVoiceNotes() {
        assertTrue(
            repo.isCallRecordingOrNonMusic(
                path = "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Audio/AUD-20261213-WA0001.mp3",
                title = "AUD-20261213-WA0001",
                artist = "Unknown Artist",
                album = "WhatsApp Audio",
                durationSec = 45
            )
        )

        assertTrue(
            repo.isCallRecordingOrNonMusic(
                path = "/storage/emulated/0/WhatsApp/Media/WhatsApp Voice Notes/202650/PTT-20261213-WA0002.opus",
                title = "PTT-20261213-WA0002",
                artist = "Unknown Artist",
                album = "202650",
                durationSec = 18
            )
        )

        assertTrue(
            repo.isCallRecordingOrNonMusic(
                path = "/storage/emulated/0/Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Audio/clip.m4a",
                title = "clip",
                artist = "Unknown Artist",
                album = "WhatsApp Business Audio",
                durationSec = 30
            )
        )
    }

    @Test
    fun isCallRecordingOrNonMusic_allowsNormalLocalSongs() {
        assertFalse(
            repo.isCallRecordingOrNonMusic(
                path = "/storage/emulated/0/Music/Blinding Lights.mp3",
                title = "Blinding Lights",
                artist = "The Weeknd",
                album = "After Hours",
                durationSec = 200
            )
        )

        assertFalse(
            repo.isCallRecordingOrNonMusic(
                path = "/storage/emulated/0/Download/Tum Hi Ho - Arijit Singh.m4a",
                title = "Tum Hi Ho - Arijit Singh",
                artist = "Arijit Singh",
                album = "Aashiqui 2",
                durationSec = 262
            )
        )
    }
}
