package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.DescribeTableRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.DescribeTableResponse;
import com.vdev.mcp_oracle.application.port.in.DescribeTableUseCase;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.model.TableMetadata;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class DescribeTableTool {

    private final DescribeTableUseCase describeTableUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public DescribeTableTool(DescribeTableUseCase describeTableUseCase, ExceptionToErrorMapper errorMapper) {
        this.describeTableUseCase = describeTableUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "Get structural details of an authorized table, including columns, types, size, nullability and ordinal position")
    public DescribeTableResponse describeTable(DescribeTableRequest request) {
        try {
            if (request == null) {
                throw new InvalidToolInputException("request", "Request body cannot be null");
            }
            if (request.table() == null || request.table().strip().isEmpty()) {
                throw new InvalidToolInputException("table", "Table name must be non-blank");
            }
            
            Optional<TableMetadata> metadataOpt = describeTableUseCase.describeTable(
                    request.connectionId(), request.schema(), request.table());
            if (metadataOpt.isEmpty()) {
                return DescribeTableResponse.failure(errorMapper.mapNotFound());
            }
            TableMetadata metadata = metadataOpt.get();
            return DescribeTableResponse.success(metadata.schema(), metadata.tableName(), metadata.columns());
        } catch (Exception e) {
            return DescribeTableResponse.failure(errorMapper.map(e));
        }
    }
}
