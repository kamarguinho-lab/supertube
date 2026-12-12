package com.kamarguinho.supertube.download;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Lista dos arquivos baixados pelo app (para tocar de novo, mesmo sem internet). */
public final class DownloadedStore {

    private static final String PREFS = "downloads";
    private static final String KEY = "items";

    public static final class Item {
        public final String title;
        public final String channel;
        public final String uri;
        public final String mime;
        public final String thumb;
        public final String kind;
        public final long time;

        Item(final String title, final String channel, final String uri, final String mime,
             final String thumb, final String kind, final long time) {
            this.title = title == null ? "" : title;
            this.channel = channel == null ? "" : channel;
            this.uri = uri;
            this.mime = mime == null ? "" : mime;
            this.thumb = thumb;
            this.kind = kind == null ? "" : kind;
            this.time = time;
        }

        public boolean isAudio() {
            return mime.startsWith("audio/");
        }
    }

    private DownloadedStore() {
    }

    private static SharedPreferences prefs(final Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized List<Item> list(final Context c) {
        final List<Item> out = new ArrayList<>();
        try {
            final JSONArray a = new JSONArray(prefs(c).getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) {
                final JSONObject o = a.getJSONObject(i);
                out.add(new Item(o.optString("title"), o.optString("channel"),
                        o.optString("uri"), o.optString("mime"), o.optString("thumb", null),
                        o.optString("kind"), o.optLong("time")));
            }
        } catch (final Exception ignored) {
            // lista vazia
        }
        return out;
    }

    public static synchronized void add(final Context c, final String title, final String channel,
                                        final Uri uri, final String mime, final String thumb,
                                        final String kind) {
        final List<Item> l = list(c);
        l.add(0, new Item(title, channel, uri.toString(), mime, thumb, kind,
                System.currentTimeMillis()));
        save(c, l);
    }

    public static synchronized void remove(final Context c, final Item item) {
        final List<Item> l = list(c);
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).uri.equals(item.uri)) {
                l.remove(i);
                break;
            }
        }
        save(c, l);
    }

    private static void save(final Context c, final List<Item> l) {
        final JSONArray a = new JSONArray();
        try {
            for (final Item i : l) {
                a.put(new JSONObject().put("title", i.title).put("channel", i.channel)
                        .put("uri", i.uri).put("mime", i.mime).put("thumb", i.thumb)
                        .put("kind", i.kind).put("time", i.time));
            }
        } catch (final Exception ignored) {
            // nada
        }
        prefs(c).edit().putString(KEY, a.toString()).apply();
    }

    /** O arquivo ainda existe no aparelho? */
    public static boolean exists(final Context c, final Item item) {
        try (android.os.ParcelFileDescriptor fd = c.getContentResolver()
                .openFileDescriptor(Uri.parse(item.uri), "r")) {
            return fd != null;
        } catch (final Exception e) {
            return false;
        }
    }
}
