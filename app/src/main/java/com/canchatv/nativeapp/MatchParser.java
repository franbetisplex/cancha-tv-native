package com.canchatv.nativeapp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MatchParser {

    // Solo estas competiciones.
    private static final String[] ALLOWED = {
            "la liga ea", "laliga ea", "hypermotion",
            "champions league", "europa league", "conference league", "copa del rey"
    };

    private static final String[] BLOCKED = {"concacaf", "femenin", "women", "juvenil", "infantil"};

    // Orden de las competiciones en la agenda: las de siempre primero.
    private static final List<String> PRIORITY = Arrays.asList(
            "la liga ea sports", "laliga ea sports", "laliga hypermotion",
            "champions league", "europa league", "conference league", "copa del rey");

    // Competicion, despues fecha y despues hora.
    private static final Comparator<Match> ORDER = new Comparator<Match>() {
        @Override
        public int compare(Match a, Match b) {
            int byRank = Integer.compare(rank(a.competition), rank(b.competition));
            if (byRank != 0) {
                return byRank;
            }
            int byName = normalize(a.competition).compareTo(normalize(b.competition));
            if (byName != 0) {
                return byName;
            }
            int byDate = a.start.compareTo(b.start);
            if (byDate != 0) {
                return byDate;
            }
            return a.time.compareTo(b.time);
        }
    };

    public static List<Match> parse(String body) throws Exception {
        List<Match> matches = new ArrayList<>();
        JSONObject root = new JSONObject(body);
        JSONArray array = root.optJSONArray("matches");
        if (array == null) {
            return matches;
        }

        for (int i = 0; i < array.length(); i += 1) {
            JSONObject item = array.getJSONObject(i);
            String competition = item.optString("competition");
            if (competition.isEmpty()) {
                competition = item.optString("section");
            }
            if (!allowed(competition)) {
                continue;
            }

            Match match = new Match();
            match.competition = competition;
            match.time = item.optString("time");
            match.start = item.optString("start");
            match.home = team(item.optJSONObject("home"));
            match.away = team(item.optJSONObject("away"));

            JSONArray channels = item.optJSONArray("channels");
            if (channels != null) {
                for (int c = 0; c < channels.length(); c += 1) {
                    JSONObject channel = channels.getJSONObject(c);
                    match.channels.add(new TvChannel(channel.optString("name"), channel.optString("channel_name")));
                }
            }

            JSONObject score = item.optJSONObject("score");
            if (score != null) {
                match.scoreHome = score.optInt("home", -1);
                match.scoreAway = score.optInt("away", -1);
            }
            match.minute = item.optInt("minute", 0);
            match.phase = item.optString("phase", "");

            matches.add(match);
        }

        Collections.sort(matches, ORDER);
        return matches;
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

    private static boolean allowed(String competition) {
        String text = normalize(competition);
        for (String blocked : BLOCKED) {
            if (text.contains(blocked)) {
                return false;
            }
        }
        for (String allowed : ALLOWED) {
            if (text.contains(allowed)) {
                return true;
            }
        }
        return false;
    }

    private static int rank(String competition) {
        String text = normalize(competition);
        for (int i = 0; i < PRIORITY.size(); i += 1) {
            if (text.contains(PRIORITY.get(i))) {
                return i;
            }
        }
        return PRIORITY.size();
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase();
    }
}
