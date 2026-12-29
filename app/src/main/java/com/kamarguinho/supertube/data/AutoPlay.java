package com.kamarguinho.supertube.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reprodução automática como no YouTube: ao terminar, toca sempre o próximo do mesmo
 * gênero (a lista "A seguir" do YouTube), sem repetir o que acabou de tocar.
 * Também guarda as "ideias de busca" do último vídeo (canal, gênero, tags).
 */
public final class AutoPlay {

    private static final String PREFS = "autoplay";
    private static final Deque<String> RECENT = new ArrayDeque<>();

    private AutoPlay() {
    }

    public static boolean enabled(final Context c) {
        return prefs(c).getBoolean("on", true);
    }

    public static void setEnabled(final Context c, final boolean on) {
        prefs(c).edit().putBoolean("on", on).apply();
    }

    private static SharedPreferences prefs(final Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** É música? (categoria do YouTube). */
    public static boolean isMusic(final StreamInfo info) {
        final String cat = info.getCategory() == null ? ""
                : info.getCategory().toLowerCase(Locale.ROOT);
        return cat.startsWith("music") || cat.startsWith("músic") || cat.startsWith("musik");
    }

    /** Marca que este vídeo tocou (para não repetir na sequência). */
    public static synchronized void played(final Context c, final StreamInfo info) {
        RECENT.remove(info.getUrl());
        RECENT.addFirst(info.getUrl());
        while (RECENT.size() > 60) {
            RECENT.removeLast();
        }
        if (c != null) {
            saveIdeas(c, info);
        }
    }

    /**
     * O próximo da sequência: primeiro da lista "A seguir" do YouTube (mesmo gênero) que
     * não tocou há pouco, não é de canal escondido e não é Short.
     */
    public static synchronized String nextUrl(final StreamInfo info) {
        final boolean music = isMusic(info);
        StreamInfoItem fallback = null;
        for (final InfoItem item : info.getRelatedItems()) {
            if (!(item instanceof StreamInfoItem)) {
                continue;
            }
            final StreamInfoItem s = (StreamInfoItem) item;
            if (BlockedChannels.isBlocked(s) || Movies.isShort(s)) {
                continue;
            }
            if (fallback == null) {
                fallback = s;
            }
            if (RECENT.contains(s.getUrl())) {
                continue;
            }
            // Música: evita "mix"/compilações de horas, prefere faixas normais
            if (music && s.getDuration() > 15 * 60) {
                continue;
            }
            return s.getUrl();
        }
        return fallback == null ? null : fallback.getUrl();
    }

    // ---------- Ideias de busca do mesmo gênero ----------

    private static void saveIdeas(final Context c, final StreamInfo info) {
        final Set<String> ideas = new LinkedHashSet<>();
        final boolean music = isMusic(info);
        if (info.getUploaderName() != null && !info.getUploaderName().isEmpty()) {
            final String artist = info.getUploaderName().replace(" - Topic", "")
                    .replace("VEVO", "").trim();
            ideas.add(music ? artist + " músicas" : artist);
            if (music) {
                ideas.add("mix " + artist);
            }
        }
        final List<String> tags = info.getTags() == null ? new ArrayList<>() : info.getTags();
        for (final String t : tags) {
            final String tag = t.trim();
            if (tag.length() >= 3 && tag.length() <= 30 && !tag.startsWith("#")
                    && ideas.size() < 9) {
                ideas.add(tag.toLowerCase(Locale.ROOT));
            }
        }
        if (music && info.getCategory() != null) {
            ideas.add(com.kamarguinho.supertube.util.Lang.english() ? "similar music playlist"
                    : com.kamarguinho.supertube.util.Lang.spanish() ? "playlist música parecida "
                    + (tags.isEmpty() ? "" : tags.get(0))
                    : "playlist músicas parecidas " + (tags.isEmpty() ? "" : tags.get(0)));
        }
        final JSONArray a = new JSONArray();
        for (final String i : ideas) {
            a.put(i);
        }
        prefs(c).edit().putString("ideas", a.toString())
                .putString("ideas_from", info.getName()).apply();
    }

    /** Sugestões para a busca, a partir do último vídeo assistido. */
    public static List<String> ideas(final Context c) {
        final List<String> out = new ArrayList<>();
        try {
            final JSONArray a = new JSONArray(prefs(c).getString("ideas", "[]"));
            for (int i = 0; i < a.length() && out.size() < 10; i++) {
                out.add(a.getString(i));
            }
        } catch (final Exception ignored) {
            // nenhuma ideia ainda
        }
        return out;
    }
}
