package com.canchatv.nativeapp;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;

import java.util.List;
import java.util.Map;

public class ChannelAdapter extends RecyclerView.Adapter<ChannelAdapter.Holder> {

    private final List<Channel> channels;
    private final Map<String, String> nowTitles;

    public ChannelAdapter(List<Channel> channels, Map<String, String> nowTitles) {
        this.channels = channels;
        this.nowTitles = nowTitles;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_channel, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Channel channel = channels.get(position);
        holder.name.setText(channel.name);
        holder.badge.setVisibility(Names.isRecommended(channel) ? View.VISIBLE : View.GONE);
        holder.initial.setText(initialOf(channel.name));

        // Lo que el canal esta echando ahora mismo, segun la guia.
        String now = nowTitles.get(EpgLoader.key(channel.name));
        if (now == null || now.isEmpty()) {
            holder.now.setVisibility(View.GONE);
        } else {
            holder.now.setVisibility(View.VISIBLE);
            holder.now.setText(now);
        }

        if (channel.logo != null && channel.logo.startsWith("http")) {
            holder.initial.setVisibility(View.GONE);
            holder.logo.setVisibility(View.VISIBLE);
            Glide.with(holder.logo)
                    .load(channel.logo)
                    .override(300, 160)
                    .dontAnimate()
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .into(holder.logo);
        } else {
            Glide.with(holder.logo).clear(holder.logo);
            holder.logo.setVisibility(View.GONE);
            holder.initial.setVisibility(View.VISIBLE);
        }
    }

    private String initialOf(String name) {
        if (name == null || name.isEmpty()) {
            return "TV";
        }
        return name.substring(0, 1).toUpperCase();
    }

    @Override
    public int getItemCount() {
        return channels.size();
    }

    class Holder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView initial;
        final TextView now;
        final TextView badge;
        final ImageView logo;

        Holder(View view) {
            super(view);
            name = view.findViewById(R.id.channel_name);
            initial = view.findViewById(R.id.channel_initial);
            now = view.findViewById(R.id.channel_now);
            badge = view.findViewById(R.id.channel_badge);
            logo = view.findViewById(R.id.channel_logo);

            view.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View clicked) {
                    int position = getBindingAdapterPosition();
                    if (position == RecyclerView.NO_POSITION) {
                        return;
                    }
                    Channel channel = channels.get(position);
                    Context context = clicked.getContext();
                    Intent intent = new Intent(context, PlayerActivity.class);
                    intent.putExtra(PlayerActivity.EXTRA_NAME, channel.name);
                    intent.putExtra(PlayerActivity.EXTRA_URL, channel.url);
                    context.startActivity(intent);
                }
            });
        }
    }
}
