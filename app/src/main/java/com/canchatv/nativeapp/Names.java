package com.canchatv.nativeapp;

import java.text.Normalizer;
import java.util.List;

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

    // "DAZN LaLiga HD" y "DAZN LaLiga" son el mismo canal.
    private static String clean(String value) {
        String text = normalize(value);
        text = text.replaceAll("\\b(fhd|uhd|hd|sd|4k|8k|hevc|h265|h264|1080p|720p)\\b", " ");
        return text.replaceAll("\\s+", " ").trim();
    }

    // Calidad alta: entre varias senales iguales se queda la ultima que la tenga.
    private static boolean hasHd(String value) {
        String text = normalize(value);
        return text.contains("hd") || text.contains("uhd") || text.contains("4k");
    }

    // Devuelve la senal de la lista M3U que corresponde al partido, o null si no esta.
    public static String find(String signal, List<Channel> channels) {
        String target = clean(signal);
        if (target.length() < 3 || channels == null || channels.isEmpty()) {
            return null;
        }

        Channel exact = null;
        Channel partial = null;

        for (Channel channel : channels) {
            if (channel == null || channel.url == null || channel.url.isEmpty()) {
                continue;
            }
            String candidate = clean(channel.name);
            if (candidate.length() < 3) {
                continue;
            }
            if (candidate.equals(target)) {
                if (exact == null || hasHd(channel.name) || !hasHd(exact.name)) {
                    exact = channel;
                }
            } else if (wordsInside(target, candidate) || wordsInside(candidate, target)) {
                if (partial == null || hasHd(channel.name) || !hasHd(partial.name)) {
                    partial = channel;
                }
            }
        }

        Channel found = exact != null ? exact : partial;
        return found == null ? null : found.url;
    }

    private static boolean wordsInside(String inner, String outer) {
        String[] words = inner.split(" ");
        if (words.length == 0) {
            return false;
        }
        for (String word : words) {
            if (word.length() < 3 || !outer.contains(word)) {
                return false;
            }
        }
        return true;
    }
}
