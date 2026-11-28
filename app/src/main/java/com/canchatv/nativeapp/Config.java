package com.canchatv.nativeapp;

public class Config {

    // La web sirve la lista M3U y los partidos con sus senales ya enlazadas.
    public static final String STREAMS_URL = "https://canchatv.base44.app/functions/m3uExport?access=ArFSXTUn_6WNdbOO-59NDPDOdOuHqKia7uP9HTqGh_8";

    // Agenda de partidos de la web: escudos, colores y canales de cada partido.
    public static final String MATCHES_URL = "https://canchatv.base44.app/functions/tvMatches";

    // Guia de programacion (XMLTV) del proveedor.
    public static final String EPG_URL = "http://fr3d0m.tebasya.work:8080/xmltv.php?username=diegocamposvigo&password=YusEscRlNy";

    public static final String USER_AGENT = "CanchaTV/1.0";
}
