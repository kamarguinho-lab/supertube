package com.kamarguinho.supertube.player;

import android.content.Context;

import com.google.android.exoplayer2.DefaultRenderersFactory;
import com.google.android.exoplayer2.audio.AudioCapabilities;
import com.google.android.exoplayer2.audio.AudioSink;
import com.google.android.exoplayer2.audio.DefaultAudioSink;
import com.google.android.exoplayer2.audio.DefaultAudioTrackBufferSizeProvider;

/**
 * Decodificadores do player com uma "reserva" de som maior: se o celular ficar ocupado
 * por um instante, o áudio não falha (antes o som sumia e voltava).
 */
public final class Renderers extends DefaultRenderersFactory {

    public Renderers(final Context context) {
        super(context);
        setEnableDecoderFallback(true);
    }

    private static AudioSink sink(final Context c, final boolean floatOut,
                                  final boolean playbackParams) {
        return new DefaultAudioSink.Builder()
                .setAudioCapabilities(AudioCapabilities.getCapabilities(c))
                .setEnableFloatOutput(floatOut)
                .setEnableAudioTrackPlaybackParams(playbackParams)
                .setAudioTrackBufferSizeProvider(new DefaultAudioTrackBufferSizeProvider.Builder()
                        .setMinPcmBufferDurationUs(750_000)
                        .setMaxPcmBufferDurationUs(1_500_000)
                        .setPcmBufferMultiplicationFactor(8)
                        .build())
                .build();
    }

    // Uma das duas assinaturas existe na versão do ExoPlayer em uso
    protected AudioSink buildAudioSink(final Context context, final boolean enableFloatOutput,
                                       final boolean enableAudioTrackPlaybackParams) {
        return sink(context, enableFloatOutput, enableAudioTrackPlaybackParams);
    }

    protected AudioSink buildAudioSink(final Context context, final boolean enableFloatOutput,
                                       final boolean enableAudioTrackPlaybackParams,
                                       final boolean enableOffload) {
        return sink(context, enableFloatOutput, enableAudioTrackPlaybackParams);
    }
}
