package com.viceradio;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Stations {
    record Station(String id, String name, String genre) {}
    private final SharedPreferences prefs;
    final List<Station> catalog;

    Stations(Context context) {
        prefs = context.getSharedPreferences("stations", Context.MODE_PRIVATE);
        List<Station> all = new ArrayList<>();
        try (InputStream in = context.getAssets().open("stations.json");
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            for (int n; (n=in.read(buffer))!=-1;) out.write(buffer,0,n);
            JSONArray array = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8)).getJSONArray("stations");
            for (int i=0; i<array.length(); i++) {
                JSONObject row = array.getJSONObject(i);
                String id = row.getString("id");
                if (GtaMusic.station(id)==null) throw new IllegalStateException("Missing broadcast: " + id);
                all.add(new Station(id, row.getString("name"), row.getString("genre")));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Unable to read the station catalog", e);
        }
        catalog = Collections.unmodifiableList(all);
    }
    Station get(String id) {
        for (Station station : catalog) if (station.id().equals(id)) return station;
        return null;
    }
    String savedStation() {
        String last = prefs.getString("lastStation", "flash-fm");
        return get(last)==null ? "flash-fm" : last;
    }
    void saveStation(String id) { prefs.edit().putString("lastStation", id).apply(); }
}
