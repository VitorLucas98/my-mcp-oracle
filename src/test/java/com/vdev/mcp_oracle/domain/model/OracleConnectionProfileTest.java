package com.vdev.mcp_oracle.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OracleConnectionProfileTest {

    @Test
    @DisplayName("buildJdbcUrl with SERVICE_NAME produces thin driver URL with slash format")
    void shouldBuildJdbcUrlWithServiceName() {
        OracleConnectionProfile profile = new OracleConnectionProfile(
                "test-id",
                "Prod DB",
                "dbhost.example.com",
                1521,
                OracleConnectionType.SERVICE_NAME,
                "FREEPDB1",
                null,
                null,
                "app_user",
                Secret.of("secret123"),
                "HR"
        );

        assertThat(profile.buildJdbcUrl()).isEqualTo("jdbc:oracle:thin:@//dbhost.example.com:1521/FREEPDB1");
    }

    @Test
    @DisplayName("buildJdbcUrl with SID produces thin driver URL with colon format")
    void shouldBuildJdbcUrlWithSid() {
        OracleConnectionProfile profile = new OracleConnectionProfile(
                "test-id",
                "Legacy DB",
                "dbhost.example.com",
                1522,
                OracleConnectionType.SID,
                null,
                "ORCL",
                null,
                "app_user",
                Secret.of("secret123"),
                "SCOTT"
        );

        assertThat(profile.buildJdbcUrl()).isEqualTo("jdbc:oracle:thin:@dbhost.example.com:1522:ORCL");
    }

    @Test
    @DisplayName("buildJdbcUrl with DIRECT_URL returns custom connection string")
    void shouldBuildJdbcUrlWithDirectUrl() {
        String customUrl = "jdbc:oracle:thin:@(DESCRIPTION=(ADDRESS=(PROTOCOL=TCP)(HOST=dbhost)(PORT=1521))(CONNECT_DATA=(SERVER=DEDICATED)(SERVICE_NAME=pdb1)))";
        OracleConnectionProfile profile = new OracleConnectionProfile(
                "test-id",
                "Custom DB",
                "dbhost",
                1521,
                OracleConnectionType.DIRECT_URL,
                null,
                null,
                customUrl,
                "app_user",
                Secret.of("secret123"),
                null
        );

        assertThat(profile.buildJdbcUrl()).isEqualTo(customUrl);
    }

    @Test
    @DisplayName("buildJdbcUrl defaults to FREEPDB1 service name when serviceName is null or blank")
    void shouldDefaultServiceNameWhenBlankOrNull() {
        OracleConnectionProfile profileNull = new OracleConnectionProfile(
                "test-id",
                "Local DB",
                "localhost",
                1521,
                OracleConnectionType.SERVICE_NAME,
                null,
                null,
                null,
                "system",
                Secret.of("secret"),
                null
        );

        OracleConnectionProfile profileBlank = new OracleConnectionProfile(
                "test-id",
                "Local DB",
                "localhost",
                1521,
                OracleConnectionType.SERVICE_NAME,
                "   ",
                null,
                null,
                "system",
                Secret.of("secret"),
                null
        );

        assertThat(profileNull.buildJdbcUrl()).isEqualTo("jdbc:oracle:thin:@//localhost:1521/FREEPDB1");
        assertThat(profileBlank.buildJdbcUrl()).isEqualTo("jdbc:oracle:thin:@//localhost:1521/FREEPDB1");
    }

    @Test
    @DisplayName("buildJdbcUrl trims whitespace on serviceName, sid, and customJdbcUrl")
    void shouldTrimWhitespace() {
        OracleConnectionProfile profileService = new OracleConnectionProfile(
                "test-id", "DB", "localhost", 1521, OracleConnectionType.SERVICE_NAME, "  XEPDB1  ", null, null, "u", Secret.of("p"), null
        );
        OracleConnectionProfile profileSid = new OracleConnectionProfile(
                "test-id", "DB", "localhost", 1521, OracleConnectionType.SID, null, "  XE  ", null, "u", Secret.of("p"), null
        );
        OracleConnectionProfile profileDirect = new OracleConnectionProfile(
                "test-id", "DB", "localhost", 1521, OracleConnectionType.DIRECT_URL, null, null, "  jdbc:oracle:thin:@localhost:1521:XE  ", "u", Secret.of("p"), null
        );

        assertThat(profileService.buildJdbcUrl()).isEqualTo("jdbc:oracle:thin:@//localhost:1521/XEPDB1");
        assertThat(profileSid.buildJdbcUrl()).isEqualTo("jdbc:oracle:thin:@localhost:1521:XE");
        assertThat(profileDirect.buildJdbcUrl()).isEqualTo("jdbc:oracle:thin:@localhost:1521:XE");
    }

    @Test
    @DisplayName("Constructor throws NullPointerException when connectionType is null")
    void shouldThrowWhenConnectionTypeIsNull() {
        assertThatThrownBy(() -> new OracleConnectionProfile(
                "test-id", "DB", "localhost", 1521, null, "FREEPDB1", null, null, "u", Secret.of("p"), null
        )).isInstanceOf(NullPointerException.class)
          .hasMessageContaining("connectionType must not be null");
    }
}
