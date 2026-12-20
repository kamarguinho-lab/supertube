package com.kamarguinho.supertube.data;

import android.content.Context;

import androidx.annotation.Nullable;

import com.kamarguinho.supertube.DownloaderImpl;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Request;
import okhttp3.Response;

/**
 * "Importar do Spotify": lê a lista de músicas de uma playlist ou álbum público do Spotify
 * (pela página pública de incorporação, sem login) e salva como playlist do SuperTube.
 * Cada música é procurada no YouTube só na hora de tocar.
 */
public final class SpotifyImport {

    private static final Pattern LINK = Pattern.compile(
            "(?:open\\.spotify\\.com/(?:intl-[a-z]+/)?|spotify:)(playlist|album)[/:]([A-Za-z0-9]{10,40})");
    private static final Pattern NEXT_DATA = Pattern.compile(
            "<script id=\"__NEXT_DATA__\" type=\"application/json\">(.*?)</script>",
            Pattern.DOTALL);

    private SpotifyImport() {
    }

    /** {tipo, id} do link do Spotify, ou null se não for um link de playlist/álbum. */
    @Nullable
    public static String[] parse(@Nullable final String text) {
        if (text == null) {
            return null;
        }
        final Matcher m = LINK.matcher(text);
        return m.find() ? new String[]{m.group(1), m.group(2)} : null;
    }

    /** Lê o Spotify e salva. Devolve a playlist criada. */
    public static Playlists.Playlist importLink(final Context c, final String text)
            throws Exception {
        final String[] p = parse(text);
        if (p == null) {
            throw new IllegalArgumentException(com.kamarguinho.supertube.util.Lang.t(
                    "Link inválido. Use o link de uma playlist ou álbum do Spotify."));
        }
        final Request req = new Request.Builder()
                .url("https://open.spotify.com/embed/" + p[0] + "/" + p[1])
                .header("User-Agent", DownloaderImpl.USER_AGENT)
                .build();
        final String html;
        try (Response r = DownloaderImpl.getInstance().getClient().newCall(req).execute()) {
            if (!r.isSuccessful() || r.body() == null) {
                throw new IllegalStateException("Spotify HTTP " + r.code());
            }
            html = r.body().string();
        }
        final Matcher m = NEXT_DATA.matcher(html);
        if (!m.find()) {
            throw new IllegalStateException(com.kamarguinho.supertube.util.Lang.t(
                    "Não consegui ler essa playlist do Spotify (ela é pública?)."));
        }
        final JSONObject entity = new JSONObject(m.group(1)).getJSONObject("props")
                .getJSONObject("pageProps").getJSONObject("state").getJSONObject("data")
                .getJSONObject("entity");
        String name = entity.optString("name", entity.optString("title", "Spotify"));
        String cover = null;
        final JSONObject art = entity.optJSONObject("coverArt");
        if (art != null && art.optJSONArray("sources") != null
                && art.getJSONArray("sources").length() > 0) {
            cover = art.getJSONArray("sources").getJSONObject(0).optString("url", null);
        }
        final JSONArray tracks = entity.optJSONArray("trackList");
        if (tracks == null || tracks.length() == 0) {
            throw new IllegalStateException(com.kamarguinho.supertube.util.Lang.t(
                    "Essa playlist do Spotify está vazia."));
        }
        final List<Favorites.Video> videos = new ArrayList<>();
        for (int i = 0; i < tracks.length(); i++) {
            final JSONObject t = tracks.getJSONObject(i);
            final String title = t.optString("title", "").trim();
            if (title.isEmpty()) {
                continue;
            }
            final String artists = t.optString("subtitle", "").replace('\u00a0', ' ').trim();
            final String mainArtist = artists.contains(",")
                    ? artists.substring(0, artists.indexOf(',')).trim() : artists;
            final long seconds = t.optLong("duration", 0) / 1000;
            videos.add(new Favorites.Video(0, SongSearch.link(mainArtist, title, seconds),
                    title, artists, cover));
        }
        return new Playlists(c).importVideos(name, videos);
    }
}
