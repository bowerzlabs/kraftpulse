package com.bowerzlabs.kraftpulse.sniffer.jdbc;

import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;
import javax.sql.DataSource;

public class JdbcDataSourceProxy {

    /**
     * Wraps a target DataSource with datasource-proxy, registering our custom execution listener.
     *
     * @param targetDataSource The original application DataSource (e.g. HikariCP)
     * @param listener         The query execution listener to collect metrics
     * @param dataSourceName   Logical name for identification in KraftPulse
     * @return A proxied DataSource instance
     */
    public static DataSource wrap(DataSource targetDataSource, JdbcQueryExecutionListener listener, String dataSourceName) {
        return ProxyDataSourceBuilder.create(targetDataSource)
                .name(dataSourceName)
                .listener(listener)
                .build();
    }
}