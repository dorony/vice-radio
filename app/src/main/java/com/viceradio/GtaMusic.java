package com.viceradio;

import android.net.Uri;
import java.util.Map;

/** Public, seekable station recordings served by the GTA Music fan player.
 *  No recordings are included with Vice Radio; this external source can change. */
final class GtaMusic {
    private static final String AUDIO = "https://audio.gtamusic.fun/stations/";
    static final String PAGE = "https://gtamusic.fun/gta-6-radio-stations/";
    record Broadcast(String fileId, long durationMs) {
        Uri uri() { return Uri.parse(AUDIO + fileId + ".m4a"); }
    }
    private static final Map<String, Broadcast> STATIONS = Map.ofEntries(
        Map.entry("afrobank-fm", new Broadcast("7vuW7yNLUnQ", 8402000L)),
        Map.entry("back-country-radio", new Broadcast("zraN7Fv0GJM", 4984000L)),
        Map.entry("circoloco-records-radio", new Broadcast("FOAnBR8LugM", 6478000L)),
        Map.entry("cocoteo-fm", new Broadcast("FD186kT3-H4", 6205000L)),
        Map.entry("dirty-south-classics", new Broadcast("6x0mbfqxkJU", 10075000L)),
        Map.entry("emotion-98-3", new Broadcast("lRnmUTFZMBg", 10126000L)),
        Map.entry("flash-fm", new Broadcast("p331__yVXW0", 19645000L)),
        Map.entry("gloriana-blues-radio", new Broadcast("9Rxk96-0pFM", 4834000L)),
        Map.entry("honey-fm", new Broadcast("W_e5eUNgIqE", 19777000L)),
        Map.entry("kaleidoscope-fm", new Broadcast("vSgT06Fwrb4", 5265000L)),
        Map.entry("leonida-jazz-radio", new Broadcast("13V3vbCH4cw", 10784000L)),
        Map.entry("radio-la-ola", new Broadcast("GqLYAUj9Gco", 7852000L)),
        Map.entry("radio-on-u", new Broadcast("HCpVk2SHjTs", 3005000L)),
        Map.entry("stockyard-fm", new Broadcast("kyaZvQSUF4k", 9492000L)),
        Map.entry("symphony-fm", new Broadcast("adG_RoLgOfo", 8230000L)),
        Map.entry("the-chamber-106-6", new Broadcast("fqMm_h9VKPc", 6641000L)),
        Map.entry("the-vault-radio", new Broadcast("GHQk-Ju5mME", 5015000L)),
        Map.entry("vice-city-rap-radio", new Broadcast("LxdLqlBJIV0", 16107000L)),
        Map.entry("vice-city-fm", new Broadcast("ZF_ae0Nyb5A", 22136000L)),
        Map.entry("v-rock", new Broadcast("-RwK09PE-lw", 19235000L)),
        Map.entry("worldwide-fm", new Broadcast("5EEEOXYH4f4", 7232000L)),
        Map.entry("the-wipe", new Broadcast("ur_PsGA1D4U", 12019000L)),
        Map.entry("wktt", new Broadcast("Yo0JCZsmN4E", 6306000L))
    );
    private GtaMusic() {}
    static Broadcast station(String id) { return STATIONS.get(id); }
    static boolean isOnline(Uri uri) {
        return "https".equals(uri.getScheme()) && "audio.gtamusic.fun".equals(uri.getHost());
    }
    static BroadcastClock.Cue cue(long nowMs, long durationMs) {
        return new BroadcastClock.Cue(0, Math.floorMod(nowMs, durationMs));
    }
}
