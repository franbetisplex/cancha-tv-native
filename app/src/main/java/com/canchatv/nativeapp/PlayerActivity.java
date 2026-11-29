package com.canchatv.nativeapp;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;
import java.util.ArrayList;

public class PlayerActivity extends Activity {
    public static final String EXTRA_NAME = "name";
    public static final String EXTRA_URL = "url";
    private LibVLC libVLC;
    private MediaPlayer mediaPlayer;
    private VLCVideoLayout videoLayout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        videoLayout = findViewById(R.id.video_surface);

        ArrayList<String> options = new ArrayList<>();
        options.add("--avcodec-hw=any");
        options.add("--audio-resampler=soxr");
        options.add("--network-caching=5000");
        options.add("--clock-jitter=0");
        options.add("--clock-synchro=0");
        options.add("--aout=opensles");

        libVLC = new LibVLC(this, options);
        mediaPlayer = new MediaPlayer(libVLC);
        mediaPlayer.attachViews(videoLayout, null, false, false);

        String url = getIntent().getStringExtra(EXTRA_URL);
        if (url != null) {
            Media media = new Media(libVLC, Uri.parse(url));
            media.addOption(":network-caching=5000");
            mediaPlayer.setMedia(media);
            mediaPlayer.play();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mediaPlayer.release();
        libVLC.release();
    }
}