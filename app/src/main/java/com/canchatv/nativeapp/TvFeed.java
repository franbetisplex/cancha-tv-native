package com.canchatv.nativeapp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

// Respuesta de /api/tv: partidos agrupados por competicion y lista de canales.
public class TvFeed {

    public String title = "";
    public final List<Match> matches = new ArrayList<>();
    public final List<Channel> channels = new ArrayList<>();

    public static TvFeed parse(String body) throws Exception {
        TvFeed feed = new TvFeed();
        JSONObject root = new JSONObject(body == null || body.isEmpty() ? "{}" : body);
        feed.title = root.optString("title");

        JSONArray groups = root.optJSONArray("groups");
        if (groups != null) {
            for (int g = 0; g < groups.length(); g += 1) {
                JSONArray list = groups.getJSONObject(g).optJSONArray("matches");
                if (list == null) {
                    continue;
                }
                for (int i = 0; i < list.length(); i += 1) {
                    feed.matches.add(match(list.getJSONObject(i)));
                }
            }
        }

        JSONObject channels = root.optJSONObject("channels");
        JSONArray channelGroups = channels == null ? null : channels.optJSONArray("groups");
        if (channelGroups != null) {
            for (int g = 0; g < channelGroups.length(); g += 1) {
                JSONArray list = channelGroups.getJSONObject(g).optJSONArray("channels");
                if (list == null) {
                    continue;
                }
                for (int i = 0; i < list.length(); i += 1) {
                    JSONObject item = list.getJSONObject(i);
                    String name = item.optString("name");
                    String url = item.optString("url");
                    if (name.isEmpty() || url.isEmpty() || blocked(name)) {
                        continue;
                    }
                    feed.channels.add(new Channel(name, item.optString("logo"), url));
                }
            }
        }

        return feed;
    }

    // Fuera los canales de LaLiga TV Bar: no se quieren en la lista.
    private static boolean blocked(String name) {
        String flat = Names.normalize(name).replace(" ", "");
        return flat.contains("liga") && (flat.contains("bar") || flat.contains("b4r"));
    }

    private static Match match(JSONObject item) throws Exception {
        Match match = new Match();
        match.competition = item.optString("competition");
        match.time = item.optString("time");
        match.start = item.optString("start");
        match.phase = item.optString("phase");
        match.minute = item.optInt("minute", 0);
        match.home = team(item.optJSONObject("home"));
        match.away = team(item.optJSONObject("away"));

        JSONObject score = item.optJSONObject("score");
        if (score != null && score.has("home") && score.has("away")) {
            match.scoreHome = score.optInt("home", -1);
            match.scoreAway = score.optInt("away", -1);
        }

        JSONArray signals = item.optJSONArray("signals");
        if (signals != null) {
            for (int i = 0; i < signals.length(); i += 1) {
                JSONObject signal = signals.getJSONObject(i);
                String name = signal.optString("name");
                String url = signal.optString("url");
                if (name.isEmpty() || url.isEmpty()) {
                    continue;
                }
                match.signals.add(new Signal(name, url, signal.optBoolean("recommended")));
            }
        }

        return match;
    }

    private static Team team(JSONObject json) {
        Team team = new Team();
        if (json == null) {
            return team;
        }
        team.name = json.optString("name");
        team.logo = json.optString("logo");
        JSONArray colors = json.optJSONArray("colors");
        if (colors != null && colors.length() > 0) {
            team.color = colors.optString(0);
        }
        return team;
    }
}
