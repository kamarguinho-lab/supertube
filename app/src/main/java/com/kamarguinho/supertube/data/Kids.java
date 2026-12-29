package com.kamarguinho.supertube.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Conteúdo infantil.
 *
 * 1) Esconde de todas as listas os vídeos "feitos para crianças" que o YouTube bloqueia
 *    para apps como o SuperTube (não tocam): canais infantis conhecidos, títulos típicos
 *    (cantigas, nursery rhymes...) e, aprendendo sozinho, qualquer vídeo que der o erro
 *    "não disponível" (e o canal dele).
 * 2) Área "Infantil" com o que funciona para criança: jogos (Minecraft, Roblox), LEGO,
 *    desenhar, slime, animais, ciência, mágica...
 */
public final class Kids {

    public static final String QUERY = "__infantil__";

    /** Canais infantis cujos vídeos o YouTube bloqueia (comparação por trecho do nome). */
    private static final String[] BLOCKED_CHANNELS = {
            "cocomelon", "pinkfong", "baby shark", "little baby bum", "super simple songs",
            "peppa pig", "blippi", "mundo bita", "galinha pintadinha", "bob zoom",
            "luccas toon", "chuchu tv", "dave and ava", "kids diana show", "vlad and niki",
            "like nastya", "babybus", "lellobee", "moonbug", "bluey", "paw patrol",
            "little angel", "hey bear", "ms rachel", "mother goose club", "bebefinn",
            "hogi", "heykids", "toy pudding", "patati patatá", "palavra cantada",
            "3 palavrinhas", "bento e totó", "o reino infantil", "baby einstein",
            "nursery rhymes", "kids tv", "babytv", "baby tv",
    };

    /** Palavras de título típicas de vídeo para bebês/crianças pequenas (bloqueados). */
    private static final String[] BLOCKED_TITLES = {
            "nursery rhyme", "kids song", "songs for kids", "for toddlers", "for babies",
            "baby song", "canção infantil", "canções infantis", "música infantil",
            "musica infantil", "músicas infantis", "musicas infantis", "cantiga",
            "para bebês", "para bebes", "desenho infantil", "learn colors", "abc song",
    };

    /** Áreas da categoria Infantil (nome, busca em português, busca em inglês). */
    public static final String[][] GENRES = {
            {"Minecraft", "minecraft aphmau", "minecraft aphmau", "minecraft en español"},
            {"Roblox", "roblox gameplay português", "roblox gameplay funny", "roblox en español divertido"},
            {"Jogos", "gameplay jogo divertido", "fun game gameplay", "juegos divertidos gameplay español"},
            {"LEGO", "lego construção", "lego speed build", "lego construcción"},
            {"Desenhar", "como desenhar fácil", "how to draw easy", "cómo dibujar fácil"},
            {"Slime e DIY", "slime diy fácil", "slime diy", "slime fácil manualidades"},
            {"Animais", "animais fofos engraçados", "funny cute animals", "animales graciosos tiernos"},
            {"Ciência", "experimentos de ciência fáceis", "easy science experiments", "experimentos de ciencia fáciles"},
            {"Mágica", "truques de mágica fáceis", "easy magic tricks", "trucos de magia fáciles"},
            {"Curiosidades", "curiosidades incríveis", "amazing facts", "curiosidades increíbles"},
    };

    private static Context app;
    private static Set<String> unplayable = new HashSet<>();
    private static Set<String> learnedChannels = new HashSet<>();

    private Kids() {
    }

    public static synchronized void init(final Context c) {
        app = c.getApplicationContext();
        final SharedPreferences p = prefs();
        unplayable = new HashSet<>(p.getStringSet("unplayable", new HashSet<>()));
        learnedChannels = new HashSet<>(p.getStringSet("channels", new HashSet<>()));
    }

    private static SharedPreferences prefs() {
        return app.getSharedPreferences("kids_blocked", Context.MODE_PRIVATE);
    }

    /** O vídeo deu "não disponível" (bloqueio infantil): não mostrar mais. */
    public static synchronized void markUnplayable(final String url, final Throwable error) {
        if (app == null || url == null || error == null) {
            return;
        }
        final String msg = String.valueOf(error.getMessage()).toLowerCase(Locale.ROOT);
        final boolean kidsBlock = error.getClass().getSimpleName().contains("ContentNotAvailable")
                || msg.contains("unplayable") || msg.contains("not available");
        if (!kidsBlock) {
            return;
        }
        unplayable.add(Favorites.key(url));
        prefs().edit().putStringSet("unplayable", new HashSet<>(unplayable)).apply();
    }

    public static synchronized boolean isBlocked(final InfoItem item) {
        if (!(item instanceof StreamInfoItem)) {
            return false;
        }
        final StreamInfoItem s = (StreamInfoItem) item;
        final String channel = s.getUploaderName() == null ? ""
                : s.getUploaderName().toLowerCase(Locale.ROOT);
        final String channelUrl = s.getUploaderUrl() == null ? "" : s.getUploaderUrl();
        if (unplayable.contains(Favorites.key(s.getUrl()))) {
            // Aprende: o canal desse vídeo também é infantil bloqueado
            if (!channelUrl.isEmpty() && app != null && learnedChannels.add(channelUrl)) {
                prefs().edit().putStringSet("channels", new HashSet<>(learnedChannels)).apply();
            }
            return true;
        }
        if (!channelUrl.isEmpty() && learnedChannels.contains(channelUrl)) {
            return true;
        }
        for (final String c : BLOCKED_CHANNELS) {
            if (channel.contains(c)) {
                return true;
            }
        }
        final String title = s.getName() == null ? "" : s.getName().toLowerCase(Locale.ROOT);
        for (final String t : BLOCKED_TITLES) {
            if (title.contains(t)) {
                return true;
            }
        }
        return false;
    }

    public static String genreQuery(final String genre) {
        return QUERY + ":" + genre;
    }

    private static String searchFor(final String[] g) {
        if (com.kamarguinho.supertube.util.Lang.spanish() && g.length > 3) {
            return g[3];
        }
        return com.kamarguinho.supertube.util.Lang.english() ? g[2] : g[1];
    }

    public static Pagers.Pager pagerFor(final String q) {
        if (q.startsWith(QUERY + ":")) {
            final String name = q.substring(QUERY.length() + 1);
            for (final String[] g : GENRES) {
                if (g[0].equals(name)) {
                    return new Pagers.SearchPager(searchFor(g));
                }
            }
        }
        return new MixPager();
    }

    /** "Todos": mistura um pouco de cada área, embaralhado, sem fim. */
    static final class MixPager implements Pagers.Pager {
        private final List<Pagers.Pager> pagers = new ArrayList<>();
        private int round = 0;

        MixPager() {
            final List<String[]> gs = new ArrayList<>();
            Collections.addAll(gs, GENRES);
            Collections.shuffle(gs);
            for (final String[] g : gs) {
                pagers.add(new Pagers.SearchPager(searchFor(g)));
            }
        }

        @Override
        public synchronized List<StreamInfoItem> next() throws Exception {
            final List<StreamInfoItem> out = new ArrayList<>();
            // Pega de 3 áreas por vez
            for (int n = 0; n < 3 && !pagers.isEmpty(); n++) {
                final Pagers.Pager p = pagers.get(round % pagers.size());
                round++;
                if (!p.hasMore()) {
                    pagers.remove(p);
                    continue;
                }
                try {
                    out.addAll(p.next());
                } catch (final Exception ignored) {
                    pagers.remove(p);
                }
            }
            Collections.shuffle(out);
            return out;
        }

        @Override
        public synchronized boolean hasMore() {
            return !pagers.isEmpty();
        }
    }
}
