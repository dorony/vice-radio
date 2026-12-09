package com.viceradio;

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
@Config(sdk = 34, application = android.app.Application.class)
public class RadioServiceTest {
    @Test public void catalogOnlyIncludesThe23OnlineStations() {
        Stations stations=new Stations(RuntimeEnvironment.getApplication());
        assertEquals(23,stations.catalog.size());
        assertNull(stations.get("demo-neon-drive"));
        assertNotNull(stations.get("wktt"));
        assertNotNull(stations.get("the-wipe"));
        for (var station:stations.catalog) {
            var broadcast=GtaMusic.station(station.id());
            assertEquals("https",broadcast.uri().getScheme());
            assertEquals("audio.gtamusic.fun",broadcast.uri().getHost());
            assertTrue(broadcast.durationMs()>0);
        }
    }
    @Test public void savedRealStationSurvivesUpdateButOldDemoFallsBackToFlash() {
        Stations stations=new Stations(RuntimeEnvironment.getApplication());
        stations.saveStation("demo-after-hours");
        assertEquals("flash-fm",stations.savedStation());
        stations.saveStation("wktt");
        assertEquals("wktt",stations.savedStation());
    }
    @Test public void onlineCueFollowsTheSharedClock() {
        assertEquals(new BroadcastClock.Cue(0,345),GtaMusic.cue(120345,120000));
        assertEquals(new BroadcastClock.Cue(0,0),GtaMusic.cue(240000,120000));
    }

    @Test public void carBrowserReturnsOnlyTheStationGridWithUniqueLocalArtwork() throws Exception {
        ServiceController<RadioService> svc=Robolectric.buildService(RadioService.class).create();
        try {
            RadioService radio=svc.get();
            var root=radio.browseItems(RadioService.ROOT);
            assertEquals(1,root.size());
            assertEquals("Stations",root.get(0).mediaMetadata.title.toString());
            assertEquals(2,root.get(0).mediaMetadata.extras.getInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT"));
            assertEquals(RadioService.STATIONS,radio.browseItems("vice:root").get(0).mediaId);
            assertTrue(radio.browseItems("vice:demos").isEmpty());
            var grid=radio.browseItems(root.get(0).mediaId);
            assertEquals(23,grid.size());
            assertEquals(23,radio.browseItems("vice:ready").size());
            var coverUris=new java.util.HashSet<android.net.Uri>();
            for (var station:grid) {
                assertTrue(station.mediaMetadata.isPlayable);
                var uri=station.mediaMetadata.artworkUri;
                assertEquals("android.resource",uri.getScheme());
                assertTrue(coverUris.add(uri));
                try (var artwork=radio.getContentResolver().openInputStream(uri)) {
                    assertNotNull(station.mediaId,artwork);
                    assertTrue(station.mediaId,artwork.read()!=-1);
                }
            }
        } finally {
            svc.destroy();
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
            assertEquals("afrobank-fm",player.getCurrentMediaItem().mediaId);
            assertTrue(player.isCurrentMediaItemLive());
            assertFalse(player.isCurrentMediaItemSeekable());
            assertEquals(androidx.media3.common.C.TIME_UNSET,player.getDuration());
            assertEquals(0,player.getCurrentPosition());
            player.seekToNext();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("back-country-radio",player.getCurrentMediaItem().mediaId);
            var backCover=player.getCurrentMediaItem().mediaMetadata.artworkUri;
            assertEquals(StationArt.uri(svc.get(),"back-country-radio"),backCover);
            player.seekToPreviousMediaItem();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("afrobank-fm",player.getCurrentMediaItem().mediaId);
            player.seekToPrevious();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("wktt",player.getCurrentMediaItem().mediaId);
            assertNotEquals(backCover,player.getCurrentMediaItem().mediaMetadata.artworkUri);
            player.seekToNext();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("afrobank-fm",player.getCurrentMediaItem().mediaId);
        } finally {
            svc.destroy();
        }
    }
}
