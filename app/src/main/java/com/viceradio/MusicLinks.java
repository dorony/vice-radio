package com.viceradio;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

final class MusicLinks {
    /** Public fan playlists, not feeds consumed by the app. No credentials or private URLs. */
    static final Map<String,String> PLAYLISTS;
    static {
        Map<String,String> ids=new HashMap<>();
        ids.put("afrobank-fm","7E29Ra12LHZluIs4M6r1av");
        ids.put("back-country-radio","1E47L4F73zJKRuoxYQpUW7");
        ids.put("circoloco-records-radio","7gyq2wn9TyJ7yxg8nZdWY6");
        ids.put("cocoteo-fm","6eE9hFoTclbYvPVBHbejoc");
        ids.put("dirty-south-classics","66Z4iOuVmFQsLMFDekumMI");
        ids.put("emotion-98-3","2IwrQ8J6j2qDVXfW7szNJu");
        ids.put("flash-fm","3J1n6fbbYtCROOeZmGDSJD");
        ids.put("gloriana-blues-radio","3c8M2Tjt3yFoQQiS9OFluB");
        ids.put("honey-fm","4aXfh0osOiyHO9mYZDUEBQ");
        ids.put("kaleidoscope-fm","7pYJFNzZztqnBCsUtyaCoX");
        ids.put("leonida-jazz-radio","0im7tm1s9EgWRqOeQvEEBW");
        ids.put("radio-la-ola","3Qa2i4jpfKXFAe7IT0zWNX");
        ids.put("radio-on-u","7sUkwsnvSF7nBgCvf5n2ct");
        ids.put("stockyard-fm","0ucRAshJq2766BsHYvetMx");
        ids.put("symphony-fm","2sOxEYpDn4y9auYX5qjjWA");
        ids.put("the-chamber-106-6","7wC4IEYj0jU4gfbcAuewaN");
        ids.put("the-vault-radio","25Y5XpcVkjCd8hWAWiJpCX");
        ids.put("vice-city-fm","1jCjKe9BoBiqWSPQDzVmIS");
        ids.put("vice-city-rap-radio","6lSAClu0E0l9xs7aa4MnOU");
        ids.put("v-rock","4nE24Jc5HWZ4FRsiPt9GQe");
        ids.put("worldwide-fm","4ApoK9x0gGBrzsRwYLdBUp");
        PLAYLISTS=Collections.unmodifiableMap(ids);
    }
    static String playlist(String id) {
        String key=PLAYLISTS.get(id);
        return key==null?null:"https://open.spotify.com/playlist/"+key;
    }
}
