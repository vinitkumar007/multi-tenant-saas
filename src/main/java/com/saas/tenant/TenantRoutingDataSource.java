package com.saas.tenant;

import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

import javax.sql.DataSource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

@Setter
public class TenantRoutingDataSource extends AbstractRoutingDataSource {

    private static final Logger log = LoggerFactory.getLogger(TenantRoutingDataSource.class);

    private DataSource masterDataSource;
    private Function<String, DataSource> tenantDataSourceFactory;

    private final Map<Object, DataSource> tenantCache = new ConcurrentHashMap<>();

    @Override
    protected Object determineCurrentLookupKey() {
        return TenantContext.getTenantId();
    }

    @Override
    protected DataSource determineTargetDataSource() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            return masterDataSource;
        }

        DataSource cached = tenantCache.get(tenantId);
        if (cached != null) return cached;

        synchronized (this) {
            cached = tenantCache.get(tenantId);
            if (cached != null) return cached;

            DataSource ds = tenantDataSourceFactory.apply(tenantId);
            tenantCache.put(tenantId, ds);
            log.info("Created DataSource for tenant [{}]", tenantId);
            return ds;
        }
    }

    public void evictTenant(String tenantId) {
        DataSource ds = tenantCache.remove(tenantId);
        if (ds instanceof AutoCloseable ac) {
            try { ac.close(); } catch (Exception ignored) {}
        }
    }
}