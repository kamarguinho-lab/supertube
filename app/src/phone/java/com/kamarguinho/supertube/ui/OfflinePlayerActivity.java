package com.kamarguinho.supertube.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.bumptech.glide.Glide;
import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.ui.StyledPlayerView;
import com.kamarguinho.supertube.R;
import com.kamarguinho.supertube.download.DownloadedStore;

/** Toca um arquivo baixado (vídeo MP4 ou música MP3) direto do aparelho, sem internet. */
public class OfflinePlayerActivity extends AppCompatActivity {

    public static void open(final Context c, final DownloadedStore.Item item) {
        c.startActivity(new Intent(c, OfflinePlayerActivity.class)
                .putExtra("uri", item.uri)
                .putExtra("title", item.title)
                .putExtra("thumb", item.thumb)
                .putExtra("audio", item.isAudio()));
    }

    private ExoPlayer player;

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_offline_player);
        // Pausa o vídeo online que estiver tocando
        final ExoPlayer online = com.kamarguinho.supertube.player.PlayerService.peekPlayer();
        if (online != null) {
            online.pause();
        }
        final Intent i = getIntent();
        final boolean audio = i.getBooleanExtra("audio", false);
        ((TextView) findViewById(R.id.title)).setText(i.getStringExtra("title"));
        final ImageView cover = findViewById(R.id.cover);
        final String thumb = i.getStringExtra("thumb");
        if (audio && thumb != null && !thumb.isEmpty()) {
            cover.setVisibility(View.VISIBLE);
            Glide.with(this).load(thumb).into(cover);
        }
        if (!audio) {
            WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
            final WindowInsetsControllerCompat c =
                    WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            c.hide(WindowInsetsCompat.Type.systemBars());
            c.setSystemBarsBehavior(
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
        player = new ExoPlayer.Builder(this).build();
        final StyledPlayerView view = findViewById(R.id.player_view);
        view.setPlayer(player);
        if (audio) {
            view.setControllerShowTimeoutMs(0); // controles sempre à vista na música
            view.setControllerHideOnTouch(false);
        }
        player.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(final boolean isPlaying) {
                if (isPlaying && !audio) {
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                } else {
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            }
        });
        player.setMediaItem(MediaItem.fromUri(Uri.parse(i.getStringExtra("uri"))));
        player.prepare();
        player.play();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null && !getIntent().getBooleanExtra("audio", false)) {
            player.pause();
        }
    }

    @Override
    protected void onDestroy() {
        if (player != null) {
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}
