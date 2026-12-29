package com.kamarguinho.supertube.comments;

import android.app.Activity;
import android.text.Html;
import android.text.method.LinkMovementMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.kamarguinho.supertube.R;
import com.kamarguinho.supertube.util.Bg;
import com.kamarguinho.supertube.util.Images;

import org.schabi.newpipe.extractor.ListExtractor.InfoItemsPage;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.comments.CommentsInfo;
import org.schabi.newpipe.extractor.comments.CommentsInfoItem;
import org.schabi.newpipe.extractor.stream.Description;

import java.util.ArrayList;
import java.util.List;

/** Lista de comentários (com respostas), usada no celular e na TV. */
public final class CommentsList {

    private CommentsList() {
    }

    /** Liga a lista: carrega mais comentários sozinha quando chega perto do fim. */
    public static Adapter attach(final Activity activity, final RecyclerView list,
                                 final View loading, final CommentsInfo ci, final boolean tv) {
        final LinearLayoutManager lm = new LinearLayoutManager(activity);
        list.setLayoutManager(lm);
        final Adapter adapter = new Adapter(activity, ci, tv);
        adapter.addTop(ci.getRelatedItems());
        list.setAdapter(adapter);
        final Page[] next = {ci.getNextPage()};
        final boolean[] busy = {false};
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull final RecyclerView rv, final int dx, final int dy) {
                if (busy[0] || next[0] == null
                        || lm.findLastVisibleItemPosition() < adapter.getItemCount() - 5) {
                    return;
                }
                busy[0] = true;
                if (loading != null) {
                    loading.setVisibility(View.VISIBLE);
                }
                final Page page = next[0];
                Bg.run(() -> CommentsInfo.getMoreItems(ci, page),
                        new Bg.Callback<InfoItemsPage<CommentsInfoItem>>() {
                            @Override
                            public void onResult(final InfoItemsPage<CommentsInfoItem> r) {
                                busy[0] = false;
                                if (loading != null) {
                                    loading.setVisibility(View.GONE);
                                }
                                next[0] = r.hasNextPage() ? r.getNextPage() : null;
                                adapter.addTop(r.getItems());
                            }

                            @Override
                            public void onError(final Throwable error) {
                                busy[0] = false;
                                if (loading != null) {
                                    loading.setVisibility(View.GONE);
                                }
                            }
                        });
            }
        });
        return adapter;
    }

    public static CharSequence text(final CommentsInfoItem c, final boolean html) {
        final Description d = c.getCommentText();
        if (d == null) {
            return "";
        }
        if (d.type() == Description.Type.HTML) {
            final CharSequence s = Html.fromHtml(d.content(), Html.FROM_HTML_MODE_COMPACT);
            return html ? s : s.toString().trim();
        }
        return d.content();
    }

    /** Uma linha da lista: comentário principal, resposta, ou botão "ver respostas". */
    private static final class Row {
        final CommentsInfoItem item;
        final boolean reply;
        final CommentsInfoItem repliesOf; // botão "N respostas" deste comentário
        boolean opened;
        boolean busy;

        Row(final CommentsInfoItem item, final boolean reply, final CommentsInfoItem repliesOf) {
            this.item = item;
            this.reply = reply;
            this.repliesOf = repliesOf;
        }
    }

    public static final class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final Activity activity;
        private final CommentsInfo ci;
        private final boolean tv;
        private final List<Row> rows = new ArrayList<>();

        public Adapter(final Activity activity, final CommentsInfo ci, final boolean tv) {
            this.activity = activity;
            this.ci = ci;
            this.tv = tv;
        }

        public void addTop(final List<CommentsInfoItem> items) {
            final int start = rows.size();
            for (final CommentsInfoItem c : items) {
                rows.add(new Row(c, false, null));
                if (c.getReplyCount() > 0 && c.getReplies() != null) {
                    rows.add(new Row(null, false, c));
                }
            }
            notifyItemRangeInserted(start, rows.size() - start);
        }

        @Override
        public int getItemViewType(final int position) {
            return rows.get(position).repliesOf != null ? 1 : 0;
        }

        @Override
        public int getItemCount() {
            return rows.size();
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull final ViewGroup parent,
                                                          final int viewType) {
            final LayoutInflater inf = LayoutInflater.from(parent.getContext());
            final View v = viewType == 1
                    ? inf.inflate(R.layout.item_comment_replies, parent, false)
                    : inf.inflate(R.layout.item_comment, parent, false);
            if (tv) {
                // Na TV cada linha recebe foco (setas do controle) e fica destacada
                v.setFocusable(true);
                v.setFocusableInTouchMode(false);
                v.setOnFocusChangeListener((x, has) ->
                        x.setBackgroundColor(has ? 0x33FFFFFF : 0x00000000));
                if (viewType == 0) {
                    v.setClickable(true);
                }
            }
            return new RecyclerView.ViewHolder(v) { };
        }

        @Override
        public void onBindViewHolder(@NonNull final RecyclerView.ViewHolder h, final int pos) {
            final Row row = rows.get(pos);
            final View v = h.itemView;
            final float dp = v.getResources().getDisplayMetrics().density;
            if (row.repliesOf != null) {
                final TextView t = (TextView) v;
                t.setText(row.busy ? activity.getString(R.string.loading_short)
                        : row.opened ? activity.getString(R.string.comments_hide_replies)
                        : activity.getResources().getQuantityString(R.plurals.comments_replies,
                        row.repliesOf.getReplyCount(), row.repliesOf.getReplyCount()));
                t.setOnClickListener(x -> toggleReplies(h.getBindingAdapterPosition()));
                return;
            }
            final CommentsInfoItem c = row.item;
            v.setPaddingRelative((int) ((row.reply ? 56 : 16) * dp), v.getPaddingTop(),
                    v.getPaddingEnd(), v.getPaddingBottom());
            final ImageView avatar = v.findViewById(R.id.c_avatar);
            final int size = (int) ((row.reply ? 26 : 36) * dp);
            avatar.getLayoutParams().width = size;
            avatar.getLayoutParams().height = size;
            Glide.with(activity).load(Images.best(c.getUploaderAvatars()))
                    .apply(RequestOptions.circleCropTransform())
                    .placeholder(R.color.thumb_placeholder).into(avatar);
            String head = c.getUploaderName() == null ? "" : c.getUploaderName();
            if (c.getTextualUploadDate() != null) {
                head += "  \u00b7  " + c.getTextualUploadDate();
            }
            if (c.isEdited()) {
                head += " " + activity.getString(R.string.comments_edited);
            }
            ((TextView) v.findViewById(R.id.c_head)).setText(head);
            final TextView pinned = v.findViewById(R.id.c_pinned);
            pinned.setVisibility(c.isPinned() ? View.VISIBLE : View.GONE);
            final TextView body = v.findViewById(R.id.c_text);
            body.setText(text(c, true));
            if (!tv) {
                body.setMovementMethod(LinkMovementMethod.getInstance());
            }
            final String likes = c.getTextualLikeCount() != null
                    && !c.getTextualLikeCount().isEmpty() ? c.getTextualLikeCount()
                    : c.getLikeCount() > 0 ? formatCount(c.getLikeCount()) : "";
            ((TextView) v.findViewById(R.id.c_likes)).setText(likes);
            v.findViewById(R.id.c_heart).setVisibility(
                    c.isHeartedByUploader() ? View.VISIBLE : View.GONE);
        }

        static String formatCount(final long n) {
            if (n >= 1_000_000) {
                return String.format(java.util.Locale.ROOT, "%.1fM", n / 1_000_000f)
                        .replace(".0M", "M");
            }
            if (n >= 1_000) {
                return String.format(java.util.Locale.ROOT, "%.1fK", n / 1_000f)
                        .replace(".0K", "K");
            }
            return String.valueOf(n);
        }

        private void toggleReplies(final int pos) {
            if (pos < 0) {
                return;
            }
            final Row btn = rows.get(pos);
            if (btn.busy) {
                return;
            }
            if (btn.opened) {
                int n = 0;
                while (pos + 1 < rows.size() && rows.get(pos + 1).reply) {
                    rows.remove(pos + 1);
                    n++;
                }
                btn.opened = false;
                notifyItemRangeRemoved(pos + 1, n);
                notifyItemChanged(pos);
                return;
            }
            btn.busy = true;
            notifyItemChanged(pos);
            final CommentsInfoItem parent = btn.repliesOf;
            Bg.run(() -> loadAllReplies(parent.getReplies()),
                    new Bg.Callback<List<CommentsInfoItem>>() {
                        @Override
                        public void onResult(final List<CommentsInfoItem> replies) {
                            btn.busy = false;
                            final int p = rows.indexOf(btn);
                            if (p < 0) {
                                return;
                            }
                            btn.opened = true;
                            final List<Row> add = new ArrayList<>();
                            for (final CommentsInfoItem r : replies) {
                                add.add(new Row(r, true, null));
                            }
                            rows.addAll(p + 1, add);
                            notifyItemChanged(p);
                            notifyItemRangeInserted(p + 1, add.size());
                        }

                        @Override
                        public void onError(final Throwable error) {
                            btn.busy = false;
                            final int p = rows.indexOf(btn);
                            if (p >= 0) {
                                notifyItemChanged(p);
                            }
                        }
                    });
        }

        /** Até 5 páginas de respostas (o suficiente para quase todos os comentários). */
        private List<CommentsInfoItem> loadAllReplies(final Page first) throws Exception {
            final List<CommentsInfoItem> out = new ArrayList<>();
            Page page = first;
            for (int i = 0; i < 5 && page != null; i++) {
                final InfoItemsPage<CommentsInfoItem> r = CommentsInfo.getMoreItems(ci, page);
                out.addAll(r.getItems());
                page = r.hasNextPage() ? r.getNextPage() : null;
            }
            return out;
        }
    }
}
