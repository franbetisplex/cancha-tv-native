package com.canchatv.nativeapp;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Names {

    // Normalizar con regex es caro y los mismos canales se cruzan en cada partido:
    // se guarda el resultado para que el scroll no repita el trabajo.
    private static final Map<String, List<String>> WORDS = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> HD = new ConcurrentHashMap<>();

    // La senal que el proveedor marca como recomendada.
    public static final int RECOMMENDED = 4;

    public static String normalize(String value) {
        String text = value == null ? "" : value;
        text = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        text = text.toLowerCase()
                .replaceAll("\\([^)]*\\)", " ")
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
        return text;
    }

    // Quita la calidad (HD, FHD, HDR...) y une "B4R" con "BAR".
    private static String clean(String value) {
        String text = normalize(value);
        text = text.replace("b4r", "bar");
        text = text.replaceAll("\\b(fhd|uhd|hd|sd|4k|8k|hdr|hevc|h265|h264|1080p|720p)\\b", " ");
        return text.replaceAll("\\s+", " ").trim();
    }

    // Calidad alta: entre varias senales iguales se queda la ultima que la tenga.
    private static boolean hasHd(String value) {
        String key = value == null ? "" : value;
        Boolean cached = HD.get(key);
        if (cached != null) {
            return cached;
        }
        boolean result = normalize(key).matches(".*\\b(fhd|uhd|hd|4k|hdr)\\b.*");
        HD.put(key, result);
        return result;
    }

    private static List<String> words(String value) {
        String key = value == null ? "" : value;
        List<String> cached = WORDS.get(key);
        if (cached != null) {
            return cached;
        }
        List<String> list = new ArrayList<>();
        for (String word : clean(key).split(" ")) {
            if (!word.isEmpty()) {
                list.add(word);
            }
        }
        WORDS.put(key, list);
        return list;
    }

    private static boolean inside(List<String> inner, List<String> outer) {
        return !inner.isEmpty() && outer.containsAll(inner);
    }

    // Numero de senal del nombre: "M+ LaLiga HD Senal 4" -> 4. -1 si no es una senal.
    private static int variant(List<String> tokens) {
        int index = tokens.indexOf("senal");
        if (index < 0) {
            return -1;
        }
        if (index + 1 >= tokens.size()) {
            return 0;
        }
        try {
            return Integer.parseInt(tokens.get(index + 1));
        } catch (Exception error) {
            return 0;
        }
    }

    public static boolean isRecommended(Channel channel) {
        return channel != null && variant(words(channel.name)) == RECOMMENDED;
    }

    // M+ LaLiga y DAZN LaLiga: la senal buena es la 4; si no esta, la mas alta.
    private static boolean laligaSignal(List<String> tokens) {
        return tokens.contains("laliga") && (tokens.contains("m") || tokens.contains("dazn"));
    }

    // La senal que se abre por defecto en un partido: la 4 o, en M+ / DAZN
    // LaLiga, la numerada que elige el buscador.
    public static boolean isPreferred(Channel channel) {
        if (channel == null) {
            return false;
        }
        List<String> tokens = words(channel.name);
        int number = variant(tokens);
        return number == RECOMMENDED || (number > 0 && laligaSignal(tokens));
    }

    // Cuanto se parece un canal de la lista a la senal que pide el partido.
    // La senal recomendada (4) gana siempre que exista; despues, el nombre exacto.
    private static int rank(List<String> candidate, List<String> target, String name) {
        boolean same = candidate.equals(target);
        if (!same && !inside(candidate, target) && !inside(target, candidate)) {
            return -1;
        }
        int number = variant(candidate);
        int score;
        if (number == RECOMMENDED) {
            score = 200;
        } else if (same) {
            score = 100;
        } else if (number > 0 && laligaSignal(target) && laligaSignal(candidate)) {
            // En M+ / DAZN LaLiga la senal numerada va antes que la simple.
            score = 150 + number;
        } else if (number > 0) {
            score = 60;
        } else {
            score = 50;
        }
        if (hasHd(name)) {
            score += 5;
        }
        return score;
    }

    // Devuelve el canal de la lista M3U que corresponde al partido, o null si no esta.
    public static Channel match(String signal, List<Channel> channels) {
        List<String> target = words(signal);
        if (target.isEmpty() || channels == null || channels.isEmpty()) {
            return null;
        }

        Channel best = null;
        int bestScore = -1;
        for (Channel channel : channels) {
            if (channel == null || channel.url == null || channel.url.isEmpty()) {
                continue;
            }
            int score = rank(words(channel.name), target, channel.name);
            if (score > bestScore) {
                bestScore = score;
                best = channel;
            }
        }
        return best;
    }

    public static String find(String signal, List<Channel> channels) {
        Channel channel = match(signal, channels);
        return channel == null ? null : channel.url;
    }
}
