package com.viceradio;

import android.app.Application;
import android.os.Looper;
import androidx.media3.common.Player;
import androidx.media3.session.MediaLibraryService.MediaLibrarySession;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ServiceController;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class RadioServiceTest {
    @Test public void catalogSeparatesRockstarStationsFromPlayableDemos() throws Exception {
        Application app=RuntimeEnvironment.getApplication();
        Stations stations=new Stations(app);
        assertEquals(23,stations.catalog.stream().filter(s->!s.demo()).count());
        assertEquals(3,stations.playable().size());
        assertTrue(stations.clips(stations.get("flash-fm")).isEmpty());
        for(Stations.Station s:stations.playable()) {
            assertTrue(s.demo());
            try(var audio=app.getAssets().open(s.asset())) {
                assertTrue(audio.read()>=0);
            }
        }
    }

    @Test public void playerCommandsWrapPlayableStationsAndNeverSeekWithinTheProgram() {
        ServiceController<RadioService> svc=Robolectric.buildService(RadioService.class).create();
        try {
            MediaLibrarySession session=svc.get().onGetSession(null);
            Player player=session.getPlayer();
            assertTrue(player.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM));
            assertTrue(player.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS));
            assertFalse(player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM));
            player.seekToNextMediaItem();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("demo-neon-drive",player.getCurrentMediaItem().mediaId);
            player.seekToNext();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("demo-after-hours",player.getCurrentMediaItem().mediaId);
            player.seekToPreviousMediaItem();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("demo-neon-drive",player.getCurrentMediaItem().mediaId);
            player.seekToPrevious();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("demo-coastline",player.getCurrentMediaItem().mediaId);
        } finally {
            svc.destroy();
        }
    }
}
