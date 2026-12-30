package com.kamarguinho.supertube.ui;

import android.Manifest;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.Scope;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.kamarguinho.supertube.R;
import com.kamarguinho.supertube.data.Favorites;
import com.kamarguinho.supertube.data.Feed;
import com.kamarguinho.supertube.data.History;
import com.kamarguinho.supertube.data.Movies;
import com.kamarguinho.supertube.data.Series;
import com.kamarguinho.supertube.data.Pagers;
import com.kamarguinho.supertube.data.Trending;
import com.kamarguinho.supertube.data.Importer;
import com.kamarguinho.supertube.data.Subscriptions;
import com.kamarguinho.supertube.util.Bg;
import com.kamarguinho.supertube.util.Images;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ListExtractor;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private final StreamingService service = ServiceList.YouTube;

    private View searchBar;
    private View brandBar;
    private View chipsScroll;
    private View genreScroll;
    private ChipGroup genreGroup;
    private Series.Pager seriesPager;
    private BottomNavigationView nav;
    private boolean searchOpen = false;
    private String lastChipQuery = null;

    /** Categorias da tela inicial (nome mostrado, texto pesquisado). */
    private static final String[][] CATEGORIES = {
            {"Para você", com.kamarguinho.supertube.data.ForYou.QUERY},
            {"Em alta", Trending.QUERY},
            {"Música", Series.MUSIC},
            {"Jogos", "games gameplay"},
            {"Notícias", com.kamarguinho.supertube.data.News.QUERY},
            {"Ao vivo", com.kamarguinho.supertube.data.Live.QUERY},
            {"Podcasts", "podcast"},
            {"Filmes", Movies.QUERY},
            {"Séries", Series.QUERY},
            {"Infantil", com.kamarguinho.supertube.data.Kids.QUERY},
            {"Esportes", "esportes melhores momentos"},
            {"Humor", "humor comédia"},
            {"Aprender", "como fazer tutorial"},
            {"Tecnologia", "tecnologia review"},
            {"Culinária", "receita fácil"},
    };
    private EditText searchInput;
    private ProgressBar progress;
    private TextView message;
    private SwipeRefreshLayout swipe;
    private RecyclerView list;
    private RecyclerView channelsRow;

    private final ItemAdapter searchAdapter = new ItemAdapter();
    private final ItemAdapter feedAdapter = new ItemAdapter();
    private final ChannelRowAdapter channelsAdapter = new ChannelRowAdapter();

    private static final String YOUTUBE_READONLY =
            "https://www.googleapis.com/auth/youtube.readonly";

    private final ItemAdapter favoritesAdapter = new ItemAdapter();
    private Subscriptions subscriptions;
    private Favorites favorites;
    private boolean feedMode = false;
    private boolean favMode = false;
    private boolean accountMode = false;
    private boolean historyMode = false;
    private final ItemAdapter historyAdapter = new ItemAdapter();
    private View historyHeader;

    private View accountPanel;
    private ProgressBar importProgress;
    private TextView importStatus;
    private boolean fillingTitles = false;

    /** Tela de escolha de conta / permissão do Google. */
    private final ActivityResultLauncher<IntentSenderRequest> googleAuthLauncher =
            registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(),
                    result -> {
                        try {
                            final AuthorizationResult auth = Identity
                                    .getAuthorizationClient(this)
                                    .getAuthorizationResultFromIntent(result.getData());
                            importWithToken(auth.getAccessToken());
                        } catch (final Exception e) {
                            importProgress.setVisibility(View.GONE);
                            importStatus.setText(result.getResultCode() == RESULT_OK
                                    ? getString(R.string.login_not_configured,
                                    Images.errorMessage(e))
                                    : getString(R.string.login_cancelled));
                        }
                    });

    /** Seletor de arquivo do Google Takeout (.zip ou .csv). */
    private final ActivityResultLauncher<String[]> takeoutPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    importTakeout(uri);
                }
            });

    /** Busca por voz: fala e já pesquisa. */
    private final ActivityResultLauncher<android.content.Intent> voiceLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                            return;
                        }
                        final java.util.ArrayList<String> texts = result.getData()
                                .getStringArrayListExtra(
                                        android.speech.RecognizerIntent.EXTRA_RESULTS);
                        if (texts != null && !texts.isEmpty()) {
                            if (!searchOpen) {
                                openSearch();
                            }
                            searchInput.setText(texts.get(0));
                            searchInput.setSelection(searchInput.length());
                            search(texts.get(0));
                        }
                    });

    private void startVoice() {
        final String lang = com.kamarguinho.supertube.util.Lang.voiceTag();
        try {
            voiceLauncher.launch(new android.content.Intent(
                    android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, lang)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE,
                            true)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,
                            getString(R.string.tv_voice)));
        } catch (final android.content.ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_voice, Toast.LENGTH_LONG).show();
        }
    }

    /** Backup: salvar e restaurar o arquivo SuperTube-backup.json. */
    private final ActivityResultLauncher<String> backupSaver =
            registerForActivityResult(new ActivityResultContracts.CreateDocument(
                    "application/json"), uri -> {
                if (uri == null) {
                    return;
                }
                com.kamarguinho.supertube.util.Bg.run(() -> {
                    final byte[] data = com.kamarguinho.supertube.data.Backup.toJson(this)
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    try (java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                        out.write(data);
                    }
                    return true;
                }, new com.kamarguinho.supertube.util.Bg.Callback<Boolean>() {
                    @Override
                    public void onResult(final Boolean ok) {
                        Toast.makeText(MainActivity.this, R.string.backup_saved,
                                Toast.LENGTH_LONG).show();
                    }

                    @Override
                    public void onError(final Throwable e) {
                        Toast.makeText(MainActivity.this, Images.errorMessage(e),
                                Toast.LENGTH_LONG).show();
                    }
                });
            });

    private final ActivityResultLauncher<String[]> backupPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) {
                    return;
                }
                com.kamarguinho.supertube.util.Bg.run(() -> {
                    try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                        final java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
                        final byte[] buf = new byte[64 * 1024];
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            b.write(buf, 0, n);
                        }
                        return com.kamarguinho.supertube.data.Backup.restore(this,
                                b.toString("UTF-8"));
                    }
                }, new com.kamarguinho.supertube.util.Bg.Callback<Integer>() {
                    @Override
                    public void onResult(final Integer count) {
                        Toast.makeText(MainActivity.this,
                                getString(R.string.backup_restored, count),
                                Toast.LENGTH_LONG).show();
                        recreate();
                    }

                    @Override
                    public void onError(final Throwable e) {
                        Toast.makeText(MainActivity.this, Images.errorMessage(e),
                                Toast.LENGTH_LONG).show();
                    }
                });
            });

    private Pagers.Pager searchPager;
    private String lastQueryText;
    private boolean loadingMore = false;
    private Pagers.Pager feedPager;
    private boolean feedLoading = false;
    private int searchToken = 0;

    private List<StreamInfoItem> feedCache = null;
    private String feedCacheKey = null;

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        subscriptions = new Subscriptions(this);
        favorites = new Favorites(this);
        accountPanel = findViewById(R.id.account_panel);
        importProgress = findViewById(R.id.import_progress);
        importStatus = findViewById(R.id.import_status);
        findViewById(R.id.google_login).setOnClickListener(v -> googleLogin());
        historyHeader = findViewById(R.id.history_header);
        findViewById(R.id.open_history).setOnClickListener(v -> showHistory());
        findViewById(R.id.open_downloads).setOnClickListener(v -> DownloadsActivity.open(this));
        findViewById(R.id.sleep_timer).setOnClickListener(v ->
                com.kamarguinho.supertube.player.SleepTimer.choose(this, this::updateSleepButton));
        findViewById(R.id.open_playlists).setOnClickListener(v ->
                PlaylistsActivity.open(this));
        setupAccount();
        findViewById(R.id.open_favorites).setOnClickListener(v ->
                nav.setSelectedItemId(R.id.nav_favorites));
        final com.google.android.material.button.MaterialButton pauseButton =
                findViewById(R.id.history_pause);
        pauseButton.setOnClickListener(v -> {
            final boolean paused = !History.isPaused(this);
            History.setPaused(this, paused);
            pauseButton.setText(paused ? R.string.history_resume : R.string.history_pause);
            if (paused) {
                android.widget.Toast.makeText(this, R.string.history_paused_msg,
                        android.widget.Toast.LENGTH_LONG).show();
            }
        });
        findViewById(R.id.history_clear).setOnClickListener(v ->
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.history_clear)
                        .setMessage(R.string.history_clear_confirm)
                        .setPositiveButton(R.string.history_clear, (d, w) -> {
                            History.clear(this);
                            showHistory();
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show());
        final com.google.android.material.button.MaterialButton languageButton =
                findViewById(R.id.language);
        languageButton.setText(getString(R.string.language_current,
                com.kamarguinho.supertube.util.LangUi.currentLabel(this)));
        languageButton.setOnClickListener(v -> com.kamarguinho.supertube.util.LangUi.show(this));
        findViewById(R.id.update_app).setOnClickListener(v ->
                com.kamarguinho.supertube.update.Updater.checkAndPrompt(this, false));
        ((TextView) findViewById(R.id.version_text)).setText(getString(R.string.version_label,
                com.kamarguinho.supertube.update.Updater.currentVersion()));
        updateAutoplayButton();
        findViewById(R.id.autoplay_toggle).setOnClickListener(v -> {
            com.kamarguinho.supertube.data.AutoPlay.setEnabled(this,
                    !com.kamarguinho.supertube.data.AutoPlay.enabled(this));
            updateAutoplayButton();
        });
        setupMiniPlayer();
        findViewById(R.id.blocked_channels).setOnClickListener(v ->
                com.kamarguinho.supertube.data.BlockedChannelsUi.manage(this));
        findViewById(R.id.backup_save).setOnClickListener(v ->
                backupSaver.launch(com.kamarguinho.supertube.data.Backup.fileName()));
        findViewById(R.id.backup_restore).setOnClickListener(v ->
                backupPicker.launch(new String[]{"application/json", "application/octet-stream",
                        "text/plain", "*/*"}));
        findViewById(R.id.takeout_import).setOnClickListener(v ->
                takeoutPicker.launch(new String[]{"application/zip", "text/csv",
                        "text/comma-separated-values", "text/plain",
                        "application/octet-stream", "application/x-zip-compressed"}));
        findViewById(R.id.takeout_site).setOnClickListener(v -> startActivity(new Intent(
                Intent.ACTION_VIEW, Uri.parse("https://takeout.google.com/"))));

        searchBar = findViewById(R.id.search_bar);
        brandBar = findViewById(R.id.brand_bar);
        chipsScroll = findViewById(R.id.chips_scroll);
        findViewById(R.id.open_search).setOnClickListener(v -> openSearch());
        findViewById(R.id.voice_top).setOnClickListener(v -> startVoice());
        findViewById(R.id.voice_search).setOnClickListener(v -> startVoice());
        findViewById(R.id.close_search).setOnClickListener(v -> closeSearch());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (historyMode) {
                    showAccount();
                } else if (searchOpen) {
                    closeSearch();
                } else if (nav.getSelectedItemId() != R.id.nav_search) {
                    nav.setSelectedItemId(R.id.nav_search);
                } else {
                    finish();
                }
            }
        });
        searchInput = findViewById(R.id.search_input);
        progress = findViewById(R.id.progress);
        message = findViewById(R.id.message);
        swipe = findViewById(R.id.swipe);
        list = findViewById(R.id.list);
        channelsRow = findViewById(R.id.channels_row);

        final LinearLayoutManager lm = new LinearLayoutManager(this);
        list.setLayoutManager(lm);
        list.setAdapter(searchAdapter);
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull final RecyclerView rv, final int dx, final int dy) {
                final RecyclerView.Adapter<?> a = rv.getAdapter();
                if (dy <= 0 || a == null
                        || lm.findLastVisibleItemPosition() < a.getItemCount() - 4) {
                    return;
                }
                // Rolagem sem fim: busca/Em alta/Filmes e Inscrições
                if (feedMode) {
                    feedMore();
                } else if (!favMode && !accountMode && !historyMode) {
                    loadMore();
                }
            }
        });

        channelsRow.setLayoutManager(
                new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        channelsRow.setAdapter(channelsAdapter);

        findViewById(R.id.search_button).setOnClickListener(v -> searchTyped());
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || (event != null
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN)) {
                searchTyped();
                return true;
            }
            return false;
        });

        swipe.setOnRefreshListener(() -> {
            if (feedMode) {
                feedCache = null;
                loadFeed();
            } else if (favMode) {
                swipe.setRefreshing(false);
                showFavorites();
            } else {
                swipe.setRefreshing(false);
                if (lastQueryText != null) {
                    search(lastQueryText);
                } else if (lastChipQuery != null) {
                    search(lastChipQuery);
                }
            }
        });

        nav = findViewById(R.id.bottom_nav);
        nav.setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.nav_subscriptions) {
                showFeed();
            } else if (item.getItemId() == R.id.nav_favorites) {
                showFavorites();
            } else if (item.getItemId() == R.id.nav_account) {
                showAccount();
            } else {
                showSearch();
            }
            return true;
        });

        final ChipGroup chips = findViewById(R.id.chips);
        for (int i = 0; i < CATEGORIES.length; i++) {
            final Chip chip = (Chip) LayoutInflater.from(this)
                    .inflate(R.layout.chip_category, chips, false);
            chip.setId(View.generateViewId());
            chip.setText(com.kamarguinho.supertube.util.Lang.t(CATEGORIES[i][0]));
            chip.setTag(CATEGORIES[i][1]);
            chips.addView(chip);
            if (i == 0) {
                chip.setChecked(true);
            }
        }
        // Gêneros que aparecem dentro de "Filmes" e "Séries"
        genreScroll = findViewById(R.id.genre_scroll);
        final ChipGroup genres = findViewById(R.id.genre_chips);
        genreGroup = genres;
        genres.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            final Chip chip = group.findViewById(ids.get(0));
            if (chip != null) {
                lastChipQuery = (String) chip.getTag();
                search(lastChipQuery);
            }
        });

        chips.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            final Chip chip = group.findViewById(ids.get(0));
            if (chip != null) {
                closeSearch();
                lastChipQuery = (String) chip.getTag();
                final boolean movies = Movies.QUERY.equals(lastChipQuery);
                final boolean series = Series.QUERY.equals(lastChipQuery);
                final boolean music = Series.MUSIC.equals(lastChipQuery);
                final boolean kids = com.kamarguinho.supertube.data.Kids.QUERY.equals(lastChipQuery);
                final boolean news = com.kamarguinho.supertube.data.News.QUERY
                        .equals(lastChipQuery);
                final boolean live = com.kamarguinho.supertube.data.Live.QUERY
                        .equals(lastChipQuery);
                genreScroll.setVisibility(movies || series || music || kids || news || live
                        ? View.VISIBLE : View.GONE);
                if (live) {
                    fillLiveRegions();
                    return;
                }
                if (news) {
                    fillNewsTopics();
                    return;
                }
                if (kids) {
                    fillKidsGenres();
                    return;
                }
                if (music) {
                    fillMusicGenres();
                    return;
                }
                if (movies || series) {
                    // Monta os gêneros desta categoria; o primeiro ("Todos") já busca
                    fillGenres(movies);
                    return;
                }
                search(lastChipQuery);
            }
        });

        showSearch();
        lastChipQuery = CATEGORIES[0][1];
        search(lastChipQuery);

        // Procura atualização sozinho (no máximo 2 vezes por dia, sem incomodar)
        com.kamarguinho.supertube.update.Updater.checkAndPrompt(this, true);

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    // ---------- Miniplayer ----------

    private final android.os.Handler miniHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private String miniThumbUrl;

    private final Runnable miniTick = new Runnable() {
        @Override
        public void run() {
            updateMiniPlayer();
            updateSleepButton();
            miniHandler.postDelayed(this, 1000);
        }
    };

    /** Botão do timer mostra quanto falta: "Timer para dormir · 23 min". */
    private void updateSleepButton() {
        final TextView b = findViewById(R.id.sleep_timer);
        if (b == null) {
            return;
        }
        final String left = com.kamarguinho.supertube.player.SleepTimer.remaining(this);
        b.setText(left.isEmpty() ? getString(R.string.sleep_title)
                : getString(R.string.sleep_title) + " \u00b7 " + left);
    }

    /**
     * Arrastar a telinha: segue o dedo, fica dentro da tela, encosta no lado mais perto ao
     * soltar e lembra o lugar. Um toque sem arrastar abre o player grande.
     */
    private final class MiniDrag implements View.OnTouchListener {
        private final View card;
        private final int slop;
        private float downX;
        private float downY;
        private float startTx;
        private float startTy;
        private boolean dragging;

        MiniDrag(final View card) {
            this.card = card;
            this.slop = android.view.ViewConfiguration.get(MainActivity.this)
                    .getScaledTouchSlop();
        }

        @Override
        public boolean onTouch(final View v, final android.view.MotionEvent e) {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = e.getRawX();
                    downY = e.getRawY();
                    startTx = card.getTranslationX();
                    startTy = card.getTranslationY();
                    dragging = false;
                    card.animate().cancel();
                    return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    final float dx = e.getRawX() - downX;
                    final float dy = e.getRawY() - downY;
                    if (!dragging && Math.hypot(dx, dy) > slop) {
                        dragging = true;
                    }
                    if (dragging) {
                        card.setTranslationX(clampX(startTx + dx));
                        card.setTranslationY(clampY(startTy + dy));
                    }
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                    if (!dragging) {
                        openFullPlayer();
                        return true;
                    }
                    // Encosta no lado esquerdo ou direito, o que estiver mais perto
                    final float minX = clampX(-Float.MAX_VALUE);
                    final float tx = card.getTranslationX() < minX / 2 ? minX : 0f;
                    card.animate().translationX(tx).setDuration(180).start();
                    saveMiniPosition(tx == 0f ? 1f : 0f, card.getTranslationY());
                    return true;
                case android.view.MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    return true;
                default:
                    return false;
            }
        }
    }

    /** A telinha começa embaixo à direita; translação negativa leva para esquerda/cima. */
    private float clampX(final float tx) {
        final View card = findViewById(R.id.mini_player);
        final View parent = (View) card.getParent();
        final float margin = 12 * getResources().getDisplayMetrics().density;
        final float min = -(parent.getWidth() - card.getWidth() - 2 * margin);
        return Math.max(Math.min(tx, 0f), Math.min(0f, min));
    }

    private float clampY(final float ty) {
        final View card = findViewById(R.id.mini_player);
        final View parent = (View) card.getParent();
        final float margin = 12 * getResources().getDisplayMetrics().density;
        final float min = -(parent.getHeight() - card.getHeight() - 2 * margin);
        return Math.max(Math.min(ty, 0f), Math.min(0f, min));
    }

    private void saveMiniPosition(final float side, final float ty) {
        final View card = findViewById(R.id.mini_player);
        final View parent = (View) card.getParent();
        final float range = Math.max(1f, parent.getHeight() - card.getHeight());
        getSharedPreferences("mini_player", MODE_PRIVATE).edit()
                .putFloat("side", side).putFloat("y", -ty / range).apply();
    }

    private void restoreMiniPosition() {
        final View card = findViewById(R.id.mini_player);
        if (card.getWidth() == 0) {
            return;
        }
        final View parent = (View) card.getParent();
        final android.content.SharedPreferences p =
                getSharedPreferences("mini_player", MODE_PRIVATE);
        final float side = p.getFloat("side", 1f);
        final float y = p.getFloat("y", 0f);
        final float range = Math.max(1f, parent.getHeight() - card.getHeight());
        card.setTranslationX(side >= 0.5f ? 0f : clampX(-Float.MAX_VALUE));
        card.setTranslationY(clampY(-y * range));
    }

    private void setupMiniPlayer() {
        // Toque abre o player grande; arrastar leva a telinha para qualquer lugar da tela
        final View card = findViewById(R.id.mini_player);
        final View.OnTouchListener drag = new MiniDrag(card);
        card.setOnTouchListener(drag);
        findViewById(R.id.mini_video).setOnTouchListener(drag);
        findViewById(R.id.mini_thumb).setOnTouchListener(drag);
        // Quando a telinha aparece, volta para o último lugar onde você deixou
        card.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) {
                restoreMiniPosition();
            }
        });
        findViewById(R.id.mini_play).setOnClickListener(v -> {
            final com.google.android.exoplayer2.ExoPlayer p =
                    com.kamarguinho.supertube.player.PlayerService.peekPlayer();
            if (p != null) {
                if (p.isPlaying()) {
                    p.pause();
                } else {
                    p.play();
                }
                updateMiniPlayer();
            }
        });
        findViewById(R.id.mini_close).setOnClickListener(v -> {
            final com.google.android.exoplayer2.ExoPlayer p =
                    com.kamarguinho.supertube.player.PlayerService.peekPlayer();
            if (p != null) {
                p.pause();
                p.stop();
                p.clearMediaItems();
            }
            detachMini();
            findViewById(R.id.mini_player).setVisibility(View.GONE);
        });
    }

    /** Solta o player do vídeo pequeno (para o player grande poder usá-lo). */
    private void detachMini() {
        final com.google.android.exoplayer2.ui.StyledPlayerView v = findViewById(R.id.mini_video);
        if (v.getPlayer() != null) {
            v.setPlayer(null);
        }
    }

    /** Volta para o player grande, sem recarregar o vídeo. */
    private void openFullPlayer() {
        detachMini();
        startActivity(new android.content.Intent(this, PlayerActivity.class));
        overridePendingTransition(R.anim.slide_up_in, R.anim.stay);
    }

    private void updateMiniPlayer() {
        final View mini = findViewById(R.id.mini_player);
        final com.google.android.exoplayer2.ExoPlayer p =
                com.kamarguinho.supertube.player.PlayerService.peekPlayer();
        final String url = com.kamarguinho.supertube.player.PlayerService.nowUrl;
        if (p == null || url == null || p.getMediaItemCount() == 0
                || p.getPlaybackState() == com.google.android.exoplayer2.Player.STATE_IDLE) {
            detachMini();
            mini.setVisibility(View.GONE);
            return;
        }
        mini.setVisibility(View.VISIBLE);
        // Mostra o vídeo de verdade tocando no quadrinho
        final com.google.android.exoplayer2.ui.StyledPlayerView video = findViewById(R.id.mini_video);
        if (video.getPlayer() != p) {
            video.setPlayer(p);
        }
        final ImageView thumbView = findViewById(R.id.mini_thumb);
        final boolean audio = PlayerActivity.isAudioOnly();
        thumbView.setVisibility(audio ? View.VISIBLE : View.GONE);
        video.setVisibility(audio ? View.GONE : View.VISIBLE);
        final String thumb = com.kamarguinho.supertube.player.PlayerService.nowThumbnail;
        if (audio && thumb != null && !thumb.equals(miniThumbUrl)) {
            miniThumbUrl = thumb;
            Glide.with(this).load(thumb).into(thumbView);
        }
        ((ImageButton) findViewById(R.id.mini_play)).setImageResource(
                p.isPlaying() || p.getPlayWhenReady() ? R.drawable.ic_pause : R.drawable.ic_play);
        final long d = p.getDuration();
        ((ProgressBar) findViewById(R.id.mini_progress)).setProgress(d > 0
                ? (int) (1000 * p.getCurrentPosition() / d) : 0);
    }

    @Override
    protected void onPause() {
        super.onPause();
        miniHandler.removeCallbacks(miniTick);
        detachMini();
    }

    private long stoppedAt = 0;

    @Override
    protected void onStop() {
        super.onStop();
        stoppedAt = System.currentTimeMillis();
    }

    /** Voltou ao app depois de um tempo: o "Para você" traz vídeos novos. */
    @Override
    protected void onRestart() {
        super.onRestart();
        if (stoppedAt > 0 && System.currentTimeMillis() - stoppedAt > 10 * 60 * 1000L
                && com.kamarguinho.supertube.data.ForYou.QUERY.equals(lastChipQuery)
                && !(feedMode || favMode || accountMode || historyMode)) {
            search(lastChipQuery);
        }
    }

    @Override
    protected void onResume() {
        miniHandler.removeCallbacks(miniTick);
        miniHandler.post(miniTick);
        super.onResume();
        // Puxa as mudanças feitas na TV (ou em outro celular)
        syncNow(false);
        if (feedMode) {
            showFeed();
        } else if (favMode) {
            showFavorites();
        } else if (historyMode) {
            showHistory();
        } else if (searchAdapter.getItemCount() > 0) {
            // atualiza as barras vermelhas de progresso
            searchAdapter.notifyDataSetChanged();
        }
    }

    // ---------- Playlists ----------

    // ---------- Conta SuperTube ----------

    private void setupAccount() {
        findViewById(R.id.account_login).setOnClickListener(v -> loginDialog(false));
        findViewById(R.id.account_create).setOnClickListener(v -> loginDialog(true));
        findViewById(R.id.account_logout).setOnClickListener(v -> {
            com.kamarguinho.supertube.sync.Account.signOut(this);
            updateAccountUi();
        });
        findViewById(R.id.account_sync).setOnClickListener(v -> syncNow(true));
        findViewById(R.id.account_tv).setOnClickListener(v -> connectTvDialog());
        findViewById(R.id.account_forgot).setOnClickListener(v -> {
            final EditText input = new EditText(this);
            input.setHint(R.string.account_email);
            input.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    | android.text.InputType.TYPE_CLASS_TEXT);
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.account_forgot)
                    .setView(padded(input))
                    .setPositiveButton(android.R.string.ok, (d, w) -> Bg.run(() -> {
                        com.kamarguinho.supertube.sync.Account.resetPassword(
                                input.getText().toString());
                        return true;
                    }, toastCallback(getString(R.string.account_reset_sent))))
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        });
        com.kamarguinho.supertube.sync.Sync.setListener(this::refreshAfterSync);
        updateAccountUi();
    }

    private View padded(final View v) {
        final android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        final int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(v);
        return box;
    }

    private <T> Bg.Callback<T> toastCallback(final String okMessage) {
        return new Bg.Callback<T>() {
            @Override
            public void onResult(final T result) {
                android.widget.Toast.makeText(MainActivity.this, okMessage,
                        android.widget.Toast.LENGTH_LONG).show();
                updateAccountUi();
            }

            @Override
            public void onError(final Throwable error) {
                android.widget.Toast.makeText(MainActivity.this, error.getMessage(),
                        android.widget.Toast.LENGTH_LONG).show();
            }
        };
    }

    private void updateAccountUi() {
        final boolean configured = com.kamarguinho.supertube.sync.Account.configured();
        final boolean in = com.kamarguinho.supertube.sync.Account.loggedIn(this);
        final TextView status = findViewById(R.id.account_status);
        if (!configured) {
            status.setText(R.string.account_not_configured);
        } else if (in) {
            status.setText(getString(R.string.account_connected,
                    com.kamarguinho.supertube.sync.Account.email(this)));
        } else {
            status.setText(R.string.account_desc);
        }
        findViewById(R.id.account_out_box).setVisibility(configured && !in
                ? View.VISIBLE : View.GONE);
        findViewById(R.id.account_in_box).setVisibility(in ? View.VISIBLE : View.GONE);
        findViewById(R.id.account_forgot).setVisibility(configured && !in
                ? View.VISIBLE : View.GONE);
        findViewById(R.id.account_logout).setVisibility(in ? View.VISIBLE : View.GONE);
    }

    private void loginDialog(final boolean create) {
        final EditText email = new EditText(this);
        email.setHint(R.string.account_email);
        email.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        final EditText password = new EditText(this);
        password.setHint(R.string.account_password);
        password.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        final android.widget.LinearLayout box = (android.widget.LinearLayout) padded(email);
        box.addView(password);
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(create ? R.string.account_create : R.string.account_login)
                .setView(box)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    final String e = email.getText().toString();
                    final String pw = password.getText().toString();
                    Bg.run(() -> {
                        if (create) {
                            com.kamarguinho.supertube.sync.Account.signUp(this, e, pw);
                        } else {
                            com.kamarguinho.supertube.sync.Account.signIn(this, e, pw);
                        }
                        return true;
                    }, new Bg.Callback<Boolean>() {
                        @Override
                        public void onResult(final Boolean ok) {
                            updateAccountUi();
                            syncNow(true);
                        }

                        @Override
                        public void onError(final Throwable error) {
                            android.widget.Toast.makeText(MainActivity.this, error.getMessage(),
                                    android.widget.Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void connectTvDialog() {
        final EditText code = new EditText(this);
        code.setHint(R.string.account_tv_code_hint);
        code.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.account_connect_tv)
                .setView(padded(code))
                .setPositiveButton(android.R.string.ok, (d, w) -> Bg.run(() -> {
                    com.kamarguinho.supertube.sync.Account.approveTv(this,
                            code.getText().toString());
                    return true;
                }, toastCallback(getString(R.string.account_tv_connected))))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void syncNow(final boolean showToast) {
        com.kamarguinho.supertube.sync.Sync.syncAll(this, new Bg.Callback<Integer>() {
            @Override
            public void onResult(final Integer received) {
                if (showToast && com.kamarguinho.supertube.sync.Account.loggedIn(
                        MainActivity.this)) {
                    android.widget.Toast.makeText(MainActivity.this, R.string.account_synced,
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(final Throwable error) {
                if (showToast) {
                    android.widget.Toast.makeText(MainActivity.this, error.getMessage(),
                            android.widget.Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    /** Chegaram dados de outro aparelho: atualiza a tela aberta. */
    private void refreshAfterSync() {
        feedCache = null;
        if (feedMode) {
            showFeed();
        } else if (favMode) {
            showFavorites();
        } else if (historyMode) {
            showHistory();
        }
    }

    // ---------- Histórico ----------

    private void showHistory() {
        resetModes();
        historyMode = true;
        historyHeader.setVisibility(View.VISIBLE);
        ((com.google.android.material.button.MaterialButton) findViewById(R.id.history_pause))
                .setText(History.isPaused(this) ? R.string.history_resume
                        : R.string.history_pause);
        list.setAdapter(historyAdapter);
        final List<StreamInfoItem> items = History.asItems(this);
        historyAdapter.set(items);
        if (items.isEmpty()) {
            message.setText(R.string.history_empty);
            message.setVisibility(View.VISIBLE);
        }
    }

    /** Volta a tela ao estado comum antes de trocar de aba. */
    private void resetModes() {
        feedMode = false;
        favMode = false;
        accountMode = false;
        historyMode = false;
        historyHeader.setVisibility(View.GONE);
        accountPanel.setVisibility(View.GONE);
        swipe.setVisibility(View.VISIBLE);
        channelsRow.setVisibility(View.GONE);
        searchBar.setVisibility(View.GONE);
        brandBar.setVisibility(View.VISIBLE);
        chipsScroll.setVisibility(View.GONE);
        genreScroll.setVisibility(View.GONE);
        swipe.setRefreshing(false);
        progress.setVisibility(View.GONE);
        message.setVisibility(View.GONE);
    }

    // ---------- Favoritos ----------

    private void showFavorites() {
        resetModes();
        favMode = true;
        list.setAdapter(favoritesAdapter);
        final List<StreamInfoItem> items = favorites.asItems();
        favoritesAdapter.set(items);
        if (items.isEmpty()) {
            message.setText(R.string.no_favorites);
            message.setVisibility(View.VISIBLE);
        }
        fillTitlesInBackground();
    }

    /** Vídeos importados do Takeout chegam só com o ID: busca os títulos aos poucos. */
    private void fillTitlesInBackground() {
        if (fillingTitles) {
            return;
        }
        boolean pending = false;
        for (final Favorites.Video v : favorites.all()) {
            if (Importer.PENDING_TITLE.equals(v.title)) {
                pending = true;
                break;
            }
        }
        if (!pending) {
            return;
        }
        fillingTitles = true;
        Bg.run(() -> Importer.fillMissingTitles(this, 40), new Bg.Callback<Integer>() {
            @Override
            public void onResult(final Integer done) {
                fillingTitles = false;
                if (favMode) {
                    favoritesAdapter.set(favorites.asItems());
                    if (done > 0) {
                        fillTitlesInBackground();
                    }
                }
            }

            @Override
            public void onError(final Throwable error) {
                fillingTitles = false;
            }
        });
    }

    // ---------- Conta / importação ----------

    private void showAccount() {
        resetModes();
        accountMode = true;
        swipe.setVisibility(View.GONE);
        accountPanel.setVisibility(View.VISIBLE);
    }

    private void googleLogin() {
        importProgress.setVisibility(View.VISIBLE);
        importStatus.setText(R.string.importing);
        final AuthorizationRequest request = AuthorizationRequest.builder()
                .setRequestedScopes(Collections.singletonList(new Scope(YOUTUBE_READONLY)))
                .build();
        Identity.getAuthorizationClient(this).authorize(request)
                .addOnSuccessListener(result -> {
                    if (result.hasResolution()) {
                        final PendingIntent pi = result.getPendingIntent();
                        if (pi != null) {
                            googleAuthLauncher.launch(
                                    new IntentSenderRequest.Builder(pi.getIntentSender()).build());
                            return;
                        }
                    }
                    importWithToken(result.getAccessToken());
                })
                .addOnFailureListener(e -> {
                    importProgress.setVisibility(View.GONE);
                    importStatus.setText(getString(R.string.login_not_configured,
                            Images.errorMessage(e)));
                });
    }

    private void importWithToken(final String token) {
        if (token == null) {
            importProgress.setVisibility(View.GONE);
            importStatus.setText(getString(R.string.login_not_configured, "sem token"));
            return;
        }
        importProgress.setVisibility(View.VISIBLE);
        importStatus.setText(R.string.importing);
        Bg.run(() -> Importer.importFromAccount(this, token), importCallback());
    }

    private void importTakeout(final Uri uri) {
        importProgress.setVisibility(View.VISIBLE);
        importStatus.setText(R.string.importing);
        Bg.run(() -> Importer.importTakeout(this, uri), importCallback());
    }

    private Bg.Callback<Importer.Result> importCallback() {
        return new Bg.Callback<Importer.Result>() {
            @Override
            public void onResult(final Importer.Result r) {
                importProgress.setVisibility(View.GONE);
                feedCache = null;
                if (r.channelsFound == 0 && r.videosFound == 0) {
                    importStatus.setText(R.string.import_nothing);
                } else {
                    importStatus.setText(getString(R.string.import_result, r.channelsAdded,
                            r.channelsFound, r.videosAdded, r.videosFound)
                            + (r.playlistsImported > 0 ? getString(
                            R.string.import_playlists_extra, r.playlistsImported) : ""));
                }
            }

            @Override
            public void onError(final Throwable error) {
                importProgress.setVisibility(View.GONE);
                importStatus.setText(getString(R.string.error_prefix,
                        Images.errorMessage(error)));
            }
        };
    }

    // ---------- Busca ----------

    private void showSearch() {
        resetModes();
        searchBar.setVisibility(searchOpen ? View.VISIBLE : View.GONE);
        brandBar.setVisibility(searchOpen ? View.GONE : View.VISIBLE);
        chipsScroll.setVisibility(View.VISIBLE);
        genreScroll.setVisibility(lastChipQuery != null
                && (lastChipQuery.startsWith(Movies.QUERY)
                || lastChipQuery.startsWith(com.kamarguinho.supertube.data.Kids.QUERY)
                || lastChipQuery.startsWith(com.kamarguinho.supertube.data.News.QUERY)
                || lastChipQuery.startsWith(com.kamarguinho.supertube.data.Live.QUERY)
                || lastChipQuery.startsWith(Series.QUERY)
                || lastChipQuery.startsWith(Series.MUSIC)) ? View.VISIBLE : View.GONE);
        list.setAdapter(searchAdapter);
        if (searchAdapter.getItemCount() == 0) {
            message.setText(R.string.search_hint_message);
            message.setVisibility(View.VISIBLE);
        } else {
            message.setVisibility(View.GONE);
        }
    }

    private void openSearch() {
        if (nav.getSelectedItemId() != R.id.nav_search) {
            nav.setSelectedItemId(R.id.nav_search);
        }
        searchOpen = true;
        brandBar.setVisibility(View.GONE);
        searchBar.setVisibility(View.VISIBLE);
        searchInput.requestFocus();
        showSearchIdeas();
        final InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) {
            imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    /** Chips com buscas do mesmo gênero/canal do último vídeo assistido. */
    private void showSearchIdeas() {
        final com.google.android.material.chip.ChipGroup group = findViewById(R.id.search_ideas);
        group.removeAllViews();
        final java.util.List<String> ideas =
                com.kamarguinho.supertube.data.AutoPlay.ideas(this);
        for (final String idea : ideas) {
            final com.google.android.material.chip.Chip chip =
                    (com.google.android.material.chip.Chip) getLayoutInflater()
                            .inflate(R.layout.chip_category, group, false);
            chip.setText(idea);
            chip.setCheckable(false);
            chip.setOnClickListener(v -> {
                searchInput.setText(idea);
                searchInput.setSelection(searchInput.length());
                hideKeyboard();
                search(idea);
            });
            group.addView(chip);
        }
        findViewById(R.id.search_ideas_scroll)
                .setVisibility(ideas.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void updateAutoplayButton() {
        ((com.google.android.material.button.MaterialButton) findViewById(R.id.autoplay_toggle))
                .setText(com.kamarguinho.supertube.data.AutoPlay.enabled(this)
                        ? R.string.autoplay_on : R.string.autoplay_off);
    }

    private void closeSearch() {
        if (!searchOpen) {
            return;
        }
        searchOpen = false;
        findViewById(R.id.search_ideas_scroll).setVisibility(View.GONE);
        hideKeyboard();
        searchBar.setVisibility(View.GONE);
        brandBar.setVisibility(View.VISIBLE);
    }

    private void searchTyped() {
        final String q = searchInput.getText().toString().trim();
        if (!q.isEmpty()) {
            search(q);
        }
    }

    /** Estilos de Música: cada um lista playlists com as músicas separadas. */
    private void fillMusicGenres() {
        genreGroup.setOnCheckedStateChangeListener(null);
        genreGroup.removeAllViews();
        for (int i = 0; i <= Series.musicGenres().length; i++) {
            final Chip chip = (Chip) LayoutInflater.from(this)
                    .inflate(R.layout.chip_category, genreGroup, false);
            chip.setId(View.generateViewId());
            if (i == 0) {
                chip.setText(R.string.music_all);
                chip.setTag(Series.MUSIC);
            } else {
                chip.setText(com.kamarguinho.supertube.util.Lang.t(Series.musicGenres()[i - 1][0]));
                chip.setTag(Series.musicQuery(Series.musicGenres()[i - 1][0]));
            }
            genreGroup.addView(chip);
            if (i == 0) {
                chip.setChecked(true);
            }
        }
        genreGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            final Chip chip = group.findViewById(ids.get(0));
            if (chip != null) {
                lastChipQuery = (String) chip.getTag();
                search(lastChipQuery);
            }
        });
        lastChipQuery = Series.MUSIC;
        search(lastChipQuery);
    }

    /** Áreas da categoria Infantil (Minecraft, Roblox, LEGO, Desenhar...). */
    /** Ao vivo: "Todos" e uma região por chip (Brasil, EUA, América Latina, Irlanda...). */
    private void fillLiveRegions() {
        final String[][] regions = com.kamarguinho.supertube.data.Live.REGIONS;
        genreGroup.setOnCheckedStateChangeListener(null);
        genreGroup.removeAllViews();
        for (int i = 0; i <= regions.length; i++) {
            final Chip chip = (Chip) LayoutInflater.from(this)
                    .inflate(R.layout.chip_category, genreGroup, false);
            chip.setId(View.generateViewId());
            if (i == 0) {
                chip.setText(R.string.all);
                chip.setTag(com.kamarguinho.supertube.data.Live.QUERY);
            } else {
                chip.setText(com.kamarguinho.supertube.util.Lang.t(regions[i - 1][0]));
                chip.setTag(com.kamarguinho.supertube.data.Live.regionQuery(regions[i - 1][0]));
            }
            genreGroup.addView(chip);
            if (i == 0) {
                chip.setChecked(true);
            }
        }
        genreGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            final Chip chip = group.findViewById(ids.get(0));
            if (chip != null) {
                lastChipQuery = (String) chip.getTag();
                search(lastChipQuery);
            }
        });
        lastChipQuery = com.kamarguinho.supertube.data.Live.QUERY;
        search(lastChipQuery);
    }

    /** Notícias: primeiro o país (toque para trocar), depois um chip por assunto. */
    private void fillNewsTopics() {
        final String[][] topics = com.kamarguinho.supertube.data.News.TOPICS;
        genreGroup.setOnCheckedStateChangeListener(null);
        genreGroup.removeAllViews();
        final Chip country = (Chip) LayoutInflater.from(this)
                .inflate(R.layout.chip_category, genreGroup, false);
        country.setId(View.generateViewId());
        country.setCheckable(false);
        country.setText("\uD83D\uDCCD " + com.kamarguinho.supertube.data.News.countryName()
                + "  \u25BE");
        country.setOnClickListener(v -> chooseNewsCountry());
        genreGroup.addView(country);
        for (int i = 0; i < topics.length; i++) {
            final Chip chip = (Chip) LayoutInflater.from(this)
                    .inflate(R.layout.chip_category, genreGroup, false);
            chip.setId(View.generateViewId());
            chip.setText(com.kamarguinho.supertube.util.Lang.t(topics[i][0]));
            chip.setTag(i == 0 ? com.kamarguinho.supertube.data.News.QUERY
                    : com.kamarguinho.supertube.data.News.topicQuery(topics[i][0]));
            genreGroup.addView(chip);
            if (i == 0) {
                chip.setChecked(true);
            }
        }
        genreGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            final Chip chip = group.findViewById(ids.get(0));
            if (chip != null && chip.getTag() != null) {
                lastChipQuery = (String) chip.getTag();
                search(lastChipQuery);
            }
        });
        lastChipQuery = com.kamarguinho.supertube.data.News.QUERY;
        search(lastChipQuery);
    }

    private void chooseNewsCountry() {
        final String[][] cs = com.kamarguinho.supertube.data.News.COUNTRIES;
        final String[] names = new String[cs.length];
        for (int i = 0; i < cs.length; i++) {
            names[i] = com.kamarguinho.supertube.util.Lang.t(cs[i][0]);
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.news_country)
                .setSingleChoiceItems(names, com.kamarguinho.supertube.data.News.country(),
                        (d, which) -> {
                            com.kamarguinho.supertube.data.News.setCountry(which);
                            d.dismiss();
                            fillNewsTopics();
                        })
                .show();
    }

    private void fillKidsGenres() {
        final String[][] source = com.kamarguinho.supertube.data.Kids.GENRES;
        genreGroup.setOnCheckedStateChangeListener(null);
        genreGroup.removeAllViews();
        for (int i = 0; i <= source.length; i++) {
            final Chip chip = (Chip) LayoutInflater.from(this)
                    .inflate(R.layout.chip_category, genreGroup, false);
            chip.setId(View.generateViewId());
            if (i == 0) {
                chip.setText(R.string.all);
                chip.setTag(com.kamarguinho.supertube.data.Kids.QUERY);
            } else {
                chip.setText(com.kamarguinho.supertube.util.Lang.t(source[i - 1][0]));
                chip.setTag(com.kamarguinho.supertube.data.Kids.genreQuery(source[i - 1][0]));
            }
            genreGroup.addView(chip);
            if (i == 0) {
                chip.setChecked(true);
            }
        }
        genreGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            final Chip chip = group.findViewById(ids.get(0));
            if (chip != null) {
                lastChipQuery = (String) chip.getTag();
                search(lastChipQuery);
            }
        });
        lastChipQuery = com.kamarguinho.supertube.data.Kids.QUERY;
        search(lastChipQuery);
    }

    /** Botões de gênero (Filmes ou Séries). */
    private void fillGenres(final boolean movies) {
        final String[][] source = movies ? Movies.GENRES : Series.GENRES;
        genreGroup.setOnCheckedStateChangeListener(null);
        genreGroup.removeAllViews();
        for (int i = 0; i <= source.length; i++) {
            final Chip chip = (Chip) LayoutInflater.from(this)
                    .inflate(R.layout.chip_category, genreGroup, false);
            chip.setId(View.generateViewId());
            if (i == 0) {
                chip.setText(movies ? R.string.movies_all : R.string.series_all);
                chip.setTag(movies ? Movies.QUERY : Series.QUERY);
            } else {
                chip.setText(com.kamarguinho.supertube.util.Lang.t(source[i - 1][0]));
                chip.setTag(movies ? Movies.genreQuery(source[i - 1][0])
                        : Series.genreQuery(source[i - 1][0]));
            }
            genreGroup.addView(chip);
            if (i == 0) {
                chip.setChecked(true);
            }
        }
        genreGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            final Chip chip = group.findViewById(ids.get(0));
            if (chip != null) {
                lastChipQuery = (String) chip.getTag();
                search(lastChipQuery);
            }
        });
        lastChipQuery = movies ? Movies.QUERY : Series.QUERY;
        search(lastChipQuery);
    }

    private void search(final String q) {
        hideKeyboard();
        final int token = ++searchToken;
        searchAdapter.clear();
        message.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        lastQueryText = q;
        seriesPager = null;
        if (q.startsWith(Series.QUERY) || q.startsWith(Series.MUSIC)) {
            // Séries: lista de séries (cada uma abre a página de episódios)
            final Series.Pager sp = Series.pagerFor(q);
            seriesPager = sp;
            searchPager = null;
            loadingMore = true;
            Bg.run(sp::next, new Bg.Callback<List<org.schabi.newpipe.extractor.playlist.PlaylistInfoItem>>() {
                @Override
                public void onResult(
                        final List<org.schabi.newpipe.extractor.playlist.PlaylistInfoItem> r) {
                    if (token != searchToken) {
                        return;
                    }
                    loadingMore = false;
                    searchAdapter.set(r);
                    if (feedMode || favMode || accountMode || historyMode) {
                        return;
                    }
                    progress.setVisibility(View.GONE);
                    if (r.isEmpty()) {
                        message.setText(R.string.no_results);
                        message.setVisibility(View.VISIBLE);
                    }
                }

                @Override
                public void onError(final Throwable error) {
                    if (token != searchToken) {
                        return;
                    }
                    loadingMore = false;
                    progress.setVisibility(View.GONE);
                    message.setText(getString(R.string.error_prefix,
                            Images.errorMessage(error)));
                    message.setVisibility(View.VISIBLE);
                }
            });
            return;
        }
        // Busca normal, "Em alta" ou "Filmes": todas sem fim (vão carregando ao rolar)
        final Pagers.Pager pager = Pagers.forQuery(q);
        searchPager = pager;
        loadingMore = true;
        Bg.run(pager::next, new Bg.Callback<List<StreamInfoItem>>() {
            @Override
            public void onResult(final List<StreamInfoItem> result) {
                if (token != searchToken) {
                    return;
                }
                loadingMore = false;
                searchAdapter.set(result);
                if (feedMode || favMode || accountMode || historyMode) {
                    return;
                }
                progress.setVisibility(View.GONE);
                if (result.isEmpty()) {
                    message.setText(R.string.no_results);
                    message.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onError(final Throwable error) {
                if (token != searchToken) {
                    return;
                }
                loadingMore = false;
                if (feedMode || favMode || accountMode || historyMode) {
                    return;
                }
                progress.setVisibility(View.GONE);
                message.setText(getString(R.string.error_prefix, Images.errorMessage(error)));
                message.setVisibility(View.VISIBLE);
            }
        });
    }

    private void loadMore() {
        final Series.Pager sp = seriesPager;
        if (sp != null) {
            if (loadingMore || !sp.hasMore()) {
                return;
            }
            loadingMore = true;
            final int token = searchToken;
            Bg.run(sp::next, new Bg.Callback<List<org.schabi.newpipe.extractor.playlist.PlaylistInfoItem>>() {
                @Override
                public void onResult(
                        final List<org.schabi.newpipe.extractor.playlist.PlaylistInfoItem> r) {
                    if (token == searchToken) {
                        loadingMore = false;
                        searchAdapter.add(r);
                    }
                }

                @Override
                public void onError(final Throwable error) {
                    if (token == searchToken) {
                        loadingMore = false;
                    }
                }
            });
            return;
        }
        final Pagers.Pager pager = searchPager;
        if (loadingMore || pager == null || !pager.hasMore()) {
            return;
        }
        loadingMore = true;
        final int token = searchToken;
        Bg.run(pager::next, new Bg.Callback<List<StreamInfoItem>>() {
            @Override
            public void onResult(final List<StreamInfoItem> result) {
                if (token != searchToken) {
                    return;
                }
                loadingMore = false;
                searchAdapter.add(result);
            }

            @Override
            public void onError(final Throwable error) {
                if (token == searchToken) {
                    loadingMore = false;
                }
            }
        });
    }

    /** Inscrições: vai carregando vídeos mais antigos dos canais ao rolar. */
    private void feedMore() {
        final Pagers.Pager pager = feedPager;
        if (feedLoading || pager == null || !pager.hasMore()) {
            return;
        }
        feedLoading = true;
        Bg.run(pager::next, new Bg.Callback<List<StreamInfoItem>>() {
            @Override
            public void onResult(final List<StreamInfoItem> result) {
                feedLoading = false;
                if (pager == feedPager) {
                    feedAdapter.add(result);
                    if (feedCache != null) {
                        feedCache.addAll(result);
                    }
                }
            }

            @Override
            public void onError(final Throwable error) {
                feedLoading = false;
            }
        });
    }

    private void hideKeyboard() {
        final InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) {
            imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        }
        searchInput.clearFocus();
    }

    // ---------- Inscrições ----------

    private void showFeed() {
        resetModes();
        feedMode = true;
        list.setAdapter(feedAdapter);
        final List<Subscriptions.Channel> channels = subscriptions.all();
        channelsAdapter.set(channels);
        channelsRow.setVisibility(channels.isEmpty() ? View.GONE : View.VISIBLE);

        if (channels.isEmpty()) {
            feedAdapter.clear();
            progress.setVisibility(View.GONE);
            message.setText(R.string.no_subscriptions);
            message.setVisibility(View.VISIBLE);
            return;
        }
        final String key = keyOf(channels);
        if (feedCache != null && key.equals(feedCacheKey)) {
            feedAdapter.set(feedCache);
            message.setVisibility(feedCache.isEmpty() ? View.VISIBLE : View.GONE);
            return;
        }
        loadFeed();
    }

    private void loadFeed() {
        final List<Subscriptions.Channel> channels = subscriptions.all();
        final String key = keyOf(channels);
        message.setVisibility(View.GONE);
        if (!swipe.isRefreshing()) {
            progress.setVisibility(View.VISIBLE);
        }
        final Pagers.Pager pager = new Pagers.FeedPager(channels);
        feedPager = pager;
        feedLoading = true;
        Bg.run(pager::next, new Bg.Callback<List<StreamInfoItem>>() {
            @Override
            public void onResult(final List<StreamInfoItem> result) {
                feedLoading = false;
                feedCache = result;
                feedCacheKey = key;
                if (!feedMode) {
                    return;
                }
                progress.setVisibility(View.GONE);
                swipe.setRefreshing(false);
                feedAdapter.set(result);
                if (result.isEmpty()) {
                    message.setText(R.string.feed_empty);
                    message.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onError(final Throwable error) {
                feedLoading = false;
                if (!feedMode) {
                    return;
                }
                progress.setVisibility(View.GONE);
                swipe.setRefreshing(false);
                message.setText(getString(R.string.error_prefix, Images.errorMessage(error)));
                message.setVisibility(View.VISIBLE);
            }
        });
    }

    private static String keyOf(final List<Subscriptions.Channel> channels) {
        final StringBuilder sb = new StringBuilder();
        for (final Subscriptions.Channel c : channels) {
            sb.append(c.url).append('|');
        }
        return sb.toString();
    }

    /** Fileira com as fotos dos canais inscritos. */
    static class ChannelRowAdapter extends RecyclerView.Adapter<ChannelRowAdapter.Holder> {
        private final List<Subscriptions.Channel> channels = new ArrayList<>();

        void set(final List<Subscriptions.Channel> list) {
            channels.clear();
            channels.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull final ViewGroup parent, final int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_channel_small, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull final Holder h, final int position) {
            final Subscriptions.Channel c = channels.get(position);
            h.name.setText(c.name);
            Glide.with(h.itemView).load(c.avatar)
                    .apply(RequestOptions.circleCropTransform())
                    .placeholder(R.color.thumb_placeholder).into(h.avatar);
            h.itemView.setOnClickListener(v ->
                    ChannelActivity.open(v.getContext(), c.serviceId, c.url));
        }

        @Override
        public int getItemCount() {
            return channels.size();
        }

        static class Holder extends RecyclerView.ViewHolder {
            final ImageView avatar;
            final TextView name;

            Holder(final View v) {
                super(v);
                avatar = v.findViewById(R.id.avatar);
                name = v.findViewById(R.id.name);
            }
        }
    }
}
