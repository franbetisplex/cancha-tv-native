package com.canchatv.nativeapp;

import android.content.Context;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.Writer;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class EpgLoader {

    private static final long CACHE_TTL = 1L * 60 * 60 * 1000;
    private static final long WINDOW_BACK = 2L * 60 * 60 * 1000;
    private static final long WINDOW_AHEAD = 24L * 60 * 60 * 1000;
    private static final int MAX_PER_CHANNEL = 40;

    private static final Comparator<Programme> BY_START = new Comparator<Programme>() {
        @Override
        public int compare(Programme left, Programme right) {
            return Long.compare(left.start, right.start);
        }
    };

    // Nombre de canal comparable entre la lista M3U y la guia.
    public static String key(String name) {
        String text = Names.normalize(name);
        text = text.replaceAll("\\b(fhd|uhd|hd|sd|4k|hevc|h265)\\b", " ");
        return text.replaceAll("\\s+", " ").trim();
    }

    public static Map<String, List<Programme>> load(Context context, List<Channel> channels) throws Exception {
        Set<String> wanted = new HashSet<>();
        for (Channel channel : channels) {
            wanted.add(key(channel.name));
        }

        File cache = new File(context.getFilesDir(), "epg_cache.txt");
        if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < CACHE_TTL) {
            Map<String, List<Programme>> stored = readCache(cache, wanted);
            if (!stored.isEmpty()) {
                return stored;
            }
        }

        Map<String, List<Programme>> data = download(wanted);
        writeCache(cache, data);
        return data;
    }

    private static Map<String, List<Programme>> download(Set<String> wanted) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(Config.EPG_URL).openConnection();
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(90000);
        connection.setRequestProperty("User-Agent", Config.USER_AGENT);
        InputStream input = connection.getInputStream();
        try {
            return parse(input, wanted);
        } finally {
            input.close();
            connection.disconnect();
        }
    }

    private static Map<String, List<Programme>> parse(InputStream input, Set<String> wanted) throws Exception {
        Map<String, List<Programme>> result = new HashMap<>();
        Map<String, String> idToKey = new HashMap<>();
        SimpleDateFormat format = new SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US);
        long now = System.currentTimeMillis();

        XmlPullParser parser = Xml.newPullParser();
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        parser.setInput(input, null);

        String channelId = null;
        boolean inChannel = false;
        String programmeChannel = null;
        long start = 0L;
        long stop = 0L;
        String title = null;

        int event = parser.getEventType();
        while (event != XmlPullParser.END_DOCUMENT) {
            String tag = parser.getName();

            if (event == XmlPullParser.START_TAG) {
                if ("channel".equals(tag)) {
                    channelId = parser.getAttributeValue(null, "id");
                    inChannel = true;
                } else if ("display-name".equals(tag) && inChannel) {
                    String label = parser.nextText();
                    if (channelId != null && !idToKey.containsKey(channelId)) {
                        idToKey.put(channelId, key(label));
                    }
                } else if ("programme".equals(tag)) {
                    programmeChannel = parser.getAttributeValue(null, "channel");
                    start = time(format, parser.getAttributeValue(null, "start"));
                    stop = time(format, parser.getAttributeValue(null, "stop"));
                    title = null;
                } else if ("title".equals(tag) && programmeChannel != null) {
                    title = parser.nextText().trim();
                }
            } else if (event == XmlPullParser.END_TAG) {
                if ("channel".equals(tag)) {
                    inChannel = false;
                    channelId = null;
                } else if ("programme".equals(tag)) {
                    if (programmeChannel != null && title != null && stop > start
                            && stop > now - WINDOW_BACK && start < now + WINDOW_AHEAD) {
                        String mapped = idToKey.get(programmeChannel);
                        String channelKey = mapped != null ? mapped : key(programmeChannel);
                        if (wanted.contains(channelKey)) {
                            List<Programme> list = result.get(channelKey);
                            if (list == null) {
                                list = new ArrayList<>();
                                result.put(channelKey, list);
                            }
                            if (list.size() < MAX_PER_CHANNEL) {
                                list.add(new Programme(start, stop, title));
                            }
                        }
                    }
                    programmeChannel = null;
                    title = null;
                }
            }

            event = parser.next();
        }

        for (List<Programme> list : result.values()) {
            Collections.sort(list, BY_START);
        }
        return result;
    }

    private static long time(SimpleDateFormat format, String value) {
        if (value == null) {
            return 0L;
        }
        String text = value.trim();
        try {
            return format.parse(text).getTime();
        } catch (Exception ignored) {
        }
        try {
            SimpleDateFormat plain = new SimpleDateFormat("yyyyMMddHHmmss", Locale.US);
            plain.setTimeZone(TimeZone.getTimeZone("UTC"));
            return plain.parse(text).getTime();
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private static Map<String, List<Programme>> readCache(File cache, Set<String> wanted) {
        Map<String, List<Programme>> result = new HashMap<>();
        long now = System.currentTimeMillis();
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader(cache));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\t");
                if (parts.length < 4) {
                    continue;
                }
                String channelKey = parts[0];
                if (!wanted.contains(channelKey)) {
                    continue;
                }
                long start = Long.parseLong(parts[1]);
                long stop = Long.parseLong(parts[2]);
                if (stop <= now - WINDOW_BACK || start >= now + WINDOW_AHEAD) {
                    continue;
                }
                List<Programme> list = result.get(channelKey);
                if (list == null) {
                    list = new ArrayList<>();
                    result.put(channelKey, list);
                }
                if (list.size() < MAX_PER_CHANNEL) {
                    list.add(new Programme(start, stop, parts[3]));
                }
            }
        } catch (Exception ignored) {
            return new HashMap<>();
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {
                }
            }
        }

        for (List<Programme> list : result.values()) {
            Collections.sort(list, BY_START);
        }
        return result;
    }

    private static void writeCache(File cache, Map<String, List<Programme>> data) {
        Writer writer = null;
        try {
            writer = new FileWriter(cache);
            writer.write("#" + System.currentTimeMillis() + "\n");
            for (Map.Entry<String, List<Programme>> entry : data.entrySet()) {
                for (Programme programme : entry.getValue()) {
                    String title = programme.title.replace("\t", " ").replace("\n", " ");
                    writer.write(entry.getKey() + "\t" + programme.start + "\t" + programme.stop + "\t" + title + "\n");
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (Exception ignored) {
                }
            }
        }
    }
}
