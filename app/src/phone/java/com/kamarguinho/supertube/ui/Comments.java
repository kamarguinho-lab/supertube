package com.kamarguinho.supertube.ui;

import android.app.Activity;
import android.text.Html;
import android.text.method.LinkMovementMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.kamarguinho.supertube.R;
import com.kamarguinho.supertube.comments.CommentsList;
import com.kamarguinho.supertube.util.Bg;
import com.kamarguinho.supertube.util.Images;

import org.schabi.newpipe.extractor.ListExtractor.InfoItemsPage;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.comments.CommentsInfo;
import org.schabi.newpipe.extractor.comments.CommentsInfoItem;
import org.schabi.newpipe.extractor.stream.Description;

import java.util.ArrayList;
import java.util.List;

/**
 * Comentários do vídeo, como no YouTube: um cartão embaixo da descrição com o primeiro
 * comentário e, ao tocar, a lista completa numa folha que sobe de baixo (com respostas).
 */
final class Comments {

    private final Activity activity;
    private final View card;
    private String url;
    private CommentsInfo info;
    private boolean failed;

    Comments(final Activity activity, final View card) {
        this.activity = activity;
        this.card = card;
        card.setOnClickListener(v -> openSheet());
    }

    /** Busca os comentários do vídeo novo e mostra o primeiro no cartão. */
    void load(final String videoUrl) {
        url = videoUrl;
        info = null;
        failed = false;
        card.setVisibility(View.GONE);
        if (videoUrl == null) {
            return;
        }
        Bg.run(() -> CommentsInfo.getInfo(videoUrl), new Bg.Callback<CommentsInfo>() {
            @Override
            public void onResult(final CommentsInfo result) {
                if (!videoUrl.equals(url) || activity.isFinishing()) {
                    return;
                }
                info = result;
                final List<CommentsInfoItem> items = result.getRelatedItems();
                final TextView title = card.findViewById(R.id.comments_title);
                final TextView preview = card.findViewById(R.id.comments_preview);
                final ImageView avatar = card.findViewById(R.id.comments_avatar);
                if (result.isCommentsDisabled()) {
                    title.setText(R.string.comments);
                    preview.setText(R.string.comments_disabled);
                    avatar.setVisibility(View.GONE);
                    card.setClickable(false);
                } else if (items.isEmpty()) {
                    failed = true;
                    return;
                } else {
                    title.setText(R.string.comments);
                    final CommentsInfoItem first = items.get(0);
                    preview.setText(CommentsList.text(first, false));
                    avatar.setVisibility(View.VISIBLE);
                    Glide.with(activity).load(Images.best(first.getUploaderAvatars()))
                            .apply(RequestOptions.circleCropTransform())
                            .placeholder(R.color.thumb_placeholder).into(avatar);
                    card.setClickable(true);
                }
                card.setVisibility(View.VISIBLE);
            }

            @Override
            public void onError(final Throwable error) {
                // Sem comentários (vídeo infantil, live, erro de rede): o cartão fica escondido
                if (videoUrl.equals(url)) {
                    failed = true;
                }
            }
        });
    }

    void openSheet() {
        final CommentsInfo ci = info;
        if (ci == null || ci.isCommentsDisabled()) {
            android.widget.Toast.makeText(activity, ci != null ? R.string.comments_disabled
                    : failed ? R.string.comments_none : R.string.loading_short, android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        final BottomSheetDialog sheet = new BottomSheetDialog(activity);
        final View root = LayoutInflater.from(activity).inflate(R.layout.sheet_comments, null);
        sheet.setContentView(root);
        final RecyclerView list = root.findViewById(R.id.comments_list);
        final ProgressBar loading = root.findViewById(R.id.comments_loading);
        root.findViewById(R.id.comments_close).setOnClickListener(v -> sheet.dismiss());
        CommentsList.attach(activity, list, loading, ci, false);
        final BottomSheetBehavior<?> behavior = sheet.getBehavior();
        behavior.setPeekHeight((int) (activity.getResources().getDisplayMetrics()
                .heightPixels * 0.7f));
        behavior.setSkipCollapsed(false);
        sheet.show();
    }

}
