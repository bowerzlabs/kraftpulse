package com.bowerzlabs.kraftpulse.sniffer.jdbc;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads database product, host, port and user once, on a background thread.
 * It never borrows a connection on the caller's thread, so it cannot starve a small pool.
 * Module: sql-sniffer
 */
public class DatabaseInfoResolver {

    private static final Pattern URL = Pattern.compile("jdbc:[^:]+://(?:[^@/]*@)?([^:/?;,]+)(?::(\\d+))?");

    private final DataSource target;
    private final AtomicBoolean loading = new AtomicBoolean(false);
    private volatile DatabaseInfo info = DatabaseInfo.UNKNOWN;
    private volatile boolean loaded = false;

    /** @param target the ORIGINAL (unproxied) data source */
    public DatabaseInfoResolver(DataSource target) {
        this.target = target;
    }

    public DatabaseInfo get() {
        if (!loaded && loading.compareAndSet(false, true)) {
            Thread t = new Thread(this::load, "kraftpulse-db-info");
            t.setDaemon(true);
            t.start();
        }
        return info;
    }

    private void load() {
        try (Connection c = target.getConnection()) {
            DatabaseMetaData m = c.getMetaData();
            String url = m.getURL() == null ? "" : m.getURL();
            Matcher matcher = URL.matcher(url);
            boolean found = matcher.find();
            String host = found ? matcher.group(1) : "localhost";
            int port = (found && matcher.group(2) != null) ? Integer.parseInt(matcher.group(2)) : -1;
            String product = m.getDatabaseProductName() == null ? "UNKNOWN" : m.getDatabaseProductName().toUpperCase();
            info = new DatabaseInfo(product, c.getCatalog(), host, port, m.getUserName());
            loaded = true;
        } catch (Exception ignored) {
            loading.set(false); // try again on a later query
        }
    }
}