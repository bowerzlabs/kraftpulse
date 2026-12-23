package com.bowerzlabs.kraftpulse.sniffer.jdbc;

/** Module: sql-sniffer */
public record DatabaseInfo(String product, String catalog, String host, int port, String user) {

    public static final DatabaseInfo UNKNOWN = new DatabaseInfo("UNKNOWN", null, null, -1, null);
}