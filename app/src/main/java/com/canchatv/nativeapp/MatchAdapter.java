package com.canchatv.nativeapp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;

public class MatchAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_SECTION = 0;
    private static final int TYPE_MATCH = 1;

    private final List<Channel> channels;
    private final List<Object> rows = new ArrayList<>();

    public MatchAdapter(List<Channel> channels) {
        this.channels = channels;
    }

    // Los partidos van agrupados por competicion, como en la web.
    public void setMatches(List<Match> matches) {
        rows.clear();
        String section = "";
        for (Match match : matches) {
            if (!match.competition.equals(section)) {
                section = match.competition;
                rows.add(section);
            }
            rows.add(match);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position) instanceof Match ? TYPE_MATCH : TYPE_SECTION;
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_SECTION) {
            return new SectionHolder(inflater.inflate(R.layout.item_section, parent, false));
        }
        return new MatchHolder(inflater.inflate(R.layout.item_match, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Object row = rows.get(position);
        if (row instanceof Match) {
            bindMatch((MatchHolder) holder, (Match) row);
        } else {
            ((SectionHolder) holder).title.setText(String.valueOf(row));
        }
    }

    private void bindMatch(MatchHolder holder, Match match) {
        Context context = holder.itemView.getContext();

        holder.time.setText(match.time);
        holder.home.setText(match.home.name);
        holder.away.setText(match.away.name);

        paintCrest(context, holder.homeCrest, match.home);
        paintCrest(context, holder.awayCrest, match.away);

        holder.signals.removeAllViews();

        List<String> used = new ArrayList<>();
        for (TvChannel channel : match.channels) {
            Channel resolved = resolve(channel);
            if (resolved == null || used.contains(resolved.url)) {
                continue;
            }
            used.add(resolved.url);
            holder.signals.addView(signalButton(context, resolved));
        }

        if (used.isEmpty()) {
            TextView empty = new TextView(context);
            empty.setText(R.string.no_signal);
            empty.setTextColor(context.getResources().getColor(R.color.text_muted));
            empty.setTextSize(14);
            holder.signals.addView(empty);
        }
    }

    // Canal de la lista M3U que corresponde a la senal del partido.
    private Channel resolve(TvChannel channel) {
        String label = channel.label == null ? "" : channel.label.trim();
        String name = channel.channelName == null ? "" : channel.channelName.trim();

        Channel found = null;
        if (label.split("\\s+").length >= 2) {
            found = Names.match(label, channels);
        }
        if (found == null && !name.isEmpty()) {
            for (Channel candidate : channels) {
                if (candidate.name.equalsIgnoreCase(name)) {
                    found = candidate;
                    break;
                }
            }
        }
        if (found == null) {
            found = Names.match(name.isEmpty() ? label : name, channels);
        }
        return found;
    }

    private TextView signalButton(Context context, final Channel channel) {
        TextView button = new TextView(context);
        button.setText("\u25b6  " + channel.name);
        button.setTextSize(14);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(context, 16), 0, dp(context, 16), 0);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(context, 44));
        params.setMargins(0, 0, dp(context, 8), 0);
        button.setLayoutParams(params);

        button.setTextColor(context.getResources().getColor(R.color.text_primary));
        button.setBackgroundResource(R.drawable.signal_background);
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setClickable(true);
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(view.getContext(), PlayerActivity.class);
                intent.putExtra(PlayerActivity.EXTRA_NAME, channel.name);
                intent.putExtra(PlayerActivity.EXTRA_URL, channel.url);
                view.getContext().startActivity(intent);
            }
        });
        return button;
    }

    private void paintCrest(Context context, final ImageView view, Team team) {
        final String tag = team.logo;
        view.setTag(tag);
        view.setBackground(crestCircle(context.getResources().getColor(R.color.card_focused)));

        if (team.hasLogo()) {
            Glide.with(context).load(team.logo).into(view);
        } else {
            view.setImageDrawable(null);
        }

        CrestColors.resolve(context, team.logo, team.color, new CrestColors.Callback() {
            @Override
            public void onColor(int color) {
                Object current = view.getTag();
                boolean same = tag == null ? current == null : tag.equals(current);
                if (same) {
                    view.setBackground(crestCircle(color));
                }
            }
        });
    }

    private static GradientDrawable crestCircle(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(color);
        return shape;
    }

    private int dp(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density);
    }

    static class SectionHolder extends RecyclerView.ViewHolder {
        final TextView title;

        SectionHolder(View view) {
            super(view);
            title = view.findViewById(R.id.section_title);
        }
    }

    static class MatchHolder extends RecyclerView.ViewHolder {
        final TextView time;
        final TextView home;
        final TextView away;
        final ImageView homeCrest;
        final ImageView awayCrest;
        final LinearLayout signals;

        MatchHolder(View view) {
            super(view);
            time = view.findViewById(R.id.match_time);
            home = view.findViewById(R.id.match_home);
            away = view.findViewById(R.id.match_away);
            homeCrest = view.findViewById(R.id.match_home_crest);
            awayCrest = view.findViewById(R.id.match_away_crest);
            signals = view.findViewById(R.id.match_signals);
        }
    }
}
