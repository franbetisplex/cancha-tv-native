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

import java.util.List;

public class MatchAdapter extends RecyclerView.Adapter<MatchAdapter.Holder> {

    private final List<Match> matches;

    public MatchAdapter(List<Match> matches) {
        this.matches = matches;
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

        if (match.homeScore != null && match.awayScore != null) {
            holder.score.setVisibility(View.VISIBLE);
            holder.score.setText(match.homeScore + " - " + match.awayScore);
        } else {
            holder.score.setVisibility(View.GONE);
        }

        holder.signals.removeAllViews();

        if (match.signals.isEmpty()) {
            TextView empty = new TextView(context);
            empty.setText(R.string.no_signal);
            empty.setTextColor(context.getResources().getColor(R.color.text_muted));
            empty.setTextSize(14);
            empty.setPadding(0, dp(context, 8), 0, 0);
            holder.signals.addView(empty);
            return;
        }

        for (int i = 0; i < match.signals.size(); i += 1) {
            Signal signal = match.signals.get(i);
            TextView button = new TextView(context);
            button.setText("▶  " + signal.name);
            button.setTextColor(context.getResources().getColor(R.color.text_primary));
            button.setTextSize(15);
            button.setTypeface(Typeface.DEFAULT_BOLD);
            button.setGravity(Gravity.CENTER);
            button.setFocusable(true);
            button.setFocusableInTouchMode(true);
            button.setClickable(true);
            button.setBackgroundResource(R.drawable.signal_background);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(context, 52));
            params.topMargin = dp(context, 8);
            button.setLayoutParams(params);

            final String name = signal.name;
            final String url = signal.url;
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View clicked) {
                    Intent intent = new Intent(clicked.getContext(), PlayerActivity.class);
                    intent.putExtra(PlayerActivity.EXTRA_NAME, name);
                    intent.putExtra(PlayerActivity.EXTRA_URL, url);
                    clicked.getContext().startActivity(intent);
                }
            });

            holder.signals.addView(button);
        }
    }

    private int dp(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density);
    }

    @Override
    public int getItemCount() {
        return matches.size();
    }

    class Holder extends RecyclerView.ViewHolder {
        final TextView time;
        final TextView competition;
        final TextView teams;
        final TextView score;
        final LinearLayout signals;

        Holder(View view) {
            super(view);
            time = view.findViewById(R.id.match_time);
            competition = view.findViewById(R.id.match_competition);
            teams = view.findViewById(R.id.match_teams);
            score = view.findViewById(R.id.match_score);
            signals = view.findViewById(R.id.match_signals);
        }
    }
}
