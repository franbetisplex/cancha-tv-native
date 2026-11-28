package com.canchatv.nativeapp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class MatchAdapter extends RecyclerView.Adapter<MatchAdapter.Holder> {

    private final List<Match> matches;
    private final List<Channel> channels;

    public MatchAdapter(List<Match> matches, List<Channel> channels) {
        this.matches = matches;
        this.channels = channels;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_match, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Match match = matches.get(position);
        Context context = holder.itemView.getContext();

        holder.time.setText(match.time);
        holder.competition.setText(match.competition);
        holder.teams.setText(match.home + " vs " + match.away);

        boolean live = match.status != null && match.status.equalsIgnoreCase("live");
        holder.badge.setVisibility(live ? View.VISIBLE : View.GONE);

        if (match.homeScore != null && match.awayScore != null) {
            holder.score.setVisibility(View.VISIBLE);
            holder.score.setText(match.homeScore + " - " + match.awayScore);
        } else {
            holder.score.setVisibility(View.GONE);
        }

        holder.signals.removeAllViews();

        // Solo se muestran las senales que existen en la lista M3U.
        List<String> used = new ArrayList<>();

        for (int i = 0; i < match.signals.size(); i += 1) {
            Signal signal = match.signals.get(i);
            Channel channel = Names.match(signal.name, channels);
            if (channel == null || used.contains(channel.url)) {
                continue;
            }
            used.add(channel.url);

            final String stream = channel.url;
            final String name = channel.name;

            TextView button = new TextView(context);
            button.setText("\u25b6  " + name);
            button.setTextSize(14);
            button.setTypeface(Typeface.DEFAULT_BOLD);
            button.setGravity(Gravity.CENTER);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(context, 44));
            params.setMargins(0, 0, dp(context, 8), 0);
            button.setLayoutParams(params);
            button.setPadding(dp(context, 16), 0, dp(context, 16), 0);

            button.setTextColor(context.getResources().getColor(R.color.text_primary));
            button.setBackgroundResource(R.drawable.signal_background);
            button.setFocusable(true);
            button.setFocusableInTouchMode(true);
            button.setClickable(true);
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View clicked) {
                    Intent intent = new Intent(clicked.getContext(), PlayerActivity.class);
                    intent.putExtra(PlayerActivity.EXTRA_NAME, name);
                    intent.putExtra(PlayerActivity.EXTRA_URL, stream);
                    clicked.getContext().startActivity(intent);
                }
            });

            holder.signals.addView(button);
        }

        if (used.isEmpty()) {
            TextView empty = new TextView(context);
            empty.setText(R.string.no_signal);
            empty.setTextColor(context.getResources().getColor(R.color.text_muted));
            empty.setTextSize(14);
            holder.signals.addView(empty);
        }
    }

    private int dp(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density);
    }

    @Override
    public int getItemCount() {
        return matches.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView time;
        final TextView competition;
        final TextView teams;
        final TextView score;
        final TextView badge;
        final LinearLayout signals;

        Holder(View view) {
            super(view);
            time = view.findViewById(R.id.match_time);
            competition = view.findViewById(R.id.match_competition);
            teams = view.findViewById(R.id.match_teams);
            score = view.findViewById(R.id.match_score);
            badge = view.findViewById(R.id.match_badge);
            signals = view.findViewById(R.id.match_signals);
        }
    }
}
