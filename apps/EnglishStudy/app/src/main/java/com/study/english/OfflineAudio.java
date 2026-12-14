package com.study.english;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.widget.Toast;
import java.io.IOException;

/** 所有点读直接播放 APK 内的 WAV，不使用系统 TTS、网络或麦克风。 */
final class OfflineAudio {
    private final Context context;
    private MediaPlayer player;

    OfflineAudio(Context context) {
        this.context = context;
    }

    void play(String audioKey) {
        if (audioKey == null || audioKey.isEmpty()) {
            return;
        }
        stop();
        MediaPlayer next = new MediaPlayer();
        try (AssetFileDescriptor descriptor = context.getAssets().openFd("audio/" + audioKey + ".wav")) {
            AudioAttributes.Builder builder = new AudioAttributes.Builder();
            builder.setUsage(AudioAttributes.USAGE_MEDIA);
            builder.setContentType(AudioAttributes.CONTENT_TYPE_SPEECH);
            AudioAttributes attributes = builder.build();
            next.setAudioAttributes(attributes);
            next.setDataSource(descriptor.getFileDescriptor(), descriptor.getStartOffset(), descriptor.getLength());
            next.prepare();
            player = next;
            next.start();
        } catch (IOException | RuntimeException exception) {
            next.release();
            player = null;
            Toast.makeText(context, "这段发音暂时无法播放，请再试一次。", Toast.LENGTH_SHORT).show();
        }
    }

    void stop() {
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
