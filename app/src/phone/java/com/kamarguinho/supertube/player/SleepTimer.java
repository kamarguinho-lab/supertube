package com.kamarguinho.supertube.player;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;

import com.google.android.exoplayer2.ExoPlayer;
import com.kamarguinho.supertube.R;

/**
 * Timer para dormir: depois do tempo escolhido o som vai baixando por 20 segundos e o
 * vídeo/música pausa. Com a reprodução parada, o app deixa de segurar a tela acesa e o
 * celular apaga a tela sozinho, no tempo normal dele.
 */
public final class SleepTimer {

    private static final long FADE_MS = 20_000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static long endAt;          // 0 = desligado
    private static boolean endOfVideo;  // "no fim deste vídeo"
    private static Context app;

    private SleepTimer() {
    }

    public static boolean active() {
        return endAt > 0 || endOfVideo;
    }

    public static void start(final Context ctx, final int minutes) {
        app = ctx.getApplicationContext();
        cancelQuietly();
        endAt = SystemClock.elapsedRealtime() + minutes * 60_000L;
        MAIN.post(TICK);
        Toast.makeText(app, app.getString(R.string.sleep_set, minutes), Toast.LENGTH_SHORT)
                .show();
    }

    public static void startEndOfVideo(final Context ctx) {
        app = ctx.getApplicationContext();
        cancelQuietly();
        endOfVideo = true;
        MAIN.post(TICK);
        Toast.makeText(app, R.string.sleep_end_set, Toast.LENGTH_SHORT).show();
    }

    public static void cancel(final Context ctx) {
        cancelQuietly();
        Toast.makeText(ctx, R.string.sleep_off_toast, Toast.LENGTH_SHORT).show();
    }

    private static void cancelQuietly() {
        endAt = 0;
        endOfVideo = false;
        MAIN.removeCallbacks(TICK);
        final ExoPlayer p = PlayerService.peekPlayer();
        if (p != null) {
            p.setVolume(1f);
        }
    }

    /** Texto do botão: "23 min" / "fim do vídeo" / vazio quando desligado. */
    public static String remaining(final Context ctx) {
        if (endOfVideo) {
            return ctx.getString(R.string.sleep_end_short);
        }
        if (endAt <= 0) {
            return "";
        }
        final long left = Math.max(0, endAt - SystemClock.elapsedRealtime());
        final long min = left / 60_000;
        final long sec = (left / 1000) % 60;
        return min > 0 ? min + " min" : sec + " s";
    }

    private static final Runnable TICK = new Runnable() {
        @Override
        public void run() {
            final ExoPlayer p = PlayerService.peekPlayer();
            if (endOfVideo) {
                if (p != null && p.getDuration() > 0
                        && p.getDuration() - p.getCurrentPosition() < 1500) {
                    finish(p);
                    return;
                }
                MAIN.postDelayed(this, 500);
                return;
            }
            if (endAt <= 0) {
                return;
            }
            final long left = endAt - SystemClock.elapsedRealtime();
            if (left <= 0) {
                finish(p);
                return;
            }
            // Últimos 20 segundos: baixa o volume aos poucos
            if (p != null && left < FADE_MS) {
                p.setVolume(Math.max(0.05f, left / (float) FADE_MS));
            }
            MAIN.postDelayed(this, left < FADE_MS ? 250 : 1000);
        }
    };

    private static void finish(final ExoPlayer p) {
        endAt = 0;
        endOfVideo = false;
        if (p != null) {
            p.pause();
            p.setVolume(1f);
        }
        if (app != null) {
            Toast.makeText(app, R.string.sleep_done, Toast.LENGTH_LONG).show();
        }
    }

    /** Escolha do tempo: 15, 30, 45 min, 1 h, 1h30, 2 h, fim do vídeo, desligar. */
    public static void choose(final android.app.Activity a, final Runnable changed) {
        final int[] mins = {15, 30, 45, 60, 90, 120};
        final String[] labels = new String[mins.length + (active() ? 2 : 1)];
        for (int i = 0; i < mins.length; i++) {
            labels[i] = mins[i] < 60 ? mins[i] + " min"
                    : mins[i] % 60 == 0 ? (mins[i] / 60) + " h" : (mins[i] / 60) + " h "
                    + (mins[i] % 60) + " min";
        }
        labels[mins.length] = a.getString(R.string.sleep_end_video);
        if (active()) {
            labels[mins.length + 1] = a.getString(R.string.sleep_off);
        }
        final String title = active()
                ? a.getString(R.string.sleep_title) + " · " + remaining(a)
                : a.getString(R.string.sleep_title);
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(a)
                .setTitle(title)
                .setItems(labels, (d, which) -> {
                    if (which < mins.length) {
                        start(a, mins[which]);
                    } else if (which == mins.length) {
                        startEndOfVideo(a);
                    } else {
                        cancel(a);
                    }
                    if (changed != null) {
                        changed.run();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
