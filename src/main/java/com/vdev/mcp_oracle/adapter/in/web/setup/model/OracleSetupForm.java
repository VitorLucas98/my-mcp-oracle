package com.vdev.mcp_oracle.adapter.in.web.setup.model;

import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionType;
import com.vdev.mcp_oracle.domain.model.Secret;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Web form backing bean for Oracle connection configuration.
 */
public class OracleSetupForm {

    @NotBlank(message = "Connection name is required")
    private String connectionName = "Development";

    @NotBlank(message = "Host is required")
    private String host = "localhost";

    @Min(value = 1, message = "Port must be at least 1")
    @Max(value = 65535, message = "Port must be at most 65535")
    private int port = 1521;

    @NotNull(message = "Connection type is required")
    private OracleConnectionType connectionType = OracleConnectionType.SERVICE_NAME;

    private String serviceName = "FREEPDB1";

    private String sid;

    private String customJdbcUrl;

    @NotBlank(message = "Username is required")
    private String username;

    private String password;

    private String defaultSchema;

    public OracleSetupForm() {
    }

    public static OracleSetupForm fromDomainProfile(OracleConnectionProfile profile) {
        if (profile == null) {
            return new OracleSetupForm();
        }
        OracleSetupForm form = new OracleSetupForm();
        form.setConnectionName(profile.connectionName());
        form.setHost(profile.host());
        form.setPort(profile.port() > 0 ? profile.port() : 1521);
        form.setConnectionType(profile.connectionType() != null ? profile.connectionType() : OracleConnectionType.SERVICE_NAME);
        form.setServiceName(profile.serviceName());
        form.setSid(profile.sid());
        form.setCustomJdbcUrl(profile.customJdbcUrl());
        form.setUsername(profile.username());
        form.setDefaultSchema(profile.defaultSchema());
        // Do not copy password to form for security
        return form;
    }

    public OracleConnectionProfile toDomainProfile(String profileId, Secret fallbackPassword) {
        String effectiveId = (profileId != null && !profileId.isBlank()) ? profileId : UUID.randomUUID().toString();
        Secret effectivePassword;
        if (password != null && !password.isBlank()) {
            effectivePassword = Secret.of(password);
        } else if (fallbackPassword != null && !fallbackPassword.isEmpty()) {
            effectivePassword = fallbackPassword;
        } else {
            effectivePassword = Secret.of("");
        }

        return new OracleConnectionProfile(
                effectiveId,
                connectionName != null ? connectionName.trim() : "Oracle Connection",
                host != null ? host.trim() : "localhost",
                port,
                connectionType != null ? connectionType : OracleConnectionType.SERVICE_NAME,
                serviceName != null ? serviceName.trim() : null,
                sid != null ? sid.trim() : null,
                customJdbcUrl != null ? customJdbcUrl.trim() : null,
                username != null ? username.trim() : "",
                effectivePassword,
                (defaultSchema != null && !defaultSchema.isBlank()) ? defaultSchema.trim().toUpperCase() : null
        );
    }

    // Getters and Setters

    public String getConnectionName() {
        return connectionName;
    }

    public void setConnectionName(String connectionName) {
        this.connectionName = connectionName;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public OracleConnectionType getConnectionType() {
        return connectionType;
    }

    public void setConnectionType(OracleConnectionType connectionType) {
        this.connectionType = connectionType;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public String getSid() {
        return sid;
    }

    public void setSid(String sid) {
        this.sid = sid;
    }

    public String getCustomJdbcUrl() {
        return customJdbcUrl;
    }

    public void setCustomJdbcUrl(String customJdbcUrl) {
        this.customJdbcUrl = customJdbcUrl;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getDefaultSchema() {
        return defaultSchema;
    }

    public void setDefaultSchema(String defaultSchema) {
        this.defaultSchema = defaultSchema;
    }
}
