package com.vdev.mcp_oracle.infrastructure.observability;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.jdbc.health.DataSourceHealthIndicator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * Reports Oracle reachability as its own "oracle" component in
 * {@code /actuator/health}, layered on Spring Boot's standard
 * {@link DataSourceHealthIndicator} (the same mechanism backing the default
 * "db" contributor) but using an Oracle-native validation query rather than
 * a generic {@code isValid()} check (FR-031).
 */
@Component("oracleHealthIndicator")
public class OracleHealthIndicator extends DataSourceHealthIndicator {

    private static final String ORACLE_VALIDATION_QUERY = "SELECT 1 FROM DUAL";

    public OracleHealthIndicator(DataSource dataSource) {
        super(dataSource, ORACLE_VALIDATION_QUERY);
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) throws Exception {
        super.doHealthCheck(builder);
        builder.withDetail("database", "oracle");
    }
}
