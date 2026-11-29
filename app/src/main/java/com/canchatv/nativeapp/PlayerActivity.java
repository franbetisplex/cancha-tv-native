package com.canchatv.nativeapp;

import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;
import java.util.ArrayList;

public class PlayerActivity extends AppCompatActivity {
    private MediaPlayer mMediaPlayer;
    private LibVLC mLibVLC;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        String url = getIntent().getStringExtra("url");
        VLCVideoLayout videoLayout = findViewById(R.id.video_layout);
        ArrayList<String> options = new ArrayList<>();
        options.add("--http-user-agent=" + Config.USER_AGENT);
        options.add("--network-caching=2000");
        mLibVLC = new LibVLC(this, options);
        mMediaPlayer = new MediaPlayer(mLibVLC);
        mMediaPlayer.attachViews(videoLayout, null, false, false);
        Media media = new Media(mLibVLC, android.net.Uri.parse(url));
        media.addOption(":network-caching=2000");
        media.addOption(":http-user-agent=" + Config.USER_AGENT);
        mMediaPlayer.setMedia(media);
        mMediaPlayer.play();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mMediaPlayer != null) {
            mMediaPlayer.stop();
            mMediaPlayer.release();
        }
        if (mLibVLC != null) {
            mLibVLC.release();
        }
    }
}