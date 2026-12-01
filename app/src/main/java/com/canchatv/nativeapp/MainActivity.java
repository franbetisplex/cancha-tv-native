package com.canchatv.nativeapp;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int TAB_MATCHES = 0;
    private static final int TAB_GUIDE = 1;
    private static final int TAB_CHANNELS = 2;

    private TextView tabMatches;
    private TextView tabGuide;
    private TextView tabChannels;
    private TextView status;
    private TextView pageTitle;
    private ProgressBar loader;
    private RecyclerView matchesList;
    private RecyclerView guideList;
    private RecyclerView channelsGrid;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Match> matches = new ArrayList<>();
    private final List<Channel> channels = new ArrayList<>();
    private final List<GuideEntry> guide = new ArrayList<>();
    // Canal -> programa que esta echando ahora (se rellena con la guia).
    private final Map<String, String> nowTitles = new LinkedHashMap<>();

    private MatchAdapter matchesAdapter;
    private ChannelAdapter channelsAdapter;
    private GuideAdapter guideAdapter;

    private int tab = TAB_MATCHES;
    private boolean phone = false;
    private boolean firstRun = true;
    private boolean initialFocusDone = false;
    private int pending = 2;
    private String matchesStatus = "";
    private String guideStatus = "";
    private String channelsStatus = "";
    private boolean guideLoading = false;
    private boolean guideLoaded = false;
    private long guideLoadedAt = 0;
    private long lastLoad = 0;
    private int lastIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tabMatches = findViewById(R.id.tab_matches);
        tabGuide = findViewById(R.id.tab_guide);
        tabChannels = findViewById(R.id.tab_channels);
        status = findViewById(R.id.status);
        pageTitle = findViewById(R.id.page_title);
        loader = findViewById(R.id.loader);
        matchesList = findViewById(R.id.matches_grid);
        guideList = findViewById(R.id.guide_grid);
        channelsGrid = findViewById(R.id.channels_grid);

        // En un movil se maneja con el dedo: cabecera compacta y dos columnas.
        phone = Device.isPhone(this);
        if (phone) {
            applyPhoneLayout();
        }

        matchesList.setHasFixedSize(true);
        guideList.setHasFixedSize(true);
        channelsGrid.setHasFixedSize(true);
        matchesList.setLayoutManager(new LinearLayoutManager(this));
        guideList.setLayoutManager(new LinearLayoutManager(this));
        // Los canales van en rejilla, como en el diseno nuevo.
        channelsGrid.setLayoutManager(new GridLayoutManager(this, phone ? 2 : 3));

        // Sin animaciones al refrescar: la lista no parpadea ni pierde el foco.
        matchesList.setItemAnimator(null);
        guideList.setItemAnimator(null);
        channelsGrid.setItemAnimator(null);

        matchesAdapter = new MatchAdapter(channels);
        matchesAdapter.setOnExitUp(new Runnable() {
            @Override
            public void run() {
                tabMatches.requestFocus();
            }
        });
        channelsAdapter = new ChannelAdapter(channels, nowTitles);
        guideAdapter = new GuideAdapter(guide);
        matchesList.setAdapter(matchesAdapter);
        channelsGrid.setAdapter(channelsAdapter);
        guideList.setAdapter(guideAdapter);

        matchesList.setItemViewCacheSize(24);
        guideList.setItemViewCacheSize(24);
        channelsGrid.setItemViewCacheSize(24);

        // Se recuerda donde esta el foco para no perderlo cuando llegan los datos.
        getWindow().getDecorView().getViewTreeObserver().addOnGlobalFocusChangeListener(
                new ViewTreeObserver.OnGlobalFocusChangeListener() {
                    @Override
                    public void onGlobalFocusChanged(View oldFocus, View newFocus) {
                        int index = indexOf(visibleList(), newFocus);
                        if (index >= 0) {
                            lastIndex = index;
                        }
                    }
                });

        // Con el mando: ABAJO desde las pestanas entra directamente en la lista.
        View.OnKeyListener downIntoList = new View.OnKeyListener() {
            @Override
            public boolean onKey(View view, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    int wanted = view == tabGuide ? TAB_GUIDE : view == tabChannels ? TAB_CHANNELS : TAB_MATCHES;
                    if (wanted != tab) {
                        showTab(wanted);
                    } else {
                        focusFirst(visibleList());
                    }
                    return true;
                }
                return false;
            }
        };
        tabMatches.setOnKeyListener(downIntoList);
        tabGuide.setOnKeyListener(downIntoList);
        tabChannels.setOnKeyListener(downIntoList);

        tabMatches.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showTab(TAB_MATCHES);
            }
        });
        tabGuide.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showTab(TAB_GUIDE);
            }
        });
        tabChannels.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showTab(TAB_CHANNELS);
            }
        });

        showTab(TAB_MATCHES);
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
        // Si los datos son recientes no se vuelve a pedir todo: evita tirones al volver.
        if (System.currentTimeMillis() - lastLoad < 60000) {
            return;
        }
        reload();
    }

    private TextView activeTab() {
        if (tab == TAB_GUIDE) {
            return tabGuide;
        }
        return tab == TAB_CHANNELS ? tabChannels : tabMatches;
    }

    // Mando: ARRIBA desde el primer elemento vuelve a la pestana activa.
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            View focus = getCurrentFocus();
            int index = indexOf(visibleList(), focus);
            // Izquierda/derecha se deja a la lista: en canales sirve para pasar de
            // canal en canal dentro de la fila.
            if (focus != null && index >= 0 && tab != TAB_MATCHES) {
                if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP && index == 0) {
                    activeTab().requestFocus();
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    // Mando: ATRAS vuelve a PARTIDOS.
    @Override
    public void onBackPressed() {
        if (tab != TAB_MATCHES) {
            showTab(TAB_MATCHES);
            return;
        }
        super.onBackPressed();
    }

    private void reload() {
        lastLoad = System.currentTimeMillis();
        pending = 2;
        // Al entrar se vuelve a pedir todo: partidos, canales y guia.
        guideLoaded = false;
        guideStatus = "";
        loadMatches();
        loadChannels();
    }

    private String stamp() {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
    }

    private String withStamp(String text) {
        return text + "  \u00b7  " + getString(R.string.updated_at, stamp());
    }

    private int color(int id) {
        return getResources().getColor(id);
    }

    private void paintTab(TextView view, boolean active) {
        view.setBackgroundResource(active ? R.drawable.tab_active : R.drawable.tab_background);
        view.setTextColor(color(active ? R.color.background : R.color.text_muted));
    }

    private RecyclerView visibleList() {
        if (tab == TAB_GUIDE) {
            return guideList;
        }
        return tab == TAB_CHANNELS ? channelsGrid : matchesList;
    }

    private String statusForTab() {
        if (tab == TAB_GUIDE) {
            return guideStatus;
        }
        return tab == TAB_CHANNELS ? channelsStatus : matchesStatus;
    }

    private void showTab(int which) {
        tab = which;
        matchesList.setVisibility(which == TAB_MATCHES ? View.VISIBLE : View.GONE);
        guideList.setVisibility(which == TAB_GUIDE ? View.VISIBLE : View.GONE);
        channelsGrid.setVisibility(which == TAB_CHANNELS ? View.VISIBLE : View.GONE);

        // La pestana activa va rellena en verde; el resto, en gris.
        paintTab(tabMatches, which == TAB_MATCHES);
        paintTab(tabGuide, which == TAB_GUIDE);
        paintTab(tabChannels, which == TAB_CHANNELS);
        pageTitle.setText(which == TAB_GUIDE
                ? R.string.tab_guide
                : which == TAB_CHANNELS ? R.string.tab_channels : R.string.title_matches);

        status.setText(statusForTab());

        if (which == TAB_GUIDE || which == TAB_CHANNELS) {
            // La guia se refresca sola al abrirla: AHORA y DESPUES siempre al dia.
            if (System.currentTimeMillis() - guideLoadedAt > 2L * 60 * 1000) {
                guideLoaded = false;
            }
            loadGuide();
        }

        focusFirst(visibleList());
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    // Movil: cabecera y margenes a medida de una pantalla de telefono.
    private void applyPhoneLayout() {
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);

        findViewById(R.id.header).setPadding(dp(14), dp(10), dp(14), dp(10));

        TextView brand = findViewById(R.id.brand);
        brand.setTextSize(18);

        TextView[] tabs = new TextView[]{tabMatches, tabGuide, tabChannels};
        for (TextView tabView : tabs) {
            tabView.setTextSize(13);
            tabView.setPadding(dp(14), dp(7), dp(14), dp(7));
            ViewGroup.LayoutParams params = tabView.getLayoutParams();
            if (params instanceof ViewGroup.MarginLayoutParams) {
                ((ViewGroup.MarginLayoutParams) params).setMarginStart(dp(6));
                tabView.setLayoutParams(params);
            }
        }

        // El aviso de actualizacion no cabe al lado de las pestanas.
        status.setVisibility(View.GONE);

        pageTitle.setTextSize(20);
        pageTitle.setPadding(dp(16), dp(12), dp(16), dp(2));

        findViewById(R.id.list_area).setPadding(dp(8), 0, dp(8), 0);

        // Las pistas del mando no sirven con el dedo.
        findViewById(R.id.hint_bar).setVisibility(View.GONE);
    }

    private void focusFirst(final RecyclerView grid) {
        focusAt(grid, 0);
    }

    // Lleva el foco al primer elemento enfocable de esa posicion: en los partidos,
    // el primer boton de senal (las cabeceras de competicion no cogen el foco).
    private void focusAt(final RecyclerView grid, final int position) {
        // Con el dedo no se pide el foco: el aro del mando sobra.
        if (phone) {
            return;
        }
        grid.post(new Runnable() {
            @Override
            public void run() {
                RecyclerView.ViewHolder holder = grid.findViewHolderForAdapterPosition(position);
                if (holder != null && focusInside(holder.itemView)) {
                    return;
                }
                for (int i = 0; i < grid.getChildCount(); i++) {
                    if (focusInside(grid.getChildAt(i))) {
                        return;
                    }
                }
            }
        });
    }

    private boolean focusInside(View view) {
        if (view.getVisibility() != View.VISIBLE) {
            return false;
        }
        if (view.isFocusable() && view.requestFocus()) {
            return true;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (focusInside(group.getChildAt(i))) {
                    return true;
                }
            }
        }
        return false;
    }

    private void finishLoading() {
        pending -= 1;
        if (pending <= 0) {
            loader.setVisibility(View.GONE);
        }
        status.setText(statusForTab());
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
        final int target = index < 0 ? lastIndex : index;
        if (target < 0) {
            return;
        }
        focusAt(grid, target);
    }

    // Refresca una lista sin que el scroll ni el foco den un salto.
    private void refreshList(RecyclerView list, Runnable change) {
        RecyclerView.LayoutManager manager = list.getLayoutManager();
        int first = -1;
        int offset = 0;
        if (manager instanceof LinearLayoutManager) {
            LinearLayoutManager linear = (LinearLayoutManager) manager;
            first = linear.findFirstVisibleItemPosition();
            View view = first < 0 ? null : linear.findViewByPosition(first);
            offset = view == null ? 0 : view.getTop() - list.getPaddingTop();
        }
        int index = focusedIndex(list);
        change.run();
        if (first >= 0 && manager instanceof LinearLayoutManager) {
            ((LinearLayoutManager) manager).scrollToPositionWithOffset(first, offset);
        }
        if (index >= 0) {
            restoreFocus(list, index);
        }
    }

    // Fuera los canales de LaLiga TV Bar: no se quieren en la lista.
    private static List<Channel> withoutBlocked(List<Channel> list) {
        if (list == null) {
            return null;
        }
        List<Channel> kept = new ArrayList<>();
        for (Channel channel : list) {
            String flat = Names.normalize(channel.name).replace(" ", "");
            if (flat.contains("liga") && (flat.contains("bar") || flat.contains("b4r"))) {
                continue;
            }
            kept.add(channel);
        }
        return kept;
    }

    // Posicion del elemento de la lista al que pertenece una vista enfocada.
    private int indexOf(RecyclerView grid, View view) {
        if (grid == null || view == null) {
            return -1;
        }
        View current = view;
        while (current != null) {
            if (current.getParent() == grid) {
                RecyclerView.ViewHolder holder = grid.getChildViewHolder(current);
                return holder == null ? -1 : holder.getAdapterPosition();
            }
            current = current.getParent() instanceof View ? (View) current.getParent() : null;
        }
        return -1;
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
                    result = MatchParser.parse(Http.postJson(Config.MATCHES_URL, "{}"));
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
                            matches.clear();
                            matches.addAll(data);
                            if (!matches.isEmpty()) {
                                refreshList(matchesList, new Runnable() {
                                    @Override
                                    public void run() {
                                        matchesAdapter.setMatches(matches);
                                    }
                                });
                            }
                            matchesStatus = withStamp(getString(R.string.match_count, data.size()));
                            if (!initialFocusDone && tab == TAB_MATCHES) {
                                initialFocusDone = true;
                                focusFirst(matchesList);
                            }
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
                    result = withoutBlocked(M3uParser.parse(Http.get(Config.STREAMS_URL)));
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
                            channels.clear();
                            channels.addAll(data);
                            refreshList(channelsGrid, new Runnable() {
                                @Override
                                public void run() {
                                    channelsAdapter.notifyDataSetChanged();
                                }
                            });
                            refreshList(matchesList, new Runnable() {
                                @Override
                                public void run() {
                                    matchesAdapter.setMatches(matches);
                                }
                            });
                            if (tab == TAB_GUIDE) {
                                loadGuide();
                            }
                            channelsStatus = withStamp(getString(R.string.channel_count, data.size()));
                        }
                        finishLoading();
                    }
                });
            }
        }).start();
    }

    private void loadGuide() {
        if (guideLoaded || guideLoading) {
            return;
        }
        if (channels.isEmpty()) {
            guideStatus = getString(R.string.guide_waiting);
            status.setText(statusForTab());
            return;
        }

        guideLoading = true;
        guideStatus = getString(R.string.guide_loading);
        status.setText(statusForTab());

        new Thread(new Runnable() {
            @Override
            public void run() {
                List<GuideEntry> result = new ArrayList<>();
                String failure = null;
                try {
                    Map<String, List<Programme>> epg = EpgLoader.load(MainActivity.this, channels);
                    long now = System.currentTimeMillis();
                    for (Channel channel : channels) {
                        List<Programme> list = epg.get(EpgLoader.key(channel.name));
                        if (list == null || list.isEmpty()) {
                            continue;
                        }
                        Programme current = null;
                        Programme following = null;
                        for (Programme programme : list) {
                            if (programme.start <= now && programme.stop > now) {
                                current = programme;
                            }
                            if (programme.start > now && following == null) {
                                following = programme;
                            }
                        }
                        if (current == null && following == null) {
                            continue;
                        }
                        result.add(new GuideEntry(channel.name, channel.url, current, following));
                    }
                } catch (Exception error) {
                    failure = error.getMessage();
                }

                final List<GuideEntry> data = result;
                final String message = failure;

                main.post(new Runnable() {
                    @Override
                    public void run() {
                        guideLoading = false;
                        if (data.isEmpty()) {
                            guideStatus = message == null ? getString(R.string.guide_empty) : getString(R.string.guide_error, message);
                        } else {
                            int index = focusedIndex(guideList);
                            guideLoaded = true;
                            guideLoadedAt = System.currentTimeMillis();
                            guide.clear();
                            guide.addAll(data);
                            nowTitles.clear();
                            for (GuideEntry entry : data) {
                                if (entry.now != null) {
                                    nowTitles.put(EpgLoader.key(entry.channel), entry.now.title);
                                }
                            }
                            refreshList(guideList, new Runnable() {
                                @Override
                                public void run() {
                                    guideAdapter.notifyDataSetChanged();
                                }
                            });
                            refreshList(channelsGrid, new Runnable() {
                                @Override
                                public void run() {
                                    channelsAdapter.notifyDataSetChanged();
                                }
                            });
                            guideStatus = withStamp(getString(R.string.guide_count, data.size()));
                            if (index < 0 && tab == TAB_GUIDE) {
                                focusFirst(guideList);
                            }
                        }
                        status.setText(statusForTab());
                    }
                });
            }
        }).start();
    }
}
