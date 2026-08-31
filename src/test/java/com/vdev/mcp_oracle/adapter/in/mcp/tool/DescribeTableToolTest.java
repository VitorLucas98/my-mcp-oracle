package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.DescribeTableRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.DescribeTableResponse;
import com.vdev.mcp_oracle.application.port.in.DescribeTableUseCase;
import com.vdev.mcp_oracle.domain.model.ColumnMetadata;
import com.vdev.mcp_oracle.domain.model.TableMetadata;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorCode;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DescribeTableToolTest {

    private DescribeTableUseCase describeTableUseCase;
    private ExceptionToErrorMapper errorMapper;
    private DescribeTableTool describeTableTool;

    @BeforeEach
    void setUp() {
        describeTableUseCase = mock(DescribeTableUseCase.class);
        errorMapper = mock(ExceptionToErrorMapper.class);
        describeTableTool = new DescribeTableTool(describeTableUseCase, errorMapper);
    }

    @Test
    void describeTable_success() {
        DescribeTableRequest request = new DescribeTableRequest("HR", "EMPLOYEES");
        TableMetadata metadata = new TableMetadata("HR", "EMPLOYEES", List.of(
            new ColumnMetadata("ID", "NUMBER", 10, false, 1)
        ));
        
        when(describeTableUseCase.describeTable(null, "HR", "EMPLOYEES")).thenReturn(Optional.of(metadata));
        
        DescribeTableResponse response = describeTableTool.describeTable(request);
        
        assertNotNull(response);
        assertEquals("HR", response.schema());
        assertEquals("EMPLOYEES", response.tableName());
        assertEquals(1, response.columns().size());
        assertNull(response.error());
    }

    @Test
    void describeTable_nullRequest_returnsFailure() {
        when(errorMapper.map(any())).thenReturn(new ErrorResponse(ErrorCode.INVALID_INPUT, "Request body cannot be null"));
        
        DescribeTableResponse response = describeTableTool.describeTable(null);
        
        assertNotNull(response);
        assertNull(response.tableName());
        assertNotNull(response.error());
        assertEquals(ErrorCode.INVALID_INPUT, response.error().errorCode());
    }

    @Test
    void describeTable_blankTable_returnsFailure() {
        DescribeTableRequest request = new DescribeTableRequest("HR", "  ");
        when(errorMapper.map(any())).thenReturn(new ErrorResponse(ErrorCode.INVALID_INPUT, "Table name must be non-blank"));
        
        DescribeTableResponse response = describeTableTool.describeTable(request);
        
        assertNotNull(response);
        assertNull(response.tableName());
        assertNotNull(response.error());
        assertEquals(ErrorCode.INVALID_INPUT, response.error().errorCode());
    }

    @Test
    void describeTable_notFound_returnsFailure() {
        DescribeTableRequest request = new DescribeTableRequest("HR", "EMPLOYEES");
        when(describeTableUseCase.describeTable(null, "HR", "EMPLOYEES")).thenReturn(Optional.empty());
        when(errorMapper.mapNotFound()).thenReturn(new ErrorResponse(ErrorCode.NOT_FOUND, "The requested resource was not found."));
        
        DescribeTableResponse response = describeTableTool.describeTable(request);
        
        assertNotNull(response);
        assertNull(response.tableName());
        assertNotNull(response.error());
        assertEquals(ErrorCode.NOT_FOUND, response.error().errorCode());
    }

    @Test
    void describeTable_exceptionThrown_returnsFailure() {
        DescribeTableRequest request = new DescribeTableRequest("HR", "EMPLOYEES");
        when(describeTableUseCase.describeTable(null, "HR", "EMPLOYEES")).thenThrow(new RuntimeException("DB error"));
        when(errorMapper.map(any(RuntimeException.class))).thenReturn(new ErrorResponse(ErrorCode.DATABASE_ERROR, "A database error occurred."));
        
        DescribeTableResponse response = describeTableTool.describeTable(request);
        
        assertNotNull(response);
        assertNull(response.tableName());
        assertNotNull(response.error());
        assertEquals(ErrorCode.DATABASE_ERROR, response.error().errorCode());
    }
}
