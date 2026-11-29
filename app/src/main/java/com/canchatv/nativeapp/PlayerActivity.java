package com.canchatv.nativeapp;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ProgressBar;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;
import java.util.ArrayList;

public class PlayerActivity extends Activity {
    private LibVLC libVlc;
    private MediaPlayer mediaPlayer;
    private VLCVideoLayout videoLayout;
    private ProgressBar progressBar;
    private String streamUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        streamUrl = getIntent().getStringExtra("url");
        videoLayout = findViewById(R.id.video_layout);
        progressBar = findViewById(R.id.player_loader);
        ArrayList<String> options = new ArrayList<>();
        options.add("--http-user-agent=" + Config.USER_AGENT);
        options.add("--live-caching=2000");
        libVlc = new LibVLC(this, options);
        mediaPlayer = new MediaPlayer(libVlc);
        mediaPlayer.attachViews(videoLayout, null, false, false);
    }

    @Override
    protected void onStart() {
        super.onStart();
        Media media = new Media(libVlc, Uri.parse(streamUrl));
        media.addOption(":network-caching=3000");
        mediaPlayer.setMedia(media);
        mediaPlayer.play();
    }

    @Override
    protected void onStop() {
        super.onStop();
        mediaPlayer.stop();
        mediaPlayer.setMedia(null);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mediaPlayer.release();
        libVlc.release();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (mediaPlayer.isPlaying()) mediaPlayer.pause(); else mediaPlayer.play();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}