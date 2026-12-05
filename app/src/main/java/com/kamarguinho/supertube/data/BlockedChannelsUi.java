package com.kamarguinho.supertube.data;

import android.app.Activity;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.kamarguinho.supertube.R;

import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.List;

/** Janelas para esconder um canal e para ver/desfazer os canais escondidos. */
public final class BlockedChannelsUi {

    private BlockedChannelsUi() {
    }

    /**
     * Menu ao segurar um vídeo: abrir o canal ou não mostrar mais esse canal.
     * {@code afterBlock} atualiza a lista na tela.
     */
    public static void videoMenu(final Activity a, final StreamInfoItem item,
                                 final Runnable openChannel, final Runnable afterBlock) {
        final String channel = item.getUploaderName() == null ? "" : item.getUploaderName();
        final String[] options = {a.getString(R.string.open_channel),
                a.getString(R.string.block_channel, channel)};
        new MaterialAlertDialogBuilder(a)
                .setTitle(item.getName())
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        if (openChannel != null) {
                            openChannel.run();
                        }
                    } else {
                        BlockedChannels.block(channel, item.getUploaderUrl());
                        Toast.makeText(a, a.getString(R.string.channel_blocked, channel),
                                Toast.LENGTH_LONG).show();
                        if (afterBlock != null) {
                            afterBlock.run();
                        }
                    }
                })
                .show();
    }

    /** Botão "Não recomendar canal" do player: confirma e esconde o canal. */
    public static void confirmBlock(final Activity a, final String channel, final String url,
                                    final Runnable afterBlock) {
        if (channel == null && url == null) {
            return;
        }
        final String name = channel == null ? "" : channel;
        new MaterialAlertDialogBuilder(a)
                .setTitle(R.string.not_recommend)
                .setMessage(a.getString(R.string.not_recommend_confirm, name))
                .setPositiveButton(R.string.not_recommend, (d, w) -> {
                    BlockedChannels.block(name, url);
                    Toast.makeText(a, a.getString(R.string.channel_blocked, name),
                            Toast.LENGTH_LONG).show();
                    if (afterBlock != null) {
                        afterBlock.run();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Lista dos canais escondidos; tocar num deles volta a mostrar. */
    public static void manage(final Activity a) {
        final List<BlockedChannels.Channel> list = BlockedChannels.list();
        final MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(a)
                .setTitle(R.string.blocked_title)
                .setPositiveButton(R.string.close, null);
        if (list.isEmpty()) {
            b.setMessage(R.string.blocked_empty);
        } else {
            final String[] names = new String[list.size()];
            for (int i = 0; i < names.length; i++) {
                names[i] = list.get(i).name.isEmpty() ? list.get(i).url : list.get(i).name;
            }
            b.setItems(names, (d, which) -> {
                final BlockedChannels.Channel c = list.get(which);
                new MaterialAlertDialogBuilder(a)
                        .setMessage(a.getString(R.string.unblock_confirm, names[which]))
                        .setPositiveButton(R.string.unblock, (d2, w2) -> {
                            BlockedChannels.unblock(c);
                            Toast.makeText(a, a.getString(R.string.channel_unblocked,
                                    names[which]), Toast.LENGTH_LONG).show();
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            });
        }
        b.show();
    }
}
