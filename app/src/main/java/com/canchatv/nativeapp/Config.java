package com.canchatv.nativeapp;

import java.util.Arrays;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;

public class Config {

    // Datos de la app: partidos con sus senales ya cruzadas y lista de canales.
    public static final String TV_URL = "https://cancha-tv-copy-1a6419b3.base44.app/api/tv";
    public static final String STREAMS_URL = "https://canchatv.base44.app/functions/m3uExport?access=ArFSXTUn_6WNdbOO-59NDPDOdOuHqKia7uP9HTqGh_8";
    public static final String MATCHES_URL = "https://canchatv.base44.app/functions/tvMatches";
    public static final String EPG_URL = "http://fr3d0m.tebasya.work:8080/xmltv.php?username=diegocamposvigo&password=YusEscRlNy";
    public static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    public static OkHttpClient getClient() {
        return new OkHttpClient.Builder()
                .protocols(Arrays.asList(Protocol.HTTP_1_1))
                .followRedirects(true)
                .followSslRedirects(true)
                .build();
    }
}
