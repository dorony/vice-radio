package com.viceradio;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

final class StationArt {
    private StationArt() {}
    static int accent(String id) {
        int[] shades={0xffff768d,0xff70e9cc,0xffffad63,0xffd4a1ff,0xff63dbfa,0xffff77bc};
        return shades[Math.floorMod(id.hashCode(),shades.length)];
    }
    private static String name(String stationId) {
        return "station_art_" + stationId.replace('-', '_');
    }
    static Uri uri(Context context,String stationId) {
        // Use a named Android resource URI: stable between builds and readable by the car host.
        return new Uri.Builder().scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
                .authority(context.getPackageName()).appendPath("drawable").appendPath(name(stationId)).build();
    }
    static int image(Context context,String stationId) {
        return context.getResources().getIdentifier(name(stationId),"drawable",context.getPackageName());
    }
}
