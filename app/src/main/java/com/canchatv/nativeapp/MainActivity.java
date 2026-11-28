package com.canchatv.nativeapp;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private TextView tabMatches;
    private TextView tabChannels;
    private TextView status;
    private ProgressBar loader;
    private RecyclerView matchesGrid;
    private RecyclerView channelsGrid;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Match> matches = new ArrayList<>();
    private final Map<String, String> streams = new HashMap<>();

    private boolean showingMatches = true;
    private boolean firstRun = true;
    private int pending = 2;
    private String matchesStatus = "";
    private String channelsStatus = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tabMatches = findViewById(R.id.tab_matches);
        tabChannels = findViewById(R.id.tab_channels);
        status = findViewById(R.id.status);
        loader = findViewById(R.id.loader);
        matchesGrid = findViewById(R.id.matches_grid);
        channelsGrid = findViewById(R.id.channels_grid);

        matchesGrid.setLayoutManager(new GridLayoutManager(this, 2));
        channelsGrid.setLayoutManager(new GridLayoutManager(this, 4));

        tabMatches.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showTab(true);
            }
        });
        tabChannels.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showTab(false);
            }
        });

        showTab(true);
        reload();
    }

    // Cada vez que se entra en la app (o se vuelve de un canal) los datos se actualizan solos.
    @Override
    protected void onResume() {
        super.onResume();
        if (firstRun) {
            firstRun = false;
            return;
        }
        reload();
    }

    // Mando: ATRAS en CANALES vuelve a PARTIDOS.
    @Override
    public void onBackPressed() {
        if (!showingMatches) {
            showTab(true);
            return;
        }
        super.onBackPressed();
    }

    private void reload() {
        pending = 2;
        loadMatches();
        loadChannels();
    }

    private String stamp() {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
    }

    private String withStamp(String text) {
        return text + "  ·  " + getString(R.string.updated_at, stamp());
    }

    private void showTab(boolean matchesTab) {
        showingMatches = matchesTab;
        matchesGrid.setVisibility(matchesTab ? View.VISIBLE : View.GONE);
        channelsGrid.setVisibility(matchesTab ? View.GONE : View.VISIBLE);
        tabMatches.setTextColor(getResources().getColor(matchesTab ? R.color.accent : R.color.text_muted));
        tabChannels.setTextColor(getResources().getColor(matchesTab ? R.color.text_muted : R.color.accent));
        status.setText(matchesTab ? matchesStatus : channelsStatus);
        focusFirst(matchesTab ? matchesGrid : channelsGrid);
    }

    private void focusFirst(final RecyclerView grid) {
        grid.post(new Runnable() {
            @Override
            public void run() {
                RecyclerView.ViewHolder holder = grid.findViewHolderForAdapterPosition(0);
                if (holder != null) {
                    holder.itemView.requestFocus();
                } else {
                    grid.requestFocus();
                }
            }
        });
    }

    private void finishLoading() {
        pending -= 1;
        if (pending <= 0) {
            loader.setVisibility(View.GONE);
        }
        status.setText(showingMatches ? matchesStatus : channelsStatus);
    }

    private int focusedIndex(RecyclerView grid) {
        View child = grid.getFocusedChild();
        if (child == null) {
            return -1;
        }
        RecyclerView.ViewHolder holder = grid.findContainingViewHolder(child);
        return holder == null ? -1 : holder.getAdapterPosition();
    }

    // Al actualizar se mantiene el foco donde estaba.
    private void restoreFocus(final RecyclerView grid, final int index) {
        if (index < 0) {
            return;
        }
        grid.post(new Runnable() {
            @Override
            public void run() {
                grid.scrollToPosition(index);
                RecyclerView.ViewHolder holder = grid.findViewHolderForAdapterPosition(index);
                if (holder != null) {
                    holder.itemView.requestFocus();
                }
            }
        });
    }

    private void bindMatches(int index) {
        if (matches.isEmpty()) {
            return;
        }
        matchesGrid.setAdapter(new MatchAdapter(matches, streams));
        restoreFocus(matchesGrid, index);
    }

    private void loadMatches() {
        if (Config.MATCHES_URL.isEmpty()) {
            matchesStatus = getString(R.string.no_matches_source);
            finishLoading();
            return;
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                List<Match> result = null;
                String failure = null;
                try {
                    result = MatchParser.parse(Http.get(Config.MATCHES_URL));
                } catch (Exception error) {
                    failure = error.getMessage();
                }

                final List<Match> data = result;
                final String message = failure;

                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (data == null || data.isEmpty()) {
                            matchesStatus = message == null ? getString(R.string.no_matches) : getString(R.string.load_error, message);
                        } else {
                            int index = focusedIndex(matchesGrid);
                            matches.clear();
                            matches.addAll(data);
                            bindMatches(index);
                            matchesStatus = withStamp(getString(R.string.match_count, data.size()));
                        }
                        finishLoading();
                    }
                });
            }
        }).start();
    }

    private void loadChannels() {
        if (Config.STREAMS_URL.isEmpty()) {
            channelsStatus = getString(R.string.no_source);
            finishLoading();
            return;
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                List<Channel> result = null;
                String failure = null;
                try {
                    result = M3uParser.parse(Http.get(Config.STREAMS_URL));
                } catch (Exception error) {
                    failure = error.getMessage();
                }

                final List<Channel> data = result;
                final String message = failure;

                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (data == null || data.isEmpty()) {
                            channelsStatus = message == null ? getString(R.string.no_channels) : getString(R.string.load_error, message);
                        } else {
                            int index = focusedIndex(channelsGrid);
                            streams.clear();
                            for (Channel channel : data) {
                                streams.put(Names.normalize(channel.name), channel.url);
                            }
                            channelsGrid.setAdapter(new ChannelAdapter(data));
                            restoreFocus(channelsGrid, index);
                            bindMatches(focusedIndex(matchesGrid));
                            channelsStatus = withStamp(getString(R.string.channel_count, data.size()));
                        }
                        finishLoading();
                    }
                });
            }
        }).start();
    }
}
