package com.viceradio;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.database.Cursor;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.util.*;

final class Stations {
    record Station(String id, String name, String genre, boolean demo, String asset, long duration, String source) {}
    record Clip(Uri uri, String label, long duration) {}
    private final Context ctx;
    private final SharedPreferences prefs;
    private final File dir;
    final List<Station> catalog;

    Stations(Context context) {
        ctx = context.getApplicationContext();
        prefs = ctx.getSharedPreferences("stations", Context.MODE_PRIVATE);
        dir = new File(ctx.getFilesDir(), "programs");
        List<Station> all = new ArrayList<>();
        try (InputStream stream = ctx.getAssets().open("stations.json")) {
            JSONArray array = new JSONObject(new String(read(stream), java.nio.charset.StandardCharsets.UTF_8)).getJSONArray("stations");
            for (int i = 0; i < array.length(); i++) {
                JSONObject row = array.getJSONObject(i);
                all.add(new Station(row.getString("id"), row.getString("name"), row.getString("genre"),
                    row.optBoolean("demo"), row.optString("asset"), row.optLong("durationMs"), row.optString("source")));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Unable to read the station catalog", e);
        }
        catalog = Collections.unmodifiableList(all);
    }
    private static byte[] read(InputStream in) throws IOException { ByteArrayOutputStream out=new ByteArrayOutputStream(); byte[] b=new byte[8192]; for(int n;(n=in.read(b))!=-1;) out.write(b,0,n); return out.toByteArray(); }
    Station get(String id) { for (Station s : catalog) if (s.id().equals(id)) return s; return null; }
    String savedStation() { return prefs.getString("lastStation", "demo-neon-drive"); }
    void saveStation(String id) { prefs.edit().putString("lastStation", id).apply(); }
    private JSONArray records(String id) {
        try { return new JSONArray(prefs.getString("program:" + id, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }
    List<Clip> clips(Station s) {
        List<Clip> local = localClips(s);
        if (!local.isEmpty() || s == null) return local;
        var station = GtaMusic.station(s.id());
        return station == null ? Collections.emptyList()
                : Collections.singletonList(new Clip(station.uri(), "GTA Music · fan broadcast", station.durationMs()));
    }
    List<Clip> localClips(Station s) {
        if (s == null) return Collections.emptyList();
        if (s.demo()) return Collections.singletonList(new Clip(Uri.parse("asset:///" + s.asset()), "Original demo • " + s.name(), s.duration()));
        JSONArray a = records(s.id());
        List<Clip> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject row = a.optJSONObject(i);
            if (row == null) continue;
            String name = row.optString("file");
            if (!name.matches("[a-f0-9-]{36}\\.audio")) continue;
            File f = new File(dir, name);
            long duration = row.optLong("ms");
            if (f.isFile() && duration > 0) out.add(new Clip(Uri.fromFile(f), row.optString("title","Recording"),duration));
        }
        return Collections.unmodifiableList(out);
    }
    List<Station> playable() { List<Station> p=new ArrayList<>(); for(Station s:catalog) if(!clips(s).isEmpty()) p.add(s); return p; }

    void replace(Station station, List<Uri> input) throws Exception {
        if (station == null || station.demo() || input.isEmpty() || input.size() > 100) throw new IOException("Choose between 1 and 100 audio files.");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Storage is unavailable.");
        List<File> staged = new ArrayList<>();
        JSONArray old = records(station.id());
        JSONArray replacement = new JSONArray();
        long bytes = 0;
        try {
            for (Uri uri : input) {
                if (!"content".equals(uri.getScheme())) throw new IOException("Choose an audio document.");
                File f = new File(dir, UUID.randomUUID() + ".audio");
                staged.add(f);
                try (InputStream in = ctx.getContentResolver().openInputStream(uri); FileOutputStream out = new FileOutputStream(f)) {
                    if (in == null) throw new IOException("Could not open " + label(uri));
                    byte[] buffer = new byte[64 * 1024];
                    for (int n; (n = in.read(buffer)) != -1;) {
                        bytes += n;
                        if (bytes > 2_000_000_000L) throw new IOException("A program cannot exceed 2 GB.");
                        out.write(buffer,0,n);
                    }
                }
                long duration = duration(f);
                if (duration <= 0) throw new IOException("Couldn't read an audio track in " + label(uri));
                replacement.put(new JSONObject().put("file",f.getName()).put("title",label(uri)).put("ms",duration));
            }
            if (!prefs.edit().putString("program:" + station.id(), replacement.toString()).commit())
                throw new IOException("Couldn't save the program.");
        } catch (Exception ex) {
            for (File f : staged) f.delete();
            throw ex;
        }
        cleanup(old);
    }
    void clear(Station station) throws IOException {
        if (station == null || station.demo()) return;
        JSONArray old = records(station.id());
        if (!prefs.edit().remove("program:" + station.id()).commit()) throw new IOException("Couldn't save the change.");
        cleanup(old);
    }
    private void cleanup(JSONArray rows) {
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            String file = row == null ? "" : row.optString("file");
            if (file.matches("[a-f0-9-]{36}\\.audio")) new File(dir, file).delete();
        }
    }
    private String label(Uri uri) {
        try (Cursor cursor=ctx.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
            if (cursor != null && cursor.moveToFirst() && cursor.getString(0) != null) {
                String title = cursor.getString(0).replaceAll("\\p{Cntrl}", "").trim();
                return title.substring(0, Math.min(100, title.length()));
            }
        } catch (RuntimeException ignored) {}
        return "Recording";
    }
    private static long duration(File f) throws IOException {
        MediaExtractor ex = new MediaExtractor();
        try {
            ex.setDataSource(f.getAbsolutePath());
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat fmt = ex.getTrackFormat(i);
                String mime = fmt.getString(MediaFormat.KEY_MIME);
                // Reject DRM instead of trying to unwrap it.
                if (mime != null && mime.startsWith("audio/") && fmt.containsKey(MediaFormat.KEY_DURATION)
                        && ex.getDrmInitData() == null) return fmt.getLong(MediaFormat.KEY_DURATION) / 1000;
            }
            return 0;
        } finally { ex.release(); }
    }
}
