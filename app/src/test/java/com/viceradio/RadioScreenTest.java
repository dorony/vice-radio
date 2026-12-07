package com.viceradio;

import android.app.AlertDialog;
import android.app.Application;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import java.util.function.Predicate;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class)
public class RadioScreenTest {
    @Test public void flashPresetKeepsSpotifyAvailableAlongsideNativeStreaming() {
        try (var screen=Robolectric.buildActivity(MainActivity.class).create()) {
            MainActivity a=screen.get();
            View decor=a.getWindow().getDecorView();
            assertNotNull(find(decor,v->v instanceof DialMeter));
            assertNotNull(find(decor,v->v instanceof TextView t && t.getText().toString().equals("Get the GTA VI music")));
            View flash=find(decor,v->v.getContentDescription()!=null && "Sources for Flash FM".contentEquals(v.getContentDescription()));
            assertNotNull(flash);
            assertTrue(flash.performClick());
            AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
            assertEquals("Songs on Spotify · fan playlist",dialog.getListView().getAdapter().getItem(0).toString());
            assertTrue(dialog.getListView().performItemClick(null,0,0));
            Intent launched=shadowOf(a).getNextStartedActivity();
            assertEquals(Intent.ACTION_VIEW, launched.getAction());
            assertEquals("https://open.spotify.com/playlist/3J1n6fbbYtCROOeZmGDSJD", launched.getDataString());
        }
    }

    @Test public void allMusicCatalogEntriesHavePublicPlaylistLinksButTalkAndDemosDoNot() {
        try (var screen=Robolectric.buildActivity(MainActivity.class).create()) {
            var all=new Stations(screen.get()).catalog;
            assertEquals(21,MusicLinks.PLAYLISTS.size());
            for(var s:all) {
                if(s.demo() || s.genre().equals("Talk radio")) assertNull(MusicLinks.playlist(s.id()));
                else assertTrue(MusicLinks.playlist(s.id()).matches("https://open\\.spotify\\.com/playlist/[A-Za-z0-9]{22}"));
            }
        }
    }

    private View find(View view, Predicate<View> want) {
        if(view.getContentDescription()!=null && want.test(view)) return view;
        if(view.getContentDescription()==null && !(view instanceof android.widget.Button)
                && (view instanceof TextView || view instanceof DialMeter) && want.test(view)) return view;
        if(view instanceof ViewGroup group) for(int i=0;i<group.getChildCount();i++) {
            View match=find(group.getChildAt(i),want);
            if(match!=null) return match;
        }
        return null;
    }
}
