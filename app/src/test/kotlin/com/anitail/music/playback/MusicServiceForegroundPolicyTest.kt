package com.anitail.music.playback

import android.content.Intent
import com.anitail.music.ui.component.MusicWidgetProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicServiceForegroundPolicyTest {
    @Test
    fun shouldPromoteForegroundOnStartCommand_returnsTrueForMediaButtonAndPlaybackActions() {
        assertTrue(shouldPromoteForegroundOnStartCommand(Intent.ACTION_MEDIA_BUTTON))
        assertTrue(shouldPromoteForegroundOnStartCommand(MusicWidgetProvider.ACTION_PLAY_PAUSE))
        assertTrue(shouldPromoteForegroundOnStartCommand(MusicWidgetProvider.ACTION_NEXT))
        assertTrue(shouldPromoteForegroundOnStartCommand(MusicWidgetProvider.ACTION_PREV))
    }

    @Test
    fun shouldPromoteForegroundOnStartCommand_returnsFalseForNullAndNonPlaybackActions() {
        assertFalse(shouldPromoteForegroundOnStartCommand(null))
        assertFalse(shouldPromoteForegroundOnStartCommand("com.anitail.music.action.UPDATE_WIDGET"))
        assertFalse(shouldPromoteForegroundOnStartCommand(MusicService.ACTION_DOWNLOAD_LYRICS))
        assertFalse(shouldPromoteForegroundOnStartCommand("com.anitail.music.action.CLOSE_PLAYER"))
        assertFalse(shouldPromoteForegroundOnStartCommand("com.anitail.music.action.TOGGLE_LIKE"))
    }
}
