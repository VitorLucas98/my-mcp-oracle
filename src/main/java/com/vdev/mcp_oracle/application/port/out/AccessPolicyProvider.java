package com.vdev.mcp_oracle.application.port.out;

import com.vdev.mcp_oracle.domain.policy.AccessPolicy;

public interface AccessPolicyProvider {
    AccessPolicy getAccessPolicy();
}
