package com.canchatv.nativeapp;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class MatchesAdapter extends RecyclerView.Adapter<MatchesAdapter.ViewHolder> {

    private final List<Match> matches;
    private final Context context;

    public MatchesAdapter(Context context, List<Match> matches) {
        this.context = context;
        this.matches = matches;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_match, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        Match match = matches.get(position);
        holder.time.setText(match.time);
        holder.home.setText(match.home);
        holder.away.setText(match.away);

        Glide.with(context).load(match.homeLogo).into(holder.homeCrest);
        Glide.with(context).load(match.awayLogo).into(holder.awayCrest);

        holder.itemView.setOnClickListener(v -> {
            String bestUrl = getRecommendedStream(match.signals);
            Intent intent = new Intent(context, PlayerActivity.class);
            intent.putExtra("url", bestUrl);
            intent.putExtra("name", match.home + " vs " + match.away);
            context.startActivity(intent);
        });
    }

    private String getRecommendedStream(Map<String, String> signals) {
        if (signals == null || signals.isEmpty()) return "";
        TreeMap<Integer, String> sortedSignals = new TreeMap<>();
        for (String key : signals.keySet()) {
            String numericPart = key.replaceAll("[^0-9]", "");
            int index = numericPart.isEmpty() ? 0 : Integer.parseInt(numericPart);
            sortedSignals.put(index, signals.get(key));
        }
        return sortedSignals.lastEntry().getValue();
    }

    @Override
    public int getItemCount() {
        return matches.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView time, home, away;
        ImageView homeCrest, awayCrest;

        ViewHolder(View v) {
            super(v);
            time = v.findViewById(R.id.match_time);
            home = v.findViewById(R.id.match_home);
            away = v.findViewById(R.id.match_away);
            homeCrest = v.findViewById(R.id.match_home_crest);
            awayCrest = v.findViewById(R.id.match_away_crest);
        }
    }
}