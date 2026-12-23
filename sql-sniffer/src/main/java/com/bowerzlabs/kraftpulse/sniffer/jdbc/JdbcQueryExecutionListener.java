package com.bowerzlabs.kraftpulse.sniffer.jdbc;

import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;
import net.ttddyy.dsproxy.listener.QueryExecutionListener;

import java.util.List;
import java.util.function.BiConsumer;

public class JdbcQueryExecutionListener implements QueryExecutionListener {



    private final BiConsumer<ExecutionInfo, List<QueryInfo>> onQueryExecuted;

    public JdbcQueryExecutionListener(BiConsumer<ExecutionInfo, List<QueryInfo>> onQueryExecuted) {
        this.onQueryExecuted = onQueryExecuted;
    }

    @Override
    public void beforeQuery(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {
        // Hook available prior to query execution if pre-timing is required
    }

    @Override
    public void afterQuery(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {
        if (onQueryExecuted != null) {
            onQueryExecuted.accept(execInfo, queryInfoList);
        }
    }
}