package com.kamarguinho.supertube.player;

import android.net.Uri;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.exoplayer2.upstream.DataSource;
import com.google.android.exoplayer2.upstream.DataSpec;
import com.google.android.exoplayer2.upstream.HttpDataSource;
import com.google.android.exoplayer2.upstream.TransferListener;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.stream.Stream;
import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Mantém o vídeo rodando mesmo quando o YouTube recusa ou vence o link no meio
 * (ERROR_CODE_IO_BAD_HTTP_STATUS).
 *
 * - Assim que um vídeo começa, já busca em segundo plano um segundo jogo de links (reserva).
 * - Se um pedaço do vídeo falhar, troca na hora pelo link da reserva, do mesmo formato,
 *   e continua baixando dali. O player nem fica sabendo: o que já está carregado continua
 *   tocando, sem parar.
 * - Depois de usar a reserva, já prepara outra.
 */
public final class LinkRefresher {

    private static final long MIN_REFETCH_MS = 15_000;

    /** Um formato (itag) de um vídeo e o link que está valendo agora. */
    private static final class Entry {
        final String videoUrl;
        final int itag;
        volatile String current;

        Entry(final String videoUrl, final int itag, final String current) {
            this.videoUrl = videoUrl;
            this.itag = itag;
            this.current = current;
        }
    }

    /** Reserva de links de um vídeo. */
    private static final class Backup {
        volatile StreamInfo info;
        volatile long fetchedAt;
        volatile boolean used;
        volatile boolean fetching;
    }

    private static final Map<String, Entry> BY_KEY = new ConcurrentHashMap<>();
    private static final Map<String, Backup> BACKUPS = new ConcurrentHashMap<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        final Thread t = new Thread(r, "link-refresher");
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private LinkRefresher() {
    }

    /** Chave que identifica o formato de um link, ignorando range/rn/expire. */
    @Nullable
    private static String key(final String url) {
        try {
            final Uri u = Uri.parse(url);
            final String id = u.getQueryParameter("id");
            final String itag = u.getQueryParameter("itag");
            if (id == null || itag == null) {
                return null;
            }
            return id + "|" + itag;
        } catch (final Exception e) {
            return null;
        }
    }

    /** Chamado ao montar o player: guarda o link e já busca a reserva. */
    public static void register(final Stream stream, final String videoUrl) {
        if (stream == null || stream.getItagItem() == null || !stream.isUrl()) {
            return;
        }
        final String url = stream.getContent();
        final String k = key(url);
        if (k == null) {
            return;
        }
        BY_KEY.put(k, new Entry(videoUrl, stream.getItagItem().id, url));
        if (BY_KEY.size() > 400) {
            BY_KEY.clear(); // não deixa crescer sem fim
            BY_KEY.put(k, new Entry(videoUrl, stream.getItagItem().id, url));
        }
        prefetch(videoUrl);
    }

    /** Busca em segundo plano um jogo novo de links para este vídeo. */
    public static void prefetch(final String videoUrl) {
        final Backup b = BACKUPS.computeIfAbsent(videoUrl, u -> new Backup());
        synchronized (b) {
            if (b.fetching || (b.info != null && !b.used
                    && SystemClock.elapsedRealtime() - b.fetchedAt < 30 * 60_000L)) {
                return;
            }
            b.fetching = true;
        }
        WORKER.execute(() -> {
            try {
                Thread.sleep(3000); // deixa o vídeo começar primeiro
                final StreamInfo fresh = StreamInfo.getInfo(
                        NewPipe.getServiceByUrl(videoUrl), videoUrl);
                synchronized (b) {
                    b.info = fresh;
                    b.fetchedAt = SystemClock.elapsedRealtime();
                    b.used = false;
                }
            } catch (final Exception ignored) {
                // tenta de novo quando precisar
            } finally {
                b.fetching = false;
            }
        });
        if (BACKUPS.size() > 30) {
            BACKUPS.clear();
        }
    }

    /** Link a usar agora para este pedido (pode já ter sido trocado antes). */
    static Uri currentFor(final Uri uri) {
        final String k = key(uri.toString());
        final Entry e = k == null ? null : BY_KEY.get(k);
        if (e == null || e.current == null || e.current.equals(uri.toString())) {
            return uri;
        }
        return Uri.parse(e.current);
    }

    /** O link falhou: devolve um link novo do mesmo formato (ou null se não houver). */
    @Nullable
    static synchronized String replace(final Uri failed) throws IOException {
        final String k = key(failed.toString());
        final Entry e = k == null ? null : BY_KEY.get(k);
        if (e == null) {
            return null;
        }
        if (!failed.toString().equals(e.current)) {
            return e.current; // outro pedido já trocou: usa o link novo
        }
        final Backup b = BACKUPS.computeIfAbsent(e.videoUrl, u -> new Backup());
        StreamInfo info = null;
        synchronized (b) {
            if (b.info != null && !b.used) {
                info = b.info; // reserva pronta: troca na hora
                b.used = true;
            }
        }
        if (info == null) {
            if (b.info != null && SystemClock.elapsedRealtime() - b.fetchedAt < MIN_REFETCH_MS) {
                return null; // acabou de buscar e falhou de novo: não entra em loop
            }
            try {
                info = StreamInfo.getInfo(NewPipe.getServiceByUrl(e.videoUrl), e.videoUrl);
            } catch (final Exception ex) {
                throw new IOException(ex);
            }
            synchronized (b) {
                b.info = info;
                b.fetchedAt = SystemClock.elapsedRealtime();
                b.used = true;
            }
        }
        final List<Stream> all = new ArrayList<>();
        all.addAll(info.getVideoOnlyStreams());
        all.addAll(info.getAudioStreams());
        all.addAll(info.getVideoStreams());
        for (final Stream s : all) {
            if (s.getItagItem() != null && s.getItagItem().id == e.itag && s.isUrl()) {
                final String fresh = s.getContent();
                e.current = fresh;
                final String nk = key(fresh);
                if (nk != null) {
                    BY_KEY.put(nk, e);
                }
                prefetch(e.videoUrl); // já prepara a próxima reserva
                return fresh;
            }
        }
        return null;
    }

    /** Fábrica que embrulha a conexão do YouTube com a troca automática de link. */
    public static DataSource.Factory wrap(final DataSource.Factory base) {
        return () -> new Refreshing(base.createDataSource());
    }

    private static boolean shouldRefresh(final IOException e) {
        if (e instanceof HttpDataSource.InvalidResponseCodeException) {
            final int code = ((HttpDataSource.InvalidResponseCodeException) e).responseCode;
            return code == 403 || code == 404 || code == 410 || code == 429 || code >= 500;
        }
        return e instanceof HttpDataSource.HttpDataSourceException;
    }

    private static final class Refreshing implements DataSource {
        private final DataSource delegate;

        Refreshing(final DataSource delegate) {
            this.delegate = delegate;
        }

        @Override
        public void addTransferListener(@NonNull final TransferListener listener) {
            delegate.addTransferListener(listener);
        }

        @Override
        public long open(@NonNull final DataSpec spec) throws IOException {
            final DataSpec first = spec.withUri(currentFor(spec.uri));
            try {
                return delegate.open(first);
            } catch (final IOException e) {
                if (!shouldRefresh(e)) {
                    throw e;
                }
                final String fresh = replace(first.uri);
                if (fresh == null) {
                    throw e;
                }
                try {
                    delegate.close();
                } catch (final IOException ignored) {
                    // nada
                }
                return delegate.open(spec.withUri(Uri.parse(fresh)));
            }
        }

        @Override
        public int read(@NonNull final byte[] buffer, final int offset, final int length)
                throws IOException {
            return delegate.read(buffer, offset, length);
        }

        @Nullable
        @Override
        public Uri getUri() {
            return delegate.getUri();
        }

        @NonNull
        @Override
        public Map<String, List<String>> getResponseHeaders() {
            return delegate.getResponseHeaders();
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }
    }
}
