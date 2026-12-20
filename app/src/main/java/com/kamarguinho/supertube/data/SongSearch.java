package com.kamarguinho.supertube.data;

import android.net.Uri;

import androidx.annotation.Nullable;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.search.SearchInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Música importada (ex.: do Spotify) guardada só como "artista - título".
 * Na hora de tocar, procura a música no YouTube e toca o resultado.
 */
public final class SongSearch {

    private static final String PREFIX = "https://supertube.app/song?q=";
    /** link da música -> link do YouTube encontrado (e o contrário). */
    private static final Map<String, String> FOUND = new ConcurrentHashMap<>();
    private static final Map<String, String> BACK = new ConcurrentHashMap<>();

    private SongSearch() {
    }

    public static String link(final String artist, final String title, final long seconds) {
        final String q = (artist == null || artist.isEmpty() ? "" : artist + " - ") + title;
        return PREFIX + Uri.encode(q) + "&d=" + seconds;
    }

    public static boolean isSong(@Nullable final String url) {
        return url != null && url.startsWith(PREFIX);
    }

    /** O link de música que virou este vídeo do YouTube (para a fila achar a posição). */
    @Nullable
    public static String songFor(final String youtubeUrl) {
        return BACK.get(youtubeUrl);
    }

    /** Procura a música no YouTube e devolve o link do vídeo. */
    public static String resolve(final String song) throws Exception {
        final String cached = FOUND.get(song);
        if (cached != null) {
            return cached;
        }
        final Uri u = Uri.parse(song);
        final String q = u.getQueryParameter("q");
        long seconds = 0;
        try {
            seconds = Long.parseLong(u.getQueryParameter("d"));
        } catch (final Exception ignored) {
            // sem duração
        }
        String found = search(q, "music_songs", seconds);
        if (found == null) {
            found = search(q, "videos", seconds);
        }
        if (found == null) {
            throw new IllegalStateException(
                    com.kamarguinho.supertube.util.Lang.t("Música não encontrada no YouTube: ") + q);
        }
        FOUND.put(song, found);
        BACK.put(found, song);
        return found;
    }

    @Nullable
    private static String search(final String q, final String filter, final long seconds)
            throws Exception {
        final StreamingService yt = ServiceList.YouTube;
        final SearchInfo info = SearchInfo.getInfo(yt, yt.getSearchQHFactory()
                .fromQuery(q, Collections.singletonList(filter), ""));
        StreamInfoItem first = null;
        for (final InfoItem i : info.getRelatedItems()) {
            if (!(i instanceof StreamInfoItem)) {
                continue;
            }
            final StreamInfoItem s = (StreamInfoItem) i;
            if (Movies.isShort(s)) {
                continue;
            }
            if (first == null) {
                first = s;
            }
            // Prefere a duração parecida com a original (evita ao vivo / versão longa)
            if (seconds <= 0 || s.getDuration() <= 0
                    || Math.abs(s.getDuration() - seconds) <= 20) {
                final String name = s.getName().toLowerCase(Locale.ROOT);
                if (!name.contains("cover") && !name.contains("karaok")) {
                    return s.getUrl();
                }
            }
        }
        return first == null ? null : first.getUrl();
    }
}
