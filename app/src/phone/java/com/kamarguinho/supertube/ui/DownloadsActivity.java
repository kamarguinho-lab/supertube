package com.kamarguinho.supertube.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.kamarguinho.supertube.R;
import com.kamarguinho.supertube.download.DownloadedStore;

import java.util.ArrayList;
import java.util.List;

/** Vídeos e músicas baixados pelo app: toca direto, sem internet. */
public class DownloadsActivity extends AppCompatActivity {

    public static void open(final Context c) {
        c.startActivity(new Intent(c, DownloadsActivity.class));
    }

    private final List<DownloadedStore.Item> items = new ArrayList<>();
    private RecyclerView.Adapter<Holder> adapter;

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_downloads);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        final RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RecyclerView.Adapter<Holder>() {
            @NonNull
            @Override
            public Holder onCreateViewHolder(@NonNull final ViewGroup p, final int t) {
                return new Holder(LayoutInflater.from(p.getContext())
                        .inflate(R.layout.item_download, p, false));
            }

            @Override
            public void onBindViewHolder(@NonNull final Holder h, final int pos) {
                final DownloadedStore.Item it = items.get(pos);
                h.title.setText(it.title);
                if (it.uri.startsWith("progress:")) {
                    h.subtitle.setText(getString(R.string.download_progress_row, it.channel));
                } else if (it.channel.isEmpty()) {
                    h.subtitle.setText(DateFormat.getMediumDateFormat(DownloadsActivity.this)
                            .format(it.time));
                } else {
                    h.subtitle.setText(it.channel + " · "
                            + DateFormat.getMediumDateFormat(DownloadsActivity.this)
                            .format(it.time));
                }
                h.kind.setText(it.kind);
                if (it.thumb != null && !it.thumb.isEmpty()) {
                    Glide.with(h.thumb).load(it.thumb).into(h.thumb);
                } else {
                    h.thumb.setImageDrawable(null);
                }
                h.itemView.setOnClickListener(v -> play(it));
                h.itemView.setOnLongClickListener(v -> {
                    if (!it.uri.startsWith("progress:")) {
                        menu(it);
                    }
                    return true;
                });
            }

            @Override
            public int getItemCount() {
                return items.size();
            }
        };
        list.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        lastSignature = "";
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    private final android.os.Handler handler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private String lastSignature = "";

    /** Enquanto a tela está aberta, confere a cada 1 s se algo terminou ou avançou. */
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            reload();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    private void reload() {
        final List<DownloadedStore.Item> fresh = new ArrayList<>();
        // Em andamento primeiro
        for (final String[] a : com.kamarguinho.supertube.download.DownloadService.ACTIVE
                .values()) {
            fresh.add(DownloadedStore.progressItem(a[0], a[2], a[1]));
        }
        fresh.addAll(DownloadedStore.listWithFolder(this));
        final StringBuilder sig = new StringBuilder();
        for (final DownloadedStore.Item i : fresh) {
            sig.append(i.uri).append('|').append(i.kind).append(';');
        }
        if (sig.toString().equals(lastSignature)) {
            return; // nada mudou
        }
        lastSignature = sig.toString();
        items.clear();
        items.addAll(fresh);
        adapter.notifyDataSetChanged();
        findViewById(R.id.empty).setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void play(final DownloadedStore.Item it) {
        if (it.uri.startsWith("progress:")) {
            Toast.makeText(this, R.string.download_in_progress, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!DownloadedStore.exists(this, it)) {
            Toast.makeText(this, R.string.download_missing, Toast.LENGTH_LONG).show();
            DownloadedStore.remove(this, it);
            reload();
            return;
        }
        OfflinePlayerActivity.open(this, it);
    }

    private void menu(final DownloadedStore.Item it) {
        final String[] options = {getString(R.string.share),
                getString(R.string.download_delete)};
        new MaterialAlertDialogBuilder(this)
                .setTitle(it.title)
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                                .setType(it.mime)
                                .putExtra(Intent.EXTRA_STREAM, Uri.parse(it.uri))
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null));
                    } else {
                        new MaterialAlertDialogBuilder(this)
                                .setMessage(getString(R.string.download_delete_confirm, it.title))
                                .setPositiveButton(R.string.download_delete, (d2, w2) -> {
                                    try {
                                        getContentResolver().delete(Uri.parse(it.uri), null,
                                                null);
                                    } catch (final Exception ignored) {
                                        // arquivo já não existe ou é de outra instalação
                                    }
                                    DownloadedStore.remove(this, it);
                                    reload();
                                })
                                .setNegativeButton(android.R.string.cancel, null)
                                .show();
                    }
                })
                .show();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView thumb;
        final TextView title;
        final TextView subtitle;
        final TextView kind;

        Holder(final View v) {
            super(v);
            thumb = v.findViewById(R.id.thumb);
            title = v.findViewById(R.id.title);
            subtitle = v.findViewById(R.id.subtitle);
            kind = v.findViewById(R.id.kind);
        }
    }
}
