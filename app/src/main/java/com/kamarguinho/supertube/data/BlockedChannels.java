package com.kamarguinho.supertube.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Canais que não devem aparecer em nenhuma lista do app (busca, em alta, relacionados...). */
public final class BlockedChannels {

    static final String PREFS = "blocked";
    private static final String KEY = "channels";

    public static final class Channel {
        public final String name;
        public final String url;

        Channel(final String name, final String url) {
            this.name = name == null ? "" : name;
            this.url = url == null ? "" : url;
        }
    }

    private static volatile Set<String> urls;
    private static volatile Set<String> names;
    private static Context app;

    private BlockedChannels() {
    }

    /** Chamado uma vez ao abrir o app. */
    public static void init(final Context context) {
        app = context.getApplicationContext();
        reload();
    }

    private static SharedPreferences prefs() {
        return app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized List<Channel> list() {
        final List<Channel> out = new ArrayList<>();
        if (app == null) {
            return out;
        }
        try {
            final JSONArray a = new JSONArray(prefs().getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) {
                final JSONObject o = a.getJSONObject(i);
                out.add(new Channel(o.optString("name"), o.optString("url")));
            }
        } catch (final Exception ignored) {
            // lista vazia
        }
        return out;
    }

    public static synchronized void block(final String name, final String url) {
        if (isBlocked(name, url)) {
            return;
        }
        final List<Channel> l = list();
        l.add(new Channel(name, url));
        save(l);
    }

    public static synchronized void unblock(final Channel c) {
        final List<Channel> l = list();
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).url.equals(c.url) && l.get(i).name.equals(c.name)) {
                l.remove(i);
                break;
            }
        }
        save(l);
    }

    private static void save(final List<Channel> l) {
        final JSONArray a = new JSONArray();
        try {
            for (final Channel c : l) {
                a.put(new JSONObject().put("name", c.name).put("url", c.url));
            }
        } catch (final Exception ignored) {
            // nada
        }
        prefs().edit().putString(KEY, a.toString()).apply();
        reload();
    }

    /** Relê depois de restaurar um backup. */
    public static synchronized void reload() {
        final Set<String> u = new HashSet<>();
        final Set<String> n = new HashSet<>();
        for (final Channel c : list()) {
            if (!c.url.isEmpty()) {
                u.add(norm(c.url));
            }
            if (!c.name.isEmpty()) {
                n.add(c.name.trim().toLowerCase(Locale.ROOT));
            }
        }
        urls = u;
        names = n;
    }

    private static String norm(final String url) {
        String s = url.trim().toLowerCase(Locale.ROOT);
        s = s.replace("://m.youtube.com", "://www.youtube.com")
                .replace("://youtube.com", "://www.youtube.com");
        while (s.endsWith("/")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    public static boolean isBlocked(final String name, final String url) {
        final Set<String> u = urls;
        final Set<String> n = names;
        if (u == null || n == null) {
            return false;
        }
        if (url != null && !url.isEmpty() && u.contains(norm(url))) {
            return true;
        }
        return name != null && !name.isEmpty()
                && n.contains(name.trim().toLowerCase(Locale.ROOT));
    }

    public static boolean isBlocked(final InfoItem item) {
        if (Kids.isBlocked(item)) {
            return true; // infantil bloqueado pelo YouTube: não toca, então nem mostra
        }
        if (item instanceof StreamInfoItem) {
            final StreamInfoItem s = (StreamInfoItem) item;
            return isBlocked(s.getUploaderName(), s.getUploaderUrl());
        }
        if (item instanceof ChannelInfoItem) {
            return isBlocked(item.getName(), item.getUrl());
        }
        return false;
    }

    public static boolean isEmpty() {
        final Set<String> u = urls;
        return u == null || (u.isEmpty() && names.isEmpty());
    }
}
