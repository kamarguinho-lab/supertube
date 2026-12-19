package com.kamarguinho.supertube.ui;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.kamarguinho.supertube.R;
import com.kamarguinho.supertube.data.Pagers;
import com.kamarguinho.supertube.data.Subscriptions;
import com.kamarguinho.supertube.data.YtImport;
import com.kamarguinho.supertube.util.Bg;
import com.kamarguinho.supertube.util.Images;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.channel.ChannelInfo;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;

import java.util.ArrayList;
import java.util.List;

/** Página do canal com as abas do YouTube: Vídeos, Shorts, Ao vivo e Playlists. */
public class ChannelActivity extends AppCompatActivity {

    private static final String EXTRA_URL = "url";
    private static final String EXTRA_SERVICE = "service";

    private Subscriptions subscriptions;
    private ChannelInfo channel;
    private MaterialButton subscribeButton;
    private final ItemAdapter adapter = new ItemAdapter();
    private Pagers.TabPager pager;
    private MaterialButton surprise;
    /** Abas do canal (as do YouTube ou as montadas por busca, para canais de música). */
    private final List<Object> tabSources = new ArrayList<>();
    private boolean loading = false;
    private int token = 0;
    private TextView message;
    private ProgressBar progress;
    private TextView sectionTitle;
    private MaterialButton importAll;

    public static void open(final Context context, final int serviceId, final String url) {
        context.startActivity(new Intent(context, ChannelActivity.class)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_SERVICE, serviceId));
    }

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_channel);
        subscriptions = new Subscriptions(this);

        final String url = getIntent().getStringExtra(EXTRA_URL);
        final int serviceId = getIntent().getIntExtra(EXTRA_SERVICE, 0);

        final ImageView avatar = findViewById(R.id.avatar);
        final TextView name = findViewById(R.id.name);
        final TextView info = findViewById(R.id.info);
        final ImageView banner = findViewById(R.id.banner);
        final TextView topTitle = findViewById(R.id.top_title);
        progress = findViewById(R.id.progress);
        message = findViewById(R.id.message);
        sectionTitle = findViewById(R.id.section_title);
        sectionTitle.setVisibility(View.GONE);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        subscribeButton = findViewById(R.id.subscribe);
        subscribeButton.setEnabled(false);
        subscribeButton.setOnClickListener(v -> toggleSubscription());

        importAll = findViewById(R.id.extra1);
        importAll.setText(R.string.pl_import_all);
        importAll.setIconResource(R.drawable.ic_playlist_add);
        importAll.setOnClickListener(v -> importAllPlaylists());

        surprise = findViewById(R.id.extra2);
        surprise.setText(R.string.surprise_me);
        surprise.setIconResource(R.drawable.ic_shuffle);
        surprise.setOnClickListener(v -> surpriseMe());

        final RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        // Rolagem sem fim dentro da aba aberta
        final NestedScrollView scroll = findViewById(R.id.scroll);
        scroll.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener)
                (v, x, y, oldX, oldY) -> {
                    final View child = v.getChildAt(0);
                    if (child != null && y + v.getHeight() >= child.getHeight() - 1500) {
                        more();
                    }
                });

        Bg.run(() -> ChannelInfo.getInfo(NewPipe.getService(serviceId), url),
                new Bg.Callback<ChannelInfo>() {
                    @Override
                    public void onResult(final ChannelInfo c) {
                        channel = c;
                        name.setText(c.getName());
                        topTitle.setText(c.getName());
                        info.setText(c.getSubscriberCount() > 0
                                ? getString(R.string.subs_count,
                                ItemAdapter.formatCount(c.getSubscriberCount())) : "");
                        Glide.with(ChannelActivity.this).load(Images.best(c.getAvatars()))
                                .apply(RequestOptions.circleCropTransform())
                                .placeholder(R.color.thumb_placeholder).into(avatar);
                        final String bannerUrl = Images.best(c.getBanners());
                        if (bannerUrl != null) {
                            banner.setVisibility(View.VISIBLE);
                            Glide.with(ChannelActivity.this).load(bannerUrl).into(banner);
                        }
                        subscribeButton.setEnabled(true);
                        updateButton();
                        buildTabs(c);
                    }

                    @Override
                    public void onError(final Throwable error) {
                        progress.setVisibility(View.GONE);
                        message.setText(getString(R.string.error_prefix,
                                Images.errorMessage(error)));
                        message.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void buildTabs(final ChannelInfo c) {
        final ChipGroup group = findViewById(R.id.tabs);
        group.removeAllViews();
        tabSources.clear();
        final List<String> labels = new ArrayList<>();
        for (final ListLinkHandler t : c.getTabs()) {
            final String label = Pagers.tabName(t);
            if (label != null) {
                tabSources.add(t);
                labels.add(label);
            }
        }
        // Canal de música gerado pelo YouTube ("- Topic") ou sem abas: monta as abas
        // buscando pelo artista (músicas, álbuns e playlists)
        final boolean topic = c.getName() != null
                && c.getName().toLowerCase(java.util.Locale.ROOT).endsWith("- topic");
        if (topic || tabSources.isEmpty()) {
            final String artist = Pagers.artistName(c.getName());
            tabSources.clear();
            labels.clear();
            tabSources.add(new Pagers.SearchTabPager(artist, "music_songs"));
            labels.add(getString(R.string.tab_songs));
            tabSources.add(new Pagers.SearchTabPager(artist, "music_albums"));
            labels.add(com.kamarguinho.supertube.util.Lang.t("Álbuns"));
            tabSources.add(new Pagers.SearchTabPager(artist, "music_playlists"));
            labels.add(com.kamarguinho.supertube.util.Lang.t("Playlists"));
        }
        for (int i = 0; i < tabSources.size(); i++) {
            final Chip chip = (Chip) LayoutInflater.from(this)
                    .inflate(R.layout.chip_category, group, false);
            chip.setId(View.generateViewId());
            chip.setText(labels.get(i));
            chip.setTag(i);
            group.addView(chip);
        }
        surprise.setVisibility(View.VISIBLE);
        findViewById(R.id.tabs_scroll).setVisibility(View.VISIBLE);
        group.setOnCheckedStateChangeListener((g, ids) -> {
            if (!ids.isEmpty()) {
                final Chip chip = g.findViewById(ids.get(0));
                if (chip != null) {
                    openSource(tabSources.get((Integer) chip.getTag()));
                }
            }
        });
        ((Chip) group.getChildAt(0)).setChecked(true);
    }

    private void openSource(final Object source) {
        if (source instanceof ListLinkHandler) {
            openTab((ListLinkHandler) source);
        } else {
            // Recria para começar do início ao trocar de aba
            final Pagers.SearchTabPager old = (Pagers.SearchTabPager) source;
            openPager(new Pagers.SearchTabPager(Pagers.artistName(channel.getName()),
                    old.filterName()), old.isPlaylists());
        }
    }

    private void openTab(final ListLinkHandler tab) {
        openPager(new Pagers.TabPager(channel.getServiceId(), tab), Pagers.isPlaylistsTab(tab));
    }

    private void openPager(final Pagers.TabPager newPager, final boolean playlistsTab) {
        final int t = ++token;
        importAll.setVisibility(playlistsTab ? View.VISIBLE : View.GONE);
        adapter.clear();
        message.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        pager = newPager;
        loading = true;
        final Pagers.TabPager p = pager;
        Bg.run(p::next, new Bg.Callback<List<InfoItem>>() {
            @Override
            public void onResult(final List<InfoItem> items) {
                if (t != token) {
                    return;
                }
                loading = false;
                progress.setVisibility(View.GONE);
                adapter.set(items);
                if (adapter.getItemCount() == 0) {
                    message.setText(playlistsTab
                            ? R.string.pl_no_playlists : R.string.no_results);
                    message.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onError(final Throwable error) {
                if (t != token) {
                    return;
                }
                loading = false;
                progress.setVisibility(View.GONE);
                message.setText(getString(R.string.error_prefix, Images.errorMessage(error)));
                message.setVisibility(View.VISIBLE);
            }
        });
    }

    private void more() {
        final Pagers.TabPager p = pager;
        if (p == null || loading || !p.hasMore()) {
            return;
        }
        loading = true;
        final int t = token;
        Bg.run(p::next, new Bg.Callback<List<InfoItem>>() {
            @Override
            public void onResult(final List<InfoItem> items) {
                if (t == token) {
                    loading = false;
                    adapter.add(items);
                }
            }

            @Override
            public void onError(final Throwable error) {
                if (t == token) {
                    loading = false;
                }
            }
        });
    }

    /**
     * Surpreenda-me: junta músicas/vídeos de todo o criador (vídeos, músicas e algumas
     * playlists/álbuns), embaralha e toca como uma playlist.
     */
    private void surpriseMe() {
        if (channel == null) {
            return;
        }
        Toast.makeText(this, R.string.surprise_building, Toast.LENGTH_SHORT).show();
        surprise.setEnabled(false);
        final ChannelInfo c = channel;
        final List<Object> sources = new ArrayList<>(tabSources);
        Bg.run(() -> {
            final java.util.LinkedHashMap<String, org.schabi.newpipe.extractor.stream.StreamInfoItem>
                    all = new java.util.LinkedHashMap<>();
            final List<org.schabi.newpipe.extractor.playlist.PlaylistInfoItem> lists =
                    new ArrayList<>();
            for (final Object src : sources) {
                final Pagers.TabPager tp = src instanceof ListLinkHandler
                        ? new Pagers.TabPager(c.getServiceId(), (ListLinkHandler) src)
                        : new Pagers.SearchTabPager(
                        Pagers.artistName(c.getName()),
                        ((Pagers.SearchTabPager) src).filterName());
                try {
                    for (int pageN = 0; pageN < 2 && tp.hasMore(); pageN++) {
                        for (final InfoItem i : tp.next()) {
                            if (i instanceof org.schabi.newpipe.extractor.stream.StreamInfoItem) {
                                final org.schabi.newpipe.extractor.stream.StreamInfoItem s =
                                        (org.schabi.newpipe.extractor.stream.StreamInfoItem) i;
                                if (!com.kamarguinho.supertube.data.Movies.isShort(s)) {
                                    all.put(s.getUrl(), s);
                                }
                            } else if (i instanceof
                                    org.schabi.newpipe.extractor.playlist.PlaylistInfoItem) {
                                lists.add((org.schabi.newpipe.extractor.playlist.PlaylistInfoItem) i);
                            }
                        }
                    }
                } catch (final Exception ignored) {
                    // aba que não carregou: segue com as outras
                }
            }
            // Mais variedade: pega músicas de até 4 playlists/álbuns sorteados
            java.util.Collections.shuffle(lists);
            for (int k = 0; k < Math.min(4, lists.size()); k++) {
                try {
                    for (final org.schabi.newpipe.extractor.stream.StreamInfoItem s
                            : new com.kamarguinho.supertube.data.Series.EpisodesPager(
                                    lists.get(k).getUrl()).next()) {
                        all.put(s.getUrl(), s);
                    }
                } catch (final Exception ignored) {
                    // playlist que não abriu
                }
            }
            final List<org.schabi.newpipe.extractor.stream.StreamInfoItem> out =
                    new ArrayList<>(all.values());
            java.util.Collections.shuffle(out);
            return out;
        }, new Bg.Callback<List<org.schabi.newpipe.extractor.stream.StreamInfoItem>>() {
            @Override
            public void onResult(
                    final List<org.schabi.newpipe.extractor.stream.StreamInfoItem> items) {
                surprise.setEnabled(true);
                if (items.isEmpty()) {
                    Toast.makeText(ChannelActivity.this, R.string.no_results,
                            Toast.LENGTH_LONG).show();
                    return;
                }
                com.kamarguinho.supertube.player.PlayQueue.set(
                        getString(R.string.surprise_queue, Pagers.artistName(c.getName())),
                        items, null);
                PlayerActivity.open(ChannelActivity.this, items.get(0).getUrl());
            }

            @Override
            public void onError(final Throwable error) {
                surprise.setEnabled(true);
                Toast.makeText(ChannelActivity.this, Images.errorMessage(error),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Importa todas as playlists do canal para as playlists do SuperTube. */
    private void importAllPlaylists() {
        if (channel == null) {
            return;
        }
        final AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.pl_import_all)
                .setMessage(R.string.pl_importing)
                .setCancelable(false)
                .show();
        final ChannelInfo c = channel;
        Bg.run(() -> YtImport.importChannelPlaylists(this, c, text ->
                        runOnUiThread(() -> dialog.setMessage(text))),
                new Bg.Callback<Integer>() {
                    @Override
                    public void onResult(final Integer n) {
                        dialog.dismiss();
                        Toast.makeText(ChannelActivity.this,
                                n > 0 ? getString(R.string.pl_imported_many, n)
                                        : getString(R.string.pl_no_playlists),
                                Toast.LENGTH_LONG).show();
                    }

                    @Override
                    public void onError(final Throwable error) {
                        dialog.dismiss();
                        Toast.makeText(ChannelActivity.this, Images.errorMessage(error),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void toggleSubscription() {
        if (channel == null) {
            return;
        }
        if (subscriptions.isSubscribed(channel.getUrl())) {
            subscriptions.remove(channel.getUrl());
        } else {
            subscriptions.add(new Subscriptions.Channel(channel.getServiceId(), channel.getUrl(),
                    channel.getName(), Images.best(channel.getAvatars())));
        }
        updateButton();
    }

    private void updateButton() {
        final boolean subscribed = channel != null
                && subscriptions.isSubscribed(channel.getUrl());
        subscribeButton.setText(subscribed ? R.string.unsubscribe : R.string.subscribe);
        subscribeButton.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(
                this, subscribed ? R.color.chip : R.color.pill_light)));
        subscribeButton.setTextColor(ContextCompat.getColor(this,
                subscribed ? R.color.text_primary : R.color.on_pill_light));
    }
}
