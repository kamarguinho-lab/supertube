package com.kamarguinho.supertube.data;

import android.content.Context;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * "Para você": a tela inicial monta vídeos novos a partir do que já foi assistido.
 * A cada vez que o app abre, sorteia outros vídeos do histórico como ponto de partida,
 * então a tela inicial muda sempre. Vídeos já vistos não aparecem.
 */
public final class ForYou {

    public static final String QUERY = "__para_voce__";

    private static Context app;

    private ForYou() {
    }

    public static void init(final Context context) {
        app = context.getApplicationContext();
    }

    public static Pagers.Pager pager() {
        final List<History.Entry> hist = app == null ? new ArrayList<>()
                : History.all(app);
        hist.sort((a, b) -> Long.compare(b.watchedAt, a.watchedAt)); // mais recentes primeiro
        if (hist.isEmpty()) {
            return new Pagers.TrendingPager(); // ainda sem histórico: Em alta
        }
        return new Pager(hist);
    }

    static final class Pager implements Pagers.Pager {
        private final Deque<String> seeds = new ArrayDeque<>();
        private final Set<String> seen = new HashSet<>();
        private final Set<String> used = new HashSet<>();
        private final Pagers.Pager trending = new Pagers.TrendingPager();
        private int batches = 0;

        Pager(final List<History.Entry> hist) {
            for (final History.Entry e : hist) {
                seen.add(e.url); // não repetir o que já foi visto
            }
            // Mais peso para o que foi visto recentemente, mas sorteado a cada abertura
            final List<String> recent = new ArrayList<>();
            final List<String> older = new ArrayList<>();
            for (int i = 0; i < hist.size(); i++) {
                (i < 25 ? recent : older).add(hist.get(i).url);
            }
            Collections.shuffle(recent);
            Collections.shuffle(older);
            seeds.addAll(recent);
            seeds.addAll(older.subList(0, Math.min(25, older.size())));
        }

        @Override
        public synchronized List<StreamInfoItem> next() throws Exception {
            batches++;
            final List<StreamInfoItem> out = new ArrayList<>();
            Exception last = null;
            // Junta os relacionados de 2 vídeos do histórico por vez, embaralhados
            for (int got = 0, tries = 0; got < 2 && tries < 5 && !seeds.isEmpty(); tries++) {
                final String seed = seeds.pollFirst();
                if (!used.add(seed)) {
                    continue;
                }
                try {
                    final StreamInfo info = StreamInfo.getInfo(NewPipe.getServiceByUrl(seed),
                            seed);
                    final List<StreamInfoItem> items =
                            Pagers.streams(info.getRelatedItems(), seen, null);
                    // Alguns viram sementes no fim da fila (a lista não acaba)
                    for (int i = 0; i < items.size(); i += 3) {
                        seeds.addLast(items.get(i).getUrl());
                    }
                    out.addAll(items);
                    got++;
                } catch (final Exception e) {
                    last = e;
                }
            }
            // A cada 3 levas, mistura um pouco do Em alta para variar
            if (batches % 3 == 0 && trending.hasMore()) {
                try {
                    for (final StreamInfoItem i : trending.next()) {
                        if (seen.add(i.getUrl()) && !BlockedChannels.isBlocked(i)) {
                            out.add(i);
                        }
                    }
                } catch (final Exception ignored) {
                    // sem Em alta desta vez
                }
            }
            if (out.isEmpty() && last != null && seeds.isEmpty()) {
                throw last;
            }
            Collections.shuffle(out);
            return out;
        }

        @Override
        public synchronized boolean hasMore() {
            return !seeds.isEmpty();
        }
    }
}
