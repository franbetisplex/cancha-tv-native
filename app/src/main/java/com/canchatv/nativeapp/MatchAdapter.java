package com.canchatv.nativeapp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class MatchAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_SECTION = 0;
    private static final int TYPE_MATCH = 1;

    private final List<Channel> channels;
    private final List<Object> rows = new ArrayList<>();
    // Senales ya cruzadas con la lista M3U: no se recalculan en cada movimiento del mando.
    private final Map<String, List<Channel>> signalCache = new ConcurrentHashMap<>();
    // Arriba del primer partido: el foco vuelve a la pestana PARTIDOS.
    private Runnable exitUp;

    public MatchAdapter(List<Channel> channels) {
        this.channels = channels;
    }

    public void setOnExitUp(Runnable action) {
        exitUp = action;
    }

    // Los partidos van agrupados por competicion, como en la web.
    public void setMatches(List<Match> matches) {
        rows.clear();
        signalCache.clear();
        String section = "";
        for (Match match : matches) {
            if (!match.competition.equals(section)) {
                section = match.competition;
                rows.add(section);
            }
            rows.add(match);
        }
        // El cruce de senales se hace aqui, una sola vez, y no mientras se baja por la lista.
        for (Match match : matches) {
            signalsFor(match);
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
        // En el movil el partido va en vertical: cabe en una pantalla estrecha.
        int layout = Device.isPhone(parent.getContext()) ? R.layout.item_match_phone : R.layout.item_match;
        return new MatchHolder(inflater.inflate(layout, parent, false));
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
        bindScore(holder.score, match);
        bindStatus(holder.status, match);
        holder.home.setText(match.home.name);
        holder.away.setText(match.away.name);

        paintCrest(context, holder.homeCrest, match.home);
        paintCrest(context, holder.awayCrest, match.away);

        bindSignals(context, holder.signals, signalsFor(match));
    }

    private void bindSignals(Context context, LinearLayout box, List<Channel> list) {
        if (list.isEmpty()) {
            box.removeAllViews();
            TextView empty = new TextView(context);
            empty.setText(R.string.no_signal);
            empty.setTextColor(context.getResources().getColor(R.color.text_muted));
            empty.setTextSize(14);
            box.addView(empty);
            return;
        }

        // Se reaprovechan los botones que ya existen en la fila.
        for (int index = 0; index < list.size(); index++) {
            TextView button;
            if (index < box.getChildCount() && box.getChildAt(index).getTag() instanceof Channel) {
                button = (TextView) box.getChildAt(index);
            } else {
                if (index < box.getChildCount()) {
                    box.removeViewAt(index);
                }
                button = createSignalButton(context);
                box.addView(button, index);
            }
            bindSignalButton(button, list.get(index));
        }
        while (box.getChildCount() > list.size()) {
            box.removeViewAt(box.getChildCount() - 1);
        }
    }

    private List<Channel> signalsFor(Match match) {
        String key = match.home.name + "|" + match.away.name + "|" + match.time;
        List<Channel> cached = signalCache.get(key);
        if (cached != null) {
            return cached;
        }

        List<Channel> resolved = new ArrayList<>();
        List<String> used = new ArrayList<>();
        if (!match.signals.isEmpty()) {
            // El servidor ya trae la senal cruzada con la lista de canales.
            for (Signal signal : match.signals) {
                if (signal.url == null || signal.url.isEmpty() || used.contains(signal.url)) {
                    continue;
                }
                used.add(signal.url);
                resolved.add(new Channel(signal.name, "", signal.url));
            }
        } else {
            for (TvChannel channel : match.channels) {
                Channel found = resolve(channel);
                if (found == null || used.contains(found.url)) {
                    continue;
                }
                used.add(found.url);
                resolved.add(found);
            }
        }
        signalCache.put(key, resolved);
        return resolved;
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

    private TextView createSignalButton(Context context) {
        TextView button = new TextView(context);
        // En el movil el boton se toca con el dedo: algo mas bajo y mas estrecho.
        boolean phone = Device.isPhone(context);
        button.setTextSize(phone ? 13 : 15);
        button.setLetterSpacing(0.02f);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        int side = dp(context, phone ? 14 : 22);
        button.setPadding(side, 0, side, 0);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(context, phone ? 40 : 46));
        params.setMargins(0, 0, dp(context, 8), 0);
        button.setLayoutParams(params);

        button.setTextColor(context.getColorStateList(R.color.signal_text));
        button.setBackgroundResource(R.drawable.signal_background);
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setClickable(true);
        button.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View view, int keyCode, KeyEvent event) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) {
                    return false;
                }
                // Las senales van en fila: izquierda/derecha pasa de una a otra.
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    moveSignal(view, -1);
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    moveSignal(view, 1);
                    return true;
                }
                // Arriba/abajo cambia de partido sin perder la senal elegida.
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    return moveRow(view, -1);
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    return moveRow(view, 1);
                }
                return false;
            }
        });
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Object tag = view.getTag();
                if (!(tag instanceof Channel)) {
                    return;
                }
                Channel channel = (Channel) tag;
                Intent intent = new Intent(view.getContext(), PlayerActivity.class);
                intent.putExtra(PlayerActivity.EXTRA_NAME, channel.name);
                intent.putExtra(PlayerActivity.EXTRA_URL, channel.url);
                view.getContext().startActivity(intent);
            }
        });
        return button;
    }

    // Las senales van en fila: izquierda/derecha pasa a la senal de al lado.
    private boolean moveSignal(View button, int direction) {
        if (button.getParent() instanceof LinearLayout) {
            LinearLayout box = (LinearLayout) button.getParent();
            int index = box.indexOfChild(button) + direction;
            if (index >= 0 && index < box.getChildCount()) {
                box.getChildAt(index).requestFocus();
                return true;
            }
        }
        return false;
    }

    // Arriba/abajo salta a la fila siguiente sin perder el boton en el que estabas.
    private boolean moveRow(View button, int direction) {
        if (!(button.getParent() instanceof LinearLayout)) {
            return false;
        }
        final LinearLayout box = (LinearLayout) button.getParent();
        View row = button;
        while (row.getParent() instanceof View && !(row.getParent() instanceof RecyclerView)) {
            row = (View) row.getParent();
        }
        if (!(row.getParent() instanceof RecyclerView)) {
            return false;
        }
        final RecyclerView list = (RecyclerView) row.getParent();
        int position = list.getChildAdapterPosition(row);
        if (position < 0) {
            return false;
        }

        int target = position + direction;
        // Los partidos sin senal no se pueden enfocar: se saltan.
        while (target >= 0 && target < rows.size() && !hasSignals(target)) {
            target += direction;
        }
        if (target < 0) {
            if (exitUp != null) {
                exitUp.run();
                return true;
            }
            return false;
        }
        if (target >= rows.size()) {
            return true;
        }

        final int wanted = target;
        final int index = box.indexOfChild(button);
        RecyclerView.ViewHolder visible = list.findViewHolderForAdapterPosition(wanted);
        if (visible != null && isFullyVisible(list, visible.itemView)) {
            // La fila ya se ve entera: se pasa el foco sin mover la lista (nada de saltos).
            focusRow(list, wanted, index, 0);
            return true;
        }
        RecyclerView.LayoutManager manager = list.getLayoutManager();
        // Si justo encima hay una cabecera de competicion, se deja a la vista.
        int scrollTo = wanted > 0 && !(rows.get(wanted - 1) instanceof Match) ? wanted - 1 : wanted;
        if (manager instanceof LinearLayoutManager) {
            ((LinearLayoutManager) manager).scrollToPositionWithOffset(scrollTo, 0);
        } else {
            list.scrollToPosition(scrollTo);
        }
        focusRow(list, wanted, index, 0);
        return true;
    }

    // La fila tarda un instante en existir tras el salto: se reintenta sin bloquear el mando.
    private boolean hasSignals(int position) {
        Object row = rows.get(position);
        return row instanceof Match && !signalsFor((Match) row).isEmpty();
    }

    private boolean isFullyVisible(RecyclerView list, View view) {
        int top = list.getPaddingTop();
        int bottom = list.getHeight() - list.getPaddingBottom();
        return view.getTop() >= top && view.getBottom() <= bottom;
    }

    private void focusRow(final RecyclerView list, final int position, final int index, final int attempt) {
        list.postDelayed(new Runnable() {
            @Override
            public void run() {
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(position);
                View row = holder == null ? null : holder.itemView;
                if (row == null) {
                    if (attempt < 6) {
                        focusRow(list, position, index, attempt + 1);
                    }
                    return;
                }
                View signals = row.findViewById(R.id.match_signals);
                if (!(signals instanceof LinearLayout)) {
                    return;
                }
                LinearLayout group = (LinearLayout) signals;
                if (group.getChildCount() == 0) {
                    return;
                }
                group.getChildAt(Math.min(index, group.getChildCount() - 1)).requestFocus();
            }
        }, attempt == 0 ? 0 : 24);
    }

    private void bindSignalButton(TextView button, Channel channel) {
        button.setTag(channel);
        // La senal recomendada (4) se marca con una estrella.
        boolean recommended = Names.isPreferred(channel);
        button.setText((recommended ? "\u2605  " : "\u25b6  ") + channel.name);
    }

    // Estado del partido debajo de la hora: directo, descanso o final.
    private void bindStatus(TextView view, Match match) {
        Context context = view.getContext();
        String label;
        if ("final".equals(match.phase)) {
            label = "FINAL";
        } else if ("descanso".equals(match.phase)) {
            label = "DESCANSO";
        } else if ("directo".equals(match.phase)) {
            label = match.minute > 0 ? match.minute + "'" : "DIRECTO";
        } else {
            label = "HOY";
        }
        view.setText(label);
        view.setTextColor(context.getResources().getColor(match.isLive() ? R.color.live : R.color.text_muted));
    }

    // Resultado del partido: en rojo mientras se esta jugando.
    private void bindScore(TextView view, Match match) {
        Context context = view.getContext();
        if (match.hasScore()) {
            view.setText(match.scoreHome + " - " + match.scoreAway);
            view.setTextColor(context.getResources().getColor(match.isLive() ? R.color.live : R.color.text_primary));
        } else {
            view.setText(R.string.versus);
            view.setTextColor(context.getResources().getColor(R.color.text_muted));
        }
    }

    private void paintCrest(Context context, final ImageView view, Team team) {
        final String tag = team.logo;
        view.setTag(tag);
        setCircleColor(view, context.getResources().getColor(R.color.card_focused));

        if (team.hasLogo()) {
            Glide.with(context)
                    .load(team.logo)
                    .dontAnimate()
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .transform(new CrestTransform())
                    .into(view);
        } else {
            view.setImageDrawable(null);
        }

        CrestColors.resolve(context, team.logo, team.color, new CrestColors.Callback() {
            @Override
            public void onColor(int color) {
                Object current = view.getTag();
                boolean same = tag == null ? current == null : tag.equals(current);
                if (same) {
                    setCircleColor(view, color);
                }
            }
        });
    }

    // Se reutiliza el circulo de fondo en vez de crear uno nuevo en cada fila.
    private static void setCircleColor(ImageView view, int color) {
        Drawable background = view.getBackground();
        if (background instanceof GradientDrawable) {
            ((GradientDrawable) background).setColor(color);
            return;
        }
        view.setBackground(crestCircle(color));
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
        final TextView score;
        final TextView status;
        final TextView home;
        final TextView away;
        final ImageView homeCrest;
        final ImageView awayCrest;
        final LinearLayout signals;

        MatchHolder(View view) {
            super(view);
            time = view.findViewById(R.id.match_time);
            score = view.findViewById(R.id.match_score);
            status = view.findViewById(R.id.match_status);
            home = view.findViewById(R.id.match_home);
            away = view.findViewById(R.id.match_away);
            homeCrest = view.findViewById(R.id.match_home_crest);
            awayCrest = view.findViewById(R.id.match_away_crest);
            signals = view.findViewById(R.id.match_signals);

            // Mando: DERECHA entra en las senales del partido (izquierda/derecha se
            // mueve entre ellas) y OK abre la recomendada. Arriba/abajo cambia de partido.
            view.setOnKeyListener(new View.OnKeyListener() {
                @Override
                public boolean onKey(View card, int keyCode, KeyEvent event) {
                    if (event.getAction() != KeyEvent.ACTION_DOWN) {
                        return false;
                    }
                    // Abajo o derecha entra en las senales del partido; si no hay
                    // ninguna, abajo sigue bajando de partido.
                    if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        View signal = firstSignal();
                        if (signal != null) {
                            signal.requestFocus();
                            return true;
                        }
                        return keyCode == KeyEvent.KEYCODE_DPAD_RIGHT;
                    }
                    // A la izquierda del partido no hay nada: el foco se queda.
                    return keyCode == KeyEvent.KEYCODE_DPAD_LEFT;
                }
            });
            view.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View card) {
                    View signal = recommendedSignal();
                    if (signal != null) {
                        signal.performClick();
                    }
                }
            });
        }

        // Senales de verdad: el texto "Sin senal" no se puede enfocar.
        View firstSignal() {
            for (int i = 0; i < signals.getChildCount(); i += 1) {
                View child = signals.getChildAt(i);
                if (child.getTag() instanceof Channel) {
                    return child;
                }
            }
            return null;
        }

        // La que el proveedor marca como recomendada (estrella); si no hay, la primera.
        View recommendedSignal() {
            View first = null;
            for (int i = 0; i < signals.getChildCount(); i += 1) {
                View child = signals.getChildAt(i);
                if (!(child.getTag() instanceof Channel)) {
                    continue;
                }
                if (first == null) {
                    first = child;
                }
                if (Names.isPreferred((Channel) child.getTag())) {
                    return child;
                }
            }
            return first;
        }
    }
}
