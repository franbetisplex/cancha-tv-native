package com.canchatv.nativeapp;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class GuideAdapter extends RecyclerView.Adapter<GuideAdapter.Holder> {

    private final List<GuideEntry> entries;
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm", Locale.getDefault());

    public GuideAdapter(List<GuideEntry> entries) {
        this.entries = entries;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_guide, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        final GuideEntry entry = entries.get(position);
        Context context = holder.itemView.getContext();

        holder.channel.setText(entry.channel);
        holder.now.setText(line(context.getString(R.string.now_label), entry.now));
        holder.next.setText(line(context.getString(R.string.next_label), entry.next));

        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View clicked) {
                Intent intent = new Intent(clicked.getContext(), PlayerActivity.class);
                intent.putExtra(PlayerActivity.EXTRA_NAME, entry.channel);
                intent.putExtra(PlayerActivity.EXTRA_URL, entry.url);
                clicked.getContext().startActivity(intent);
            }
        });
    }

    private String line(String label, Programme programme) {
        if (programme == null) {
            return label + "  ·  " + "\u2014";
        }
        return label + "  " + clock.format(new Date(programme.start)) + "  ·  " + programme.title;
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView channel;
        final TextView now;
        final TextView next;

        Holder(View view) {
            super(view);
            channel = view.findViewById(R.id.guide_channel);
            now = view.findViewById(R.id.guide_now);
            next = view.findViewById(R.id.guide_next);
        }
    }
}
