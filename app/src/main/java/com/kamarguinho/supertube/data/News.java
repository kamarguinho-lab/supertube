package com.kamarguinho.supertube.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.kamarguinho.supertube.util.Lang;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ListExtractor;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Notícias organizadas: escolhe o país e o assunto (Principais, Futebol, Eleições,
 * Política...). Cada assunto é uma busca só de vídeos recentes daquele assunto, no idioma
 * do país, sem misturar com vídeos "relacionados" (era isso que trazia desenho no meio).
 */
public final class News {

    public static final String QUERY = "__noticias__";

    /** País: {nome, idioma, nome do país no idioma dele (vai na busca), código}. */
    public static final String[][] COUNTRIES = {
            {"Brasil", "pt", "Brasil", "BR"},
            {"Portugal", "pt", "Portugal", "PT"},
            {"Irlanda", "en", "Ireland", "IE"},
            {"Reino Unido", "en", "UK", "GB"},
            {"Estados Unidos", "en", "US", "US"},
            {"Canadá", "en", "Canadian", "CA"},
            {"Itália", "it", "Italia", "IT"},
            {"Espanha", "es", "España", "ES"},
            {"Argentina", "es", "Argentina", "AR"},
            {"México", "es", "México", "MX"},
            {"França", "fr", "France", "FR"},
            {"Alemanha", "de", "Deutschland", "DE"},
            {"Mundo", "", "", ""},
    };

    /** Assunto: {nome, pt, en, it, es, fr, de}. Vazio = principais notícias. */
    public static final String[][] TOPICS = {
            {"Principais", "", "", "", "", "", ""},
            {"Futebol", "futebol", "football", "calcio", "fútbol", "football", "Fußball"},
            {"Eleições", "eleições", "election", "elezioni", "elecciones", "élections",
                    "Wahl"},
            {"Política", "política", "politics", "politica", "política", "politique",
                    "Politik"},
            {"Economia", "economia", "economy", "economia", "economía", "économie",
                    "Wirtschaft"},
            {"Internacional", "internacional", "world", "esteri", "internacional",
                    "international", "Ausland"},
            {"Polícia", "polícia", "crime", "cronaca", "sucesos", "faits divers", "Polizei"},
            {"Esportes", "esportes", "sport", "sport", "deportes", "sport", "Sport"},
            {"Tecnologia", "tecnologia", "technology", "tecnologia", "tecnología",
                    "technologie", "Technik"},
            {"Saúde", "saúde", "health", "salute", "salud", "santé", "Gesundheit"},
            {"Ciência", "ciência", "science", "scienza", "ciencia", "science",
                    "Wissenschaft"},
            {"Famosos", "famosos", "celebrity", "spettacolo", "famosos", "people", "Promi"},
            {"Tempo", "previsão do tempo", "weather", "meteo", "tiempo", "météo", "Wetter"},
    };

    private static final String[] LANGS = {"pt", "en", "it", "es", "fr", "de"};

    /** Palavras que não são notícia (desenho, infantil, música, jogo...). */
    private static final String[] NOT_NEWS = {
            "desenho", "cartoon", "kids", "infantil", "para crianças", "música infantil",
            "nursery", "minecraft", "roblox", "gameplay", "lyric", "letra", "clipe oficial",
            "official video", "official music", "karaoke", "asmr", "unboxing",
    };

    private static SharedPreferences prefs;

    private News() {
    }

    public static void init(final Context ctx) {
        prefs = ctx.getSharedPreferences("news", Context.MODE_PRIVATE);
    }

    /** País salvo; na primeira vez, o país do aparelho (ou Brasil/Irlanda pelo idioma). */
    public static int country() {
        final String saved = prefs == null ? null : prefs.getString("country", null);
        if (saved != null) {
            for (int i = 0; i < COUNTRIES.length; i++) {
                if (COUNTRIES[i][0].equals(saved)) {
                    return i;
                }
            }
        }
        final String dev = android.content.res.Resources.getSystem().getConfiguration()
                .getLocales().get(0).getCountry();
        for (int i = 0; i < COUNTRIES.length; i++) {
            if (COUNTRIES[i][3].equalsIgnoreCase(dev)) {
                return i;
            }
        }
        return Lang.english() ? 2 : Lang.spanish() ? 7 : 0;
    }

    public static void setCountry(final int i) {
        if (prefs != null) {
            prefs.edit().putString("country", COUNTRIES[i][0]).apply();
        }
    }

    public static String countryName() {
        return Lang.t(COUNTRIES[country()][0]);
    }

    public static String topicQuery(final String topic) {
        return QUERY + ":" + topic;
    }

    /** Texto pesquisado no YouTube para o assunto, no idioma do país escolhido. */
    static String searchText(final String topicName) {
        final String[] c = COUNTRIES[country()];
        String lang = c[1];
        final boolean world = lang.isEmpty();
        if (world) {
            lang = Lang.code();
        }
        int li = 0;
        for (int i = 0; i < LANGS.length; i++) {
            if (LANGS[i].equals(lang)) {
                li = i;
            }
        }
        String topic = "";
        for (final String[] t : TOPICS) {
            if (t[0].equals(topicName)) {
                topic = t[1 + li];
            }
        }
        // Nos EUA e Canadá futebol é "soccer"
        if ("football".equals(topic) && ("US".equals(c[3]) || "CA".equals(c[3]))) {
            topic = "soccer";
        }
        // Irlanda: "Ireland football" traz programa americano; a liga irlandesa é certeira
        String place = world ? "" : c[2];
        if ("football".equals(topic) && "IE".equals(c[3])) {
            topic = "League of Ireland";
            place = "";
        }
        // "hoje" só nas principais; nos assuntos o filtro de data já garante que é recente
        final boolean top = topicName.equals(TOPICS[0][0]);
        if (world && topic.isEmpty()) {
            topic = Lang.english() ? "world" : Lang.spanish() ? "internacionales" : "mundo";
        }
        final String q;
        switch (lang) {
            case "en":
                q = place + " " + topic + " news" + (top ? " today" : "");
                break;
            case "it":
                q = "notizie " + topic + " " + place + (top ? " oggi" : "");
                break;
            case "es":
                q = "noticias " + topic + " " + place + (top ? " hoy" : "");
                break;
            case "fr":
                q = "actualités " + topic + " " + place + (top ? " aujourd'hui" : "");
                break;
            case "de":
                q = "Nachrichten " + topic + " " + place + (top ? " heute" : "");
                break;
            default:
                q = "notícias " + topic + " " + place + (top ? " hoje" : "");
                break;
        }
        return q.replaceAll("\\s+", " ").trim();
    }

    public static Pagers.Pager pagerFor(final String q) {
        String topic = TOPICS[0][0];
        if (q.startsWith(QUERY + ":")) {
            topic = q.substring(QUERY.length() + 1);
        }
        // Principais: até 7 dias. Assuntos (eleição, política...): até 30 dias
        return new NewsPager(searchText(topic), topic.equals(TOPICS[0][0]) ? 7 : 30);
    }

    /** É notícia de verdade? Recente, não é Short, não é desenho/música/jogo. */
    static boolean accept(final StreamInfoItem s, final int days) {
        if (s.isShortFormContent() || (s.getDuration() > 0 && s.getDuration() < 45)) {
            return false;
        }
        final String title = s.getName() == null ? "" : s.getName().toLowerCase(Locale.ROOT);
        for (final String w : NOT_NEWS) {
            if (title.contains(w)) {
                return false;
            }
        }
        try {
            if (s.getUploadDate() != null) {
                final OffsetDateTime d = s.getUploadDate().offsetDateTime();
                if (d.isBefore(OffsetDateTime.now().minusDays(days))) {
                    return false;
                }
            }
        } catch (final Exception ignored) {
            // sem data: deixa passar
        }
        return true;
    }

    /** Busca só de vídeos, filtrada; quando a busca acaba, acaba (sem "relacionados"). */
    static final class NewsPager implements Pagers.Pager {
        private final String query;
        private final int days;
        private final Set<String> seen = new HashSet<>();
        private SearchQueryHandler handler;
        private Page page;
        private boolean started;

        NewsPager(final String query, final int days) {
            this.query = query;
            this.days = days;
        }

        @Override
        public synchronized List<StreamInfoItem> next() throws Exception {
            final StreamingService yt = ServiceList.YouTube;
            if (!started) {
                started = true;
                handler = yt.getSearchQHFactory().fromQuery(query,
                        Collections.singletonList("videos"), "");
                final SearchInfo info = SearchInfo.getInfo(yt, handler);
                page = info.getNextPage();
                final List<StreamInfoItem> first = keep(info.getRelatedItems());
                if (!first.isEmpty()) {
                    return first;
                }
            }
            for (int tries = 0; tries < 3 && Page.isValid(page); tries++) {
                final ListExtractor.InfoItemsPage<InfoItem> more =
                        SearchInfo.getMoreItems(yt, handler, page);
                page = more.getNextPage();
                final List<StreamInfoItem> items = keep(more.getItems());
                if (!items.isEmpty()) {
                    return items;
                }
            }
            return new ArrayList<>();
        }

        private List<StreamInfoItem> keep(final List<? extends InfoItem> items) {
            return Pagers.streams(items, seen, s -> accept(s, days));
        }

        @Override
        public synchronized boolean hasMore() {
            return !started || Page.isValid(page);
        }
    }
}
