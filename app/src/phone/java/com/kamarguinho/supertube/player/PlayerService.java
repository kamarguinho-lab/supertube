package com.kamarguinho.supertube.player;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.IBinder;
import android.support.v4.media.session.MediaSessionCompat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.audio.AudioAttributes;
import com.google.android.exoplayer2.ext.mediasession.MediaSessionConnector;
import com.google.android.exoplayer2.ui.PlayerNotificationManager;
import com.kamarguinho.supertube.App;
import com.kamarguinho.supertube.R;
import com.kamarguinho.supertube.ui.PlayerActivity;

/**
 * Serviço que mantém o vídeo/áudio tocando com a tela desligada ou com o app em segundo plano,
 * com controles na notificação e na tela de bloqueio.
 */
public class PlayerService extends Service {

    private static final int NOTIFICATION_ID = 1001;

    private static ExoPlayer player;

    /** O que está tocando agora (mostrado na notificação). */
    public static String nowTitle = "";

    private static PlayerService instance;
    private Bitmap artBitmap;
    private String artUrl;

    /**
     * Chamado quando muda a música/vídeo: manda título, artista e capa para o carro
     * (Bluetooth), a tela de bloqueio e o relógio.
     */
    public static void metadataChanged() {
        final PlayerService s = instance;
        if (s == null) {
            return;
        }
        s.connector.invalidateMediaSessionMetadata();
        final String url = nowThumbnail;
        if (url == null || url.equals(s.artUrl)) {
            return;
        }
        Glide.with(s).asBitmap().load(url).into(new CustomTarget<Bitmap>(512, 512) {
            @Override
            public void onResourceReady(@NonNull final Bitmap resource,
                                        @Nullable final Transition<? super Bitmap> t) {
                if (instance == s && url.equals(nowThumbnail)) {
                    s.artBitmap = resource;
                    s.artUrl = url;
                    s.connector.invalidateMediaSessionMetadata();
                }
            }

            @Override
            public void onLoadCleared(@Nullable final Drawable placeholder) {
            }
        });
    }
    public static String nowUploader = "";
    public static String nowThumbnail = null;
    public static String nowUrl = null;

    private MediaSessionCompat session;
    private MediaSessionConnector connector;
    private PlayerNotificationManager notificationManager;
    private boolean foreground = false;

    /** Um único player para o app inteiro: a tela e o serviço usam o mesmo. */
    /** O player online, se já existir (sem criar um novo). */
    public static synchronized ExoPlayer peekPlayer() {
        return player;
    }

    public static synchronized ExoPlayer getPlayer(final Context context) {
        if (player == null) {
            player = new ExoPlayer.Builder(context.getApplicationContext(),
                    new com.kamarguinho.supertube.player.Renderers(context.getApplicationContext()))
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(C.USAGE_MEDIA)
                            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                            .build(), true)
                    .setHandleAudioBecomingNoisy(true)
                    .setWakeMode(C.WAKE_MODE_NETWORK)
                    .build();
            // Em 30% da música já carrega a próxima (também com a tela bloqueada)
            Preloader.watch(player, com.kamarguinho.supertube.ui.PlaybackNav::currentInfo,
                    () -> true);
        }
        return player;
    }

    public static void start(final Context context) {
        ContextCompat.startForegroundService(context, new Intent(context, PlayerService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        final ExoPlayer p = getPlayer(this);

        session = new MediaSessionCompat(this, "SuperTube");
        session.setActive(true);
        connector = new MediaSessionConnector(session);
        connector.setPlayer(p);
        // Informações da música para o carro / fone / relógio (Bluetooth AVRCP):
        // título, artista, duração e capa. Sem isso a multimídia do carro fica em branco.
        connector.setMediaMetadataProvider(player -> {
            final android.support.v4.media.MediaMetadataCompat.Builder b =
                    new android.support.v4.media.MediaMetadataCompat.Builder()
                            .putString(android.support.v4.media.MediaMetadataCompat
                                    .METADATA_KEY_TITLE, nowTitle)
                            .putString(android.support.v4.media.MediaMetadataCompat
                                    .METADATA_KEY_DISPLAY_TITLE, nowTitle)
                            .putString(android.support.v4.media.MediaMetadataCompat
                                    .METADATA_KEY_ARTIST, nowUploader)
                            .putString(android.support.v4.media.MediaMetadataCompat
                                    .METADATA_KEY_ALBUM_ARTIST, nowUploader)
                            .putString(android.support.v4.media.MediaMetadataCompat
                                    .METADATA_KEY_DISPLAY_SUBTITLE, nowUploader)
                            .putString(android.support.v4.media.MediaMetadataCompat
                                    .METADATA_KEY_ALBUM, "SuperTube");
            final long d = player.getDuration();
            if (d > 0) {
                b.putLong(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_DURATION, d);
            }
            if (nowThumbnail != null) {
                b.putString(android.support.v4.media.MediaMetadataCompat
                        .METADATA_KEY_ALBUM_ART_URI, nowThumbnail);
                b.putString(android.support.v4.media.MediaMetadataCompat
                        .METADATA_KEY_DISPLAY_ICON_URI, nowThumbnail);
            }
            if (artBitmap != null && nowThumbnail != null && nowThumbnail.equals(artUrl)) {
                b.putBitmap(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ALBUM_ART,
                        artBitmap);
                b.putBitmap(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ART,
                        artBitmap);
            }
            return b.build();
        });
        instance = this;
        // Próximo/anterior no fone Bluetooth, no carro, no relógio e na tela de bloqueio
        connector.setQueueNavigator(new MediaSessionConnector.QueueNavigator() {
            @Override
            public long getSupportedQueueNavigatorActions(@NonNull final Player player) {
                return android.support.v4.media.session.PlaybackStateCompat.ACTION_SKIP_TO_NEXT
                        | android.support.v4.media.session.PlaybackStateCompat
                        .ACTION_SKIP_TO_PREVIOUS;
            }

            @Override
            public void onTimelineChanged(@NonNull final Player player) {
            }

            @Override
            public void onCurrentMediaItemIndexChanged(@NonNull final Player player) {
            }

            @Override
            public long getActiveQueueItemId(@Nullable final Player player) {
                return 0;
            }

            @Override
            public void onSkipToPrevious(@NonNull final Player player) {
                // Decide entre: começo da música, música anterior ou vídeo anterior
                com.kamarguinho.supertube.ui.PlaybackNav.previous(PlayerService.this);
            }

            @Override
            public void onSkipToQueueItem(@NonNull final Player player, final long id) {
            }

            @Override
            public void onSkipToNext(@NonNull final Player player) {
                com.kamarguinho.supertube.ui.PlaybackNav.next(PlayerService.this);
            }

            @Override
            public boolean onCommand(@NonNull final Player player, @NonNull final String command,
                                     @Nullable final android.os.Bundle extras,
                                     @Nullable final android.os.ResultReceiver cb) {
                return false;
            }
        });
        // Série ou playlist: no fim do vídeo, toca o próximo (também com a tela fechada)
        p.addListener(endListener);

        notificationManager = new PlayerNotificationManager.Builder(this, NOTIFICATION_ID,
                App.CHANNEL_PLAYER)
                .setMediaDescriptionAdapter(new DescriptionAdapter())
                .setNotificationListener(new PlayerNotificationManager.NotificationListener() {
                    @Override
                    public void onNotificationPosted(final int notificationId,
                                                     @NonNull final Notification notification,
                                                     final boolean ongoing) {
                        // Fica em primeiro plano mesmo pausado, para o Android não
                        // fechar o player. Para encerrar, use o botão "parar".
                        goForeground(notification);
                    }

                    @Override
                    public void onNotificationCancelled(final int notificationId,
                                                        final boolean dismissedByUser) {
                        stopSelf();
                    }
                })
                .build();
        notificationManager.setSmallIcon(R.drawable.ic_notification);
        notificationManager.setUseNextAction(true);
        notificationManager.setUsePreviousAction(true);
        notificationManager.setUseFastForwardAction(true);
        notificationManager.setUseRewindAction(true);
        notificationManager.setUseStopAction(true);
        notificationManager.setMediaSessionToken(session.getSessionToken());
        // Na notificação, "próximo" vai para o próximo vídeo (fila ou relacionado)
        final RelatedPlayer navPlayer = new RelatedPlayer(p,
                () -> com.kamarguinho.supertube.ui.PlaybackNav.next(this),
                () -> com.kamarguinho.supertube.ui.PlaybackNav.previous(this));
        navPlayer.setHasNext(true);
        navPlayer.setDelegatePrevious(true);
        notificationManager.setPlayer(navPlayer);
    }

    private final Player.Listener endListener = new Player.Listener() {
        @Override
        public void onPlaybackStateChanged(final int state) {
            final String url = nowUrl;
            // Terminou: segue para o próximo (playlist ou o próximo do mesmo gênero)
            if (state == Player.STATE_ENDED && url != null
                    && (com.kamarguinho.supertube.player.PlayQueue.contains(url)
                    || com.kamarguinho.supertube.data.AutoPlay.enabled(PlayerService.this))) {
                com.kamarguinho.supertube.ui.PlaybackNav.next(PlayerService.this);
            }
        }
    };

    @Override
    public int onStartCommand(final Intent intent, final int flags, final int startId) {
        // Android exige uma notificação em até 5 segundos depois de iniciar o serviço
        if (!foreground) {
            goForeground(new NotificationCompat.Builder(this, App.CHANNEL_PLAYER)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(nowTitle)
                    .setContentText(nowUploader)
                    .setSilent(true)
                    .build());
        }
        return START_NOT_STICKY;
    }

    private void goForeground(final Notification notification) {
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        foreground = true;
    }

    @Override
    public void onTaskRemoved(final Intent rootIntent) {
        // Se fechar o app pela lista de recentes com o vídeo pausado, encerra tudo
        if (player != null && !player.getPlayWhenReady()) {
            stopSelf();
        }
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        notificationManager.setPlayer(null);
        connector.setPlayer(null);
        instance = null;
        if (player != null) {
            player.removeListener(endListener);
        }
        session.setActive(false);
        session.release();
        if (player != null) {
            player.stop();
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(final Intent intent) {
        return null;
    }

    private class DescriptionAdapter implements PlayerNotificationManager.MediaDescriptionAdapter {
        private Bitmap bitmap;
        private String bitmapUrl;

        @NonNull
        @Override
        public CharSequence getCurrentContentTitle(@NonNull final Player p) {
            return nowTitle;
        }

        @Nullable
        @Override
        public PendingIntent createCurrentContentIntent(@NonNull final Player p) {
            final Intent intent = new Intent(PlayerService.this, PlayerActivity.class)
                    .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            return PendingIntent.getActivity(PlayerService.this, 0, intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        }

        @Nullable
        @Override
        public CharSequence getCurrentContentText(@NonNull final Player p) {
            return nowUploader;
        }

        @Nullable
        @Override
        public Bitmap getCurrentLargeIcon(@NonNull final Player p,
                                          @NonNull final PlayerNotificationManager.BitmapCallback
                                                  callback) {
            final String url = nowThumbnail;
            if (url == null) {
                return null;
            }
            if (url.equals(bitmapUrl) && bitmap != null) {
                return bitmap;
            }
            Glide.with(PlayerService.this).asBitmap().load(url).into(
                    new CustomTarget<Bitmap>(512, 288) {
                        @Override
                        public void onResourceReady(@NonNull final Bitmap resource,
                                                    @Nullable final Transition<? super Bitmap> t) {
                            bitmap = resource;
                            bitmapUrl = url;
                            callback.onBitmap(resource);
                        }

                        @Override
                        public void onLoadCleared(@Nullable final Drawable placeholder) {
                        }
                    });
            return null;
        }
    }
}
