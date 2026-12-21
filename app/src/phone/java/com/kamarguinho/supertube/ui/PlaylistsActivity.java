package com.kamarguinho.supertube.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.kamarguinho.supertube.R;
import com.kamarguinho.supertube.data.Playlists;
import com.kamarguinho.supertube.data.SongSearch;
import com.kamarguinho.supertube.player.PlayQueue;
import com.kamarguinho.supertube.util.Bg;
import com.kamarguinho.supertube.util.Images;

import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Minhas playlists em cartões grandes: capa de onde veio (YouTube, Spotify ou minha),
 * botão de play em cima da capa e botões para criar/importar no topo.
 */
public class PlaylistsActivity extends AppCompatActivity {

    public static void open(final Context c) {
        c.startActivity(new Intent(c, PlaylistsActivity.class));
    }

    private final List<Playlists.Playlist> items = new ArrayList<>();
    private RecyclerView.Adapter<Holder> adapter;
    private Playlists store;

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_playlists);
        store = new Playlists(this);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.pl_new).setOnClickListener(v ->
                com.kamarguinho.supertube.data.PlaylistUi.askName(this, null, name -> {
                    final Playlists.Playlist p = store.create(name);
                    PlaylistActivity.open(this, p.id);
                }));
        findViewById(R.id.pl_import_youtube).setOnClickListener(v -> importFromLink());
        findViewById(R.id.pl_import_spotify).setOnClickListener(v -> importFromSpotify());

        final RecyclerView grid = findViewById(R.id.grid);
        grid.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new RecyclerView.Adapter<Holder>() {
            @NonNull
            @Override
            public Holder onCreateViewHolder(@NonNull final ViewGroup p, final int t) {
                return new Holder(LayoutInflater.from(p.getContext())
                        .inflate(R.layout.item_playlist_card, p, false));
            }

            @Override
            public void onBindViewHolder(@NonNull final Holder h, final int pos) {
                bind(h, items.get(pos));
            }

            @Override
            public int getItemCount() {
                return items.size();
            }
        };
        grid.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        items.clear();
        items.addAll(store.all());
        adapter.notifyDataSetChanged();
        findViewById(R.id.empty).setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private static boolean isSpotify(final Playlists.Playlist p) {
        return !p.videos.isEmpty() && SongSearch.isSong(p.videos.get(0).url);
    }

    private void bind(final Holder h, final Playlists.Playlist p) {
        h.title.setText(p.name);
        final String badge;
        final String sub;
        if (p.isLinked()) {
            badge = "YouTube";
            sub = getString(R.string.pl_from_youtube);
        } else if (isSpotify(p)) {
            badge = "Spotify";
            sub = getString(R.string.pl_songs, p.videos.size());
        } else {
            badge = getString(R.string.pl_mine);
            sub = getString(R.string.playlist_videos, p.videos.size());
        }
        h.badge.setText(badge);
        h.subtitle.setText(sub);
        final String cover = p.cover();
        if (cover != null) {
            Glide.with(h.cover).load(cover).centerCrop().into(h.cover);
        } else {
            h.cover.setImageResource(R.drawable.ic_playlist_add);
            h.cover.setScaleType(ImageView.ScaleType.CENTER);
        }
        h.play.setOnClickListener(v -> play(p, false));
        h.itemView.setOnClickListener(v -> openPlaylist(p));
        h.itemView.setOnLongClickListener(v -> {
            menu(p);
            return true;
        });
    }

    private void openPlaylist(final Playlists.Playlist p) {
        if (p.isLinked()) {
            SeriesActivity.open(this, p.source, p.name);
        } else {
            PlaylistActivity.open(this, p.id);
        }
    }

    /** Toca a playlist inteira na hora (ou embaralhada). */
    private void play(final Playlists.Playlist p, final boolean shuffle) {
        if (p.isLinked()) {
            Toast.makeText(this, R.string.surprise_building, Toast.LENGTH_SHORT).show();
            final com.kamarguinho.supertube.data.Series.EpisodesPager pager =
                    new com.kamarguinho.supertube.data.Series.EpisodesPager(p.source);
            Bg.player(pager::next, new Bg.Callback<List<StreamInfoItem>>() {
                @Override
                public void onResult(final List<StreamInfoItem> list) {
                    start(p.name, new ArrayList<>(list), shuffle ? null : pager, shuffle);
                }

                @Override
                public void onError(final Throwable e) {
                    Toast.makeText(PlaylistsActivity.this, Images.errorMessage(e),
                            Toast.LENGTH_LONG).show();
                }
            });
        } else {
            start(p.name, p.asItems(), null, shuffle);
        }
    }

    private void start(final String name, final List<StreamInfoItem> list,
                       final com.kamarguinho.supertube.data.Pagers.Pager more,
                       final boolean shuffle) {
        if (list.isEmpty()) {
            Toast.makeText(this, R.string.pl_empty_play, Toast.LENGTH_LONG).show();
            return;
        }
        if (shuffle) {
            Collections.shuffle(list);
        }
        PlayQueue.set(name, list, more);
        PlayerActivity.open(this, list.get(0).getUrl());
    }

    private void menu(final Playlists.Playlist p) {
        final String[] options = {getString(R.string.playlist_play_all), getString(R.string.pl_shuffle),
                getString(R.string.playlist_delete)};
        new MaterialAlertDialogBuilder(this)
                .setTitle(p.name)
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        play(p, false);
                    } else if (which == 1) {
                        play(p, true);
                    } else {
                        new MaterialAlertDialogBuilder(this)
                                .setMessage(getString(R.string.playlist_delete_confirm, p.name))
                                .setPositiveButton(R.string.playlist_delete, (d2, w2) -> {
                                    store.delete(p.id);
                                    reload();
                                })
                                .setNegativeButton(android.R.string.cancel, null)
                                .show();
                    }
                })
                .show();
    }

    private View padded(final View v) {
        final android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        final int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(v);
        return box;
    }

    /** Cola um link de playlist do YouTube e traz todos os vídeos dela. */
    /** Importar do Spotify: cola o link de uma playlist/álbum público do Spotify. */
    private void importFromSpotify() {
        final EditText input = new EditText(this);
        input.setHint(R.string.spotify_hint);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        final android.content.ClipboardManager cb =
                getSystemService(android.content.ClipboardManager.class);
        if (cb != null && cb.hasPrimaryClip() && cb.getPrimaryClip() != null
                && cb.getPrimaryClip().getItemCount() > 0) {
            final CharSequence clip = cb.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (clip != null && com.kamarguinho.supertube.data.SpotifyImport
                    .parse(clip.toString()) != null) {
                input.setText(clip);
            }
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.spotify_import)
                .setMessage(R.string.spotify_info)
                .setView(padded(input))
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    final String text = input.getText().toString();
                    final androidx.appcompat.app.AlertDialog wait =
                            new com.google.android.material.dialog.MaterialAlertDialogBuilder(
                                    this)
                                    .setTitle(R.string.spotify_import)
                                    .setMessage(R.string.pl_importing)
                                    .setCancelable(false)
                                    .show();
                    Bg.run(() -> com.kamarguinho.supertube.data.SpotifyImport
                                    .importLink(this, text),
                            new Bg.Callback<com.kamarguinho.supertube.data.Playlists.Playlist>() {
                                @Override
                                public void onResult(
                                        final com.kamarguinho.supertube.data.Playlists.Playlist p) {
                                    wait.dismiss();
                                    android.widget.Toast.makeText(PlaylistsActivity.this,
                                            getString(R.string.spotify_done, p.name,
                                                    p.videos.size()),
                                            android.widget.Toast.LENGTH_LONG).show();
                                    reload();
                                }

                                @Override
                                public void onError(final Throwable error) {
                                    wait.dismiss();
                                    android.widget.Toast.makeText(PlaylistsActivity.this,
                                            Images.errorMessage(error),
                                            android.widget.Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void importFromLink() {
        final EditText input = new EditText(this);
        input.setHint(R.string.pl_link_hint);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        // Se já tiver um link copiado, já preenche
        final android.content.ClipboardManager cb =
                getSystemService(android.content.ClipboardManager.class);
        if (cb != null && cb.hasPrimaryClip() && cb.getPrimaryClip() != null
                && cb.getPrimaryClip().getItemCount() > 0) {
            final CharSequence clip = cb.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (clip != null && com.kamarguinho.supertube.data.YtImport
                    .playlistUrl(clip.toString()) != null) {
                input.setText(clip);
            }
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.pl_import_link)
                .setView(padded(input))
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    final String url = com.kamarguinho.supertube.data.YtImport.playlistUrl(
                            input.getText().toString());
                    if (url == null) {
                        android.widget.Toast.makeText(this, R.string.pl_link_invalid,
                                android.widget.Toast.LENGTH_LONG).show();
                        return;
                    }
                    final androidx.appcompat.app.AlertDialog progressDialog =
                            new com.google.android.material.dialog.MaterialAlertDialogBuilder(
                                    this)
                                    .setTitle(R.string.pl_import_link)
                                    .setMessage(R.string.pl_importing)
                                    .setCancelable(false)
                                    .show();
                    // Só o nome e a capa (1 consulta); os vídeos carregam ao abrir
                    Bg.run(() -> {
                                final org.schabi.newpipe.extractor.playlist.PlaylistInfo info =
                                        org.schabi.newpipe.extractor.playlist.PlaylistInfo
                                                .getInfo(org.schabi.newpipe.extractor.NewPipe
                                                        .getServiceByUrl(url), url);
                                return new com.kamarguinho.supertube.data.Playlists(this)
                                        .saveLink(info.getName(), url,
                                                Images.best(info.getThumbnails()));
                            },
                            new Bg.Callback<com.kamarguinho.supertube.data.Playlists.Playlist>() {
                                @Override
                                public void onResult(
                                        final com.kamarguinho.supertube.data.Playlists.Playlist p) {
                                    progressDialog.dismiss();
                                    android.widget.Toast.makeText(PlaylistsActivity.this,
                                            getString(R.string.pl_linked_saved, p.name),
                                            android.widget.Toast.LENGTH_LONG).show();
                                    reload();
                                }

                                @Override
                                public void onError(final Throwable error) {
                                    progressDialog.dismiss();
                                    android.widget.Toast.makeText(PlaylistsActivity.this,
                                            Images.errorMessage(error),
                                            android.widget.Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView cover;
        final TextView badge;
        final TextView title;
        final TextView subtitle;
        final View play;

        Holder(final View v) {
            super(v);
            cover = v.findViewById(R.id.cover);
            badge = v.findViewById(R.id.badge);
            title = v.findViewById(R.id.title);
            subtitle = v.findViewById(R.id.subtitle);
            play = v.findViewById(R.id.play);
        }
    }
}
