package com.viceradio;

import android.app.Application;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.util.function.Predicate;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class)
public class RadioScreenTest {
    @Test public void phoneShowsTheTunerAndAllStationsWithNoSourceControls() {
        try (var screen=Robolectric.buildActivity(MainActivity.class).create()) {
            var a=screen.get();
            View decor=a.getWindow().getDecorView();
            assertNotNull(find(decor,v->v instanceof DialMeter));
            assertNotNull(find(decor,v->v instanceof TextView t && "GTA VI stations".contentEquals(t.getText())));
            for(var station:new Stations(a).catalog)
                assertNotNull(find(decor,v->("Tune to "+station.name()).equals(v.getContentDescription())));
            assertNull(find(decor,v->v instanceof TextView t && (
                    t.getText().toString().toLowerCase(java.util.Locale.ROOT).contains("sources")
                    || t.getText().toString().toLowerCase(java.util.Locale.ROOT).contains("demo"))));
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
