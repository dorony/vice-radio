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
    @Test public void catalogMakesAllStationsPlayableWithTheExpectedSource() throws Exception {
        Application app=RuntimeEnvironment.getApplication();
        Stations stations=new Stations(app);
        assertEquals(23,stations.catalog.stream().filter(s->!s.demo()).count());
        assertEquals(26,stations.playable().size());
        assertEquals(19645000L, stations.clips(stations.get("flash-fm")).get(0).duration());
        for(Stations.Station s:stations.playable()) {
            var clip=stations.clips(s).get(0);
            if (s.demo()) {
                try(var audio=app.getAssets().open(s.asset())) { assertTrue(audio.read()>=0); }
                assertEquals("asset",clip.uri().getScheme());
            } else {
                assertTrue(GtaMusic.isOnline(clip.uri()));
                assertTrue(clip.duration()>0);
            }
        }
    }

    @Test public void onlineCueFollowsTheSharedClock() {
        assertEquals(new BroadcastClock.Cue(0,345),GtaMusic.cue(120345,120000));
        assertEquals(new BroadcastClock.Cue(0,0),GtaMusic.cue(240000,120000));
    }
    @Test public void importedRecordingOverridesOnlineSourceUntilRemoved() throws Exception {
        Application app=RuntimeEnvironment.getApplication();
        String name="64efe2fe-3af7-4d97-80a4-b151fd4d7569.audio";
        java.io.File dir=new java.io.File(app.getFilesDir(),"programs");
        assertTrue(dir.isDirectory() || dir.mkdirs());
        java.io.File f=new java.io.File(dir,name);
        assertTrue(f.createNewFile());
        String row=new org.json.JSONArray().put(new org.json.JSONObject().put("file",name)
                .put("ms",30000).put("title","Example")).toString();
        app.getSharedPreferences("stations",0).edit().putString("program:wktt",row).apply();
        Stations stations=new Stations(app);
        var wktt=stations.get("wktt");
        assertEquals("file",stations.clips(wktt).get(0).uri().getScheme());
        stations.clear(wktt);
        assertTrue(GtaMusic.isOnline(stations.clips(wktt).get(0).uri()));
        assertFalse(f.exists());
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
            player.seekToNext();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("back-country-radio",player.getCurrentMediaItem().mediaId);
            player.seekToPreviousMediaItem();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("afrobank-fm",player.getCurrentMediaItem().mediaId);
            player.seekToPrevious();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("demo-coastline",player.getCurrentMediaItem().mediaId);
        } finally {
            svc.destroy();
        }
    }
}
