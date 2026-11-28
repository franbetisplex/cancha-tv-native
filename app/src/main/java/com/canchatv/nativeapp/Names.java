package com.canchatv.nativeapp;

import java.text.Normalizer;
import java.util.Map;

public class Names {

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

    // Busca el canal de la lista M3U que corresponde a la senal del partido.
    public static String find(String signal, Map<String, String> streams) {
        String target = normalize(signal);
        if (target.length() < 4 || streams == null || streams.isEmpty()) {
            return null;
        }
        if (streams.containsKey(target)) {
            return streams.get(target);
        }

        String bestKey = null;
        for (String key : streams.keySet()) {
            if (key.length() < 4) {
                continue;
            }
            if (key.contains(target) || target.contains(key)) {
                if (bestKey == null || key.length() > bestKey.length()) {
                    bestKey = key;
                }
            }
        }
        return bestKey == null ? null : streams.get(bestKey);
    }
}
