package com.kamarguinho.supertube.tv;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.kamarguinho.supertube.R;
import com.kamarguinho.supertube.comments.CommentsList;
import com.kamarguinho.supertube.util.Bg;

import org.schabi.newpipe.extractor.comments.CommentsInfo;

/**
 * Comentários na TV: painel do lado direito da tela, o vídeo continua aparecendo à
 * esquerda. Setas para cima/baixo rolam, OK em "N respostas" abre as respostas,
 * Voltar fecha.
 */
final class TvComments {

    private TvComments() {
    }

    static void open(final Activity activity, final String url) {
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.tv_comments);
        final Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setGravity(Gravity.END);
            w.setLayout((int) (activity.getResources().getDisplayMetrics().widthPixels * 0.45f),
                    WindowManager.LayoutParams.MATCH_PARENT);
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        final RecyclerView list = dialog.findViewById(R.id.tvc_list);
        final View loading = dialog.findViewById(R.id.tvc_loading);
        final TextView message = dialog.findViewById(R.id.tvc_message);
        dialog.show();
        Bg.run(() -> CommentsInfo.getInfo(url), new Bg.Callback<CommentsInfo>() {
            @Override
            public void onResult(final CommentsInfo ci) {
                if (!dialog.isShowing()) {
                    return;
                }
                loading.setVisibility(View.GONE);
                if (ci.isCommentsDisabled() || ci.getRelatedItems().isEmpty()) {
                    message.setText(ci.isCommentsDisabled() ? R.string.comments_disabled
                            : R.string.comments_none);
                    message.setVisibility(View.VISIBLE);
                    return;
                }
                CommentsList.attach(activity, list, loading, ci, true);
                list.post(() -> {
                    final RecyclerView.ViewHolder first = list.findViewHolderForAdapterPosition(0);
                    if (first != null) {
                        first.itemView.requestFocus();
                    } else {
                        list.requestFocus();
                    }
                });
            }

            @Override
            public void onError(final Throwable error) {
                if (!dialog.isShowing()) {
                    return;
                }
                loading.setVisibility(View.GONE);
                message.setText(R.string.comments_none);
                message.setVisibility(View.VISIBLE);
            }
        });
    }
}
