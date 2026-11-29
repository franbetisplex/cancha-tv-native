package com.canchatv.nativeapp;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import okhttp3.Dns;
import okhttp3.OkHttpClient;

public class Config {

    public static final String STREAMS_URL = "https://canchatv.base44.app/functions/m3uExport?access=ArFSXTUn_6WNdbOO-59NDPDOdOuHqKia7uP9HTqGh_8";
    public static final String MATCHES_URL = "https://canchatv.base44.app/functions/tvMatches";
    public static final String EPG_URL = "http://fr3d0m.tebasya.work:8080/xmltv.php?username=diegocamposvigo&password=YusEscRlNy";
    public static final String USER_AGENT = "CanchaTV/1.0";

    public static final Dns DNS_1_1_1_1 = new Dns() {
        @Override
        public List<InetAddress> lookup(String hostname) throws UnknownHostException {
            return Arrays.asList(InetAddress.getAllByName("1.1.1.1"));
        }
    };

    public static OkHttpClient getClient() {
        return new OkHttpClient.Builder()
                .dns(DNS_1_1_1_1)
                .build();
    }
}