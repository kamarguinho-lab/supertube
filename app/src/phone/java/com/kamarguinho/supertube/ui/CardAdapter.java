package com.kamarguinho.supertube.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.kamarguinho.supertube.R;
import com.kamarguinho.supertube.util.Images;

import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayList;
import java.util.List;

/** Fileira de cartões pequenos (usada nos "Mais vídeos" da tela cheia). */
class CardAdapter extends RecyclerView.Adapter<CardAdapter.Holder> {

    interface OnClick {
        void onClick(StreamInfoItem item);
    }

    private final List<StreamInfoItem> items = new ArrayList<>();
    private final OnClick onClick;

    CardAdapter(final OnClick onClick) {
        this.onClick = onClick;
    }

    void set(final List<StreamInfoItem> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull final ViewGroup parent, final int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_card_small, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull final Holder h, final int position) {
        final StreamInfoItem item = items.get(position);
        h.title.setText(item.getName());
        h.subtitle.setText(item.getUploaderName());
        final String d = item.getDuration() > 0 ? Images.duration(item.getDuration()) : "";
        h.duration.setText(d);
        h.duration.setVisibility(d.isEmpty() ? View.GONE : View.VISIBLE);
        Glide.with(h.thumb).load(Images.best(item.getThumbnails())).into(h.thumb);
        h.itemView.setOnClickListener(v -> onClick.onClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView thumb;
        final TextView title;
        final TextView subtitle;
        final TextView duration;

        Holder(final View v) {
            super(v);
            thumb = v.findViewById(R.id.thumb);
            title = v.findViewById(R.id.title);
            subtitle = v.findViewById(R.id.subtitle);
            duration = v.findViewById(R.id.duration);
        }
    }
}
