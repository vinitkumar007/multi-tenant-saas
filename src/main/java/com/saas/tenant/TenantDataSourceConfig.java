package com.saas.tenant;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import javax.sql.DataSource;
import java.util.HashMap;

@Configuration
public class TenantDataSourceConfig {

    /** 1. Master DataSource */
    @Bean(name = "masterDataSource")
    @ConfigurationProperties("spring.datasource.master")
    public DataSource masterDataSource() {
        return new HikariDataSource();
    }

    /** 2. Routing DataSource — PRIMARY (JPA isi ko use karega) */
    @Bean(name = "routingDataSource")
    @Primary
    public DataSource routingDataSource(
            @Qualifier("masterDataSource") DataSource masterDataSource,
            TenantDataSourceProvider provider) {

        TenantRoutingDataSource routing = new TenantRoutingDataSource();
        routing.setMasterDataSource(masterDataSource);
        routing.setTenantDataSourceFactory(provider::createDataSourceForTenant);
        routing.setTargetDataSources(new HashMap<>());
        routing.setDefaultTargetDataSource(masterDataSource);
        return routing;
    }
}