package com.canchatv.nativeapp;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Dns;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

// Toda la app resuelve los nombres por el DNS de Cloudflare (1.1.1.1).
public class CloudflareDns implements Dns {

    private static final String ENDPOINT = "https://1.1.1.1/dns-query";
    private static final long TTL = 10L * 60 * 1000;
    private static final Pattern ANSWER = Pattern.compile(
            "\"type\"\\s*:\\s*1\\s*,\\s*\"TTL\"\\s*:\\s*\\d+\\s*,\\s*\"data\"\\s*:\\s*\"([0-9.]+)\"");

    private static final Map<String, Entry> CACHE = new HashMap<>();

    // Cliente sin DNS propio: solo habla con 1.1.1.1, que es una direccion IP.
    private static final OkHttpClient BOOTSTRAP = new OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build();

    private static class Entry {
        List<InetAddress> addresses;
        long expires;
    }

    @Override
    public List<InetAddress> lookup(String hostname) throws UnknownHostException {
        if (hostname == null || hostname.isEmpty()) {
            throw new UnknownHostException("sin nombre");
        }
        if (isAddress(hostname)) {
            return Dns.SYSTEM.lookup(hostname);
        }

        synchronized (CACHE) {
            Entry stored = CACHE.get(hostname);
            if (stored != null && stored.expires > System.currentTimeMillis()) {
                return stored.addresses;
            }
        }

        List<InetAddress> found = query(hostname);
        if (found.isEmpty()) {
            return Dns.SYSTEM.lookup(hostname);
        }

        Entry entry = new Entry();
        entry.addresses = found;
        entry.expires = System.currentTimeMillis() + TTL;
        synchronized (CACHE) {
            CACHE.put(hostname, entry);
        }
        return found;
    }

    private static boolean isAddress(String hostname) {
        return hostname.matches("[0-9.]+") || hostname.contains(":");
    }

    private List<InetAddress> query(String hostname) {
        List<InetAddress> addresses = new ArrayList<>();
        Response response = null;
        try {
            HttpUrl url = HttpUrl.parse(ENDPOINT).newBuilder()
                    .addQueryParameter("name", hostname)
                    .addQueryParameter("type", "A")
                    .build();
            Request request = new Request.Builder()
                    .url(url)
                    .header("accept", "application/dns-json")
                    .build();
            response = BOOTSTRAP.newCall(request).execute();
            String body = response.body().string();
            Matcher matcher = ANSWER.matcher(body);
            while (matcher.find()) {
                addresses.add(InetAddress.getByName(matcher.group(1)));
            }
        } catch (Exception ignored) {
            addresses.clear();
        } finally {
            if (response != null) {
                response.close();
            }
        }
        return addresses;
    }
}
