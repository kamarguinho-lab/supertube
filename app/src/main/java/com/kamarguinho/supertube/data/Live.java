package com.kamarguinho.supertube.data;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ListExtractor;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.kiosk.KioskInfo;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * "Ao vivo": só o que está transmitindo AGORA (tipo LIVE_STREAM), separado por região.
 * Cada região busca os canais de notícia de lá e fica só com as transmissões ao vivo.
 */
public final class Live {

    public static final String QUERY = "__aovivo__";

    /** Região: {nome, buscas...}. */
    public static final String[][] REGIONS = {
            {"Brasil", "notícias ao vivo agora", "CNN Brasil ao vivo", "Jovem Pan News ao vivo",
                    "Record News ao vivo", "SBT News ao vivo", "GloboNews ao vivo",
                    "BandNews ao vivo", "jornal ao vivo hoje"},
            {"Estados Unidos", "live news now", "NBC News NOW live", "ABC News Live",
                    "CBS News 24/7 live", "LiveNOW from FOX", "CNN live", "breaking news live"},
            {"América Latina", "noticias en vivo", "CNN en Español en vivo", "NTN24 en vivo",
                    "noticias en vivo Argentina", "noticias en vivo México",
                    "noticias en vivo Colombia", "noticias en vivo Venezuela",
                    "noticias en vivo Chile", "noticias en vivo Perú",
                    "Noticias Telemundo en vivo", "Univision noticias en vivo"},
            {"Argentina", "noticias en vivo Argentina", "TN en vivo", "A24 en vivo",
                    "C5N en vivo", "LN+ en vivo", "Canal 26 en vivo"},
            {"México", "noticias en vivo México", "Milenio en vivo", "N+ en vivo",
                    "adn Noticias en vivo", "Imagen Noticias en vivo"},
            {"Venezuela", "noticias en vivo Venezuela", "VPItv en vivo", "EVTV en vivo",
                    "Venezuela en vivo hoy"},
            {"Colômbia", "noticias en vivo Colombia", "Noticias Caracol en vivo",
                    "Noticias RCN en vivo", "CityTv en vivo", "Canal 1 en vivo"},
            {"Chile", "noticias en vivo Chile", "T13 en vivo", "24 Horas en vivo",
                    "CHV Noticias en vivo", "Meganoticias en vivo"},
            {"Peru", "noticias en vivo Perú", "Canal N en vivo", "América TV en vivo",
                    "Latina Noticias en vivo", "Willax en vivo"},
            {"Irlanda", "Ireland live news", "RTÉ News live", "Irish news live",
                    "Virgin Media News live", "Sky News live"},
            {"Reino Unido", "Sky News live", "GB News live", "BBC News live",
                    "UK news live", "TalkTV live"},
            {"Portugal", "notícias em direto", "CNN Portugal em direto",
                    "SIC Notícias em direto", "RTP3 direto", "CMTV direto"},
            {"Espanha", "noticias en directo España", "RTVE 24h directo",
                    "Antena 3 Noticias directo", "laSexta directo", "El País directo"},
            {"Itália", "notizie in diretta", "Sky TG24 diretta", "Rai News 24 diretta",
                    "euronews in italiano diretta"},
            {"França", "info en direct", "franceinfo en direct", "BFMTV en direct",
                    "FRANCE 24 en direct"},
            {"Alemanha", "Nachrichten live", "WELT Nachrichten live", "tagesschau live",
                    "euronews deutsch live", "ntv live"},
            {"Mundo", "world news live", "Al Jazeera English live", "DW News live",
                    "FRANCE 24 English live", "Bloomberg live", "euronews live"},
    };

    private Live() {
    }

    public static String regionQuery(final String region) {
        return QUERY + ":" + region;
    }

    public static Pagers.Pager pagerFor(final String q) {
        if (q.startsWith(QUERY + ":")) {
            final String name = q.substring(QUERY.length() + 1);
            for (final String[] r : REGIONS) {
                if (r[0].equals(name)) {
                    final List<String> qs = new ArrayList<>();
                    for (int i = 1; i < r.length; i++) {
                        qs.add(r[i]);
                    }
                    return new LivePager(qs, false);
                }
            }
        }
        // Todos: o que o YouTube mostra ao vivo agora + notícias ao vivo do mundo todo
        final List<String> qs = new ArrayList<>();
        for (final String[] r : REGIONS) {
            qs.add(r[1]);
        }
        return new LivePager(qs, true);
    }

    static boolean isLive(final StreamInfoItem s) {
        return s.getStreamType() == StreamType.LIVE_STREAM
                || s.getStreamType() == StreamType.AUDIO_LIVE_STREAM;
    }

    /** Uma busca com as páginas dela. */
    private static final class Source {
        final String query;
        SearchQueryHandler handler;
        Page page;
        boolean started;
        int pages;

        Source(final String query) {
            this.query = query;
        }

        boolean done() {
            return started && (!Page.isValid(page) || pages >= 3);
        }
    }

    /** Vai alternando entre as buscas da região e fica só com o que está ao vivo. */
    static final class LivePager implements Pagers.Pager {
        private final List<Source> sources = new ArrayList<>();
        private final Set<String> seen = new HashSet<>();
        private boolean kiosk;
        private int round;

        LivePager(final List<String> queries, final boolean withKiosk) {
            for (final String q : queries) {
                sources.add(new Source(q));
            }
            kiosk = withKiosk;
        }

        @Override
        public synchronized List<StreamInfoItem> next() throws Exception {
            final List<StreamInfoItem> out = new ArrayList<>();
            final StreamingService yt = ServiceList.YouTube;
            if (kiosk) {
                kiosk = false;
                try {
                    final KioskInfo k = KioskInfo.getInfo(yt, yt.getKioskList()
                            .getListLinkHandlerFactoryByType("live").fromId("live").getUrl());
                    out.addAll(keep(k.getRelatedItems()));
                } catch (final Exception ignored) {
                    // segue só com as buscas
                }
            }
            // Junta de até 3 buscas por vez; continua até achar algo ou acabar tudo
            int used = 0;
            while (!sources.isEmpty() && (out.isEmpty() || used < 3)) {
                final Source s = sources.get(round % sources.size());
                round++;
                if (s.done()) {
                    sources.remove(s);
                    continue;
                }
                used++;
                try {
                    if (!s.started) {
                        s.started = true;
                        s.handler = yt.getSearchQHFactory().fromQuery(s.query,
                                Collections.singletonList("videos"), "");
                        final SearchInfo info = SearchInfo.getInfo(yt, s.handler);
                        s.page = info.getNextPage();
                        out.addAll(keep(info.getRelatedItems()));
                    } else {
                        final ListExtractor.InfoItemsPage<InfoItem> more =
                                SearchInfo.getMoreItems(yt, s.handler, s.page);
                        s.page = more.getNextPage();
                        out.addAll(keep(more.getItems()));
                    }
                    s.pages++;
                } catch (final Exception e) {
                    sources.remove(s);
                }
                if (used >= 12) {
                    break; // não fica buscando para sempre numa chamada só
                }
            }
            return out;
        }

        private List<StreamInfoItem> keep(final List<? extends InfoItem> items) {
            return Pagers.streams(items, seen, Live::isLive);
        }

        @Override
        public synchronized boolean hasMore() {
            return kiosk || !sources.isEmpty();
        }
    }
}
