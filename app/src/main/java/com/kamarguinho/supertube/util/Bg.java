package com.kamarguinho.supertube.util;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Roda tarefas de rede fora da thread principal e entrega o resultado na tela. */
public final class Bg {

    public interface Callback<T> {
        void onResult(T result);

        void onError(Throwable error);
    }

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(6);
    /**
     * Fila só para abrir o vídeo que a pessoa tocou: nunca espera atrás das listas
     * (Para você, Em alta, pré-carregamento...), que usam a fila normal.
     */
    private static final ExecutorService PLAYER = Executors.newFixedThreadPool(2, r -> {
        final Thread t = new Thread(r, "player-load");
        t.setPriority(Thread.MAX_PRIORITY);
        return t;
    });
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Bg() {
    }

    public static <T> void run(final Callable<T> task, final Callback<T> callback) {
        EXECUTOR.execute(() -> {
            try {
                final T result = task.call();
                MAIN.post(() -> callback.onResult(result));
            } catch (final Throwable t) {
                MAIN.post(() -> callback.onError(t));
            }
        });
    }

    /** Igual a run(), mas na fila exclusiva do player (abre o vídeo na hora). */
    public static <T> void player(final Callable<T> task, final Callback<T> callback) {
        PLAYER.execute(() -> {
            try {
                final T result = task.call();
                MAIN.post(() -> callback.onResult(result));
            } catch (final Throwable t) {
                MAIN.post(() -> callback.onError(t));
            }
        });
    }

    public static ExecutorService executor() {
        return EXECUTOR;
    }
}
