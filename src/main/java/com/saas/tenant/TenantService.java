package com.saas.tenant;

import com.saas.tenant.exception.TenantNotFoundException;
import lombok.RequiredArgsConstructor;
import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TenantService {

    private static final Logger log = LoggerFactory.getLogger(TenantService.class);

    private final TenantRepository tenantRepository;
    private final TenantDataSourceProvider provider;
    private final DataSource masterDataSource;

    @Value("${spring.datasource.master.url}")
    private String masterUrl;

    @Value("${spring.datasource.master.username}")
    private String masterUsername;

    @Value("${spring.datasource.master.password}")
    private String masterPassword;

    /**
     * Naya tenant onboard karta hai:
     * 1. Schema name validate
     * 2. PostgreSQL me database create karta hai (saas_tenant_xyz)
     * 3. Flyway se tenant DB me tables banata hai
     * 4. Master DB me tenant record daalta hai
     */
    @Transactional
    public Tenant createTenant(String name, String subdomain, String ownerEmail) {

        String schema = sanitize(subdomain);

        if (tenantRepository.existsBySchemaName(schema)) {
            throw new IllegalArgumentException("Tenant already exists: " + schema);
        }

        log.info("Creating tenant [{}] with schema [{}]", name, schema);

        // 1. PostgreSQL me database create karo
        createDatabase(schema);

        // 2. Tenant DB me Flyway migration chalao
        runTenantMigration(schema);

        // 3. Master DB me tenant record
        Tenant tenant = new Tenant();
        tenant.setName(name);
        tenant.setSchemaName(schema);
        tenant.setSubdomain(schema);
        tenant.setOwnerEmail(ownerEmail);
        tenant.setStatus(Tenant.TenantStatus.ACTIVE);

        return tenantRepository.save(tenant);
    }

    public Tenant getBySubdomain(String subdomain) {
        return tenantRepository.findBySubdomain(subdomain)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found: " + subdomain));
    }

    public List<Tenant> listAll() {
        return tenantRepository.findAll();
    }

    // ----------------------------------------------------------------------
    // Internal helpers
    // ----------------------------------------------------------------------

    private void createDatabase(String schema) {
        String dbName = "saas_tenant_" + schema;
        try (Connection conn = masterDataSource.getConnection();
             Statement stmt = conn.createStatement()) {

            // Idempotent — agar already bana hai toh skip
            stmt.execute("CREATE DATABASE " + dbName);
            log.info("Database created: {}", dbName);

        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("already exists")) {
                log.warn("Database already exists, skipping: {}", dbName);
            } else {
                throw new RuntimeException("Failed to create tenant DB: " + dbName, e);
            }
        }
    }

    private void runTenantMigration(String schema) {
        DataSource tenantDs = provider.createDataSourceForTenant(schema);

        Flyway flyway = Flyway.configure()
                .dataSource(tenantDs)
                .locations("classpath:db/migration/tenant")
                .baselineOnMigrate(true)
                .load();

        flyway.migrate();
        log.info("Flyway migration completed for tenant [{}]", schema);
    }

    private String sanitize(String input) {
        if (input == null || !input.matches("[a-z0-9]{3,40}")) {
            throw new IllegalArgumentException(
                    "Subdomain must be 3-40 lowercase letters/numbers only");
        }
        return input;
    }
}