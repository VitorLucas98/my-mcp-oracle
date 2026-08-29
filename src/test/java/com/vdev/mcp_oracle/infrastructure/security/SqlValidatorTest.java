package com.vdev.mcp_oracle.infrastructure.security;

import com.vdev.mcp_oracle.domain.exception.InvalidSqlException;
import com.vdev.mcp_oracle.domain.exception.UnsupportedSqlCommandException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlValidatorTest {

    private final SqlValidator sqlValidator = new SqlValidator();

    @Test
    void validate_plainSelect_returnsReferencedTable() {
        List<SqlTableReference> tables = sqlValidator.validate("SELECT id, name FROM app.customers WHERE id = 1");

        assertEquals(1, tables.size());
        assertEquals("app", tables.get(0).schema());
        assertEquals("customers", tables.get(0).tableName());
    }

    @Test
    void validate_selectWithJoin_returnsBothReferencedTables() {
        List<SqlTableReference> tables = sqlValidator.validate(
                "SELECT c.id FROM app.customers c JOIN app.orders o ON o.customer_id = c.id");

        assertEquals(2, tables.stream().map(SqlTableReference::tableName).distinct().count());
        assertTrue(tables.stream().anyMatch(t -> "customers".equals(t.tableName())));
        assertTrue(tables.stream().anyMatch(t -> "orders".equals(t.tableName())));
    }

    @Test
    void validate_selectWithSubquery_returnsTablesFromOuterAndInner() {
        List<SqlTableReference> tables = sqlValidator.validate(
                "SELECT * FROM app.customers WHERE id IN (SELECT customer_id FROM app.orders)");

        assertTrue(tables.stream().anyMatch(t -> "customers".equals(t.tableName())));
        assertTrue(tables.stream().anyMatch(t -> "orders".equals(t.tableName())));
    }

    @Test
    void validate_selectWithOrderBy_isAccepted() {
        List<SqlTableReference> tables = sqlValidator.validate("SELECT * FROM app.customers ORDER BY id DESC");

        assertEquals(1, tables.size());
    }

    @Test
    void validate_unqualifiedTable_returnsNullSchema() {
        List<SqlTableReference> tables = sqlValidator.validate("SELECT * FROM customers");

        assertEquals(1, tables.size());
        assertEquals(null, tables.get(0).schema());
        assertEquals("customers", tables.get(0).tableName());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "INSERT INTO app.customers (id, name) VALUES (1, 'x')",
            "UPDATE app.customers SET name = 'x' WHERE id = 1",
            "DELETE FROM app.customers WHERE id = 1",
            "MERGE INTO app.customers c USING app.staging s ON (c.id = s.id) WHEN MATCHED THEN UPDATE SET c.name = s.name",
            "DROP TABLE app.customers",
            "ALTER TABLE app.customers ADD (age NUMBER)",
            "TRUNCATE TABLE app.customers",
            "CREATE TABLE app.customers (id NUMBER)",
            "GRANT SELECT ON app.customers TO some_user",
            "COMMIT",
            "ROLLBACK",
            "EXECUTE some_proc(1, 2)",
            "CALL some_proc(1, 2)"
    })
    void validate_writeOrAdministrativeStatement_throwsUnsupportedSqlCommandException(String sql) {
        assertThrows(UnsupportedSqlCommandException.class, () -> sqlValidator.validate(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "REVOKE SELECT ON app.customers FROM some_user",
            "BEGIN some_proc(); END;",
            "not even sql",
            "SELECT * FROM app.customers WHERE id ="
    })
    void validate_unparsableOrPlSqlStatement_throwsInvalidSqlException(String sql) {
        assertThrows(InvalidSqlException.class, () -> sqlValidator.validate(sql));
    }

    @Test
    void validate_multipleStatements_throwsInvalidSqlException() {
        assertThrows(InvalidSqlException.class, () -> sqlValidator.validate("SELECT 1 FROM dual; SELECT 2 FROM dual"));
    }

    @Test
    void validate_selectForUpdate_throwsInvalidSqlException() {
        assertThrows(InvalidSqlException.class, () -> sqlValidator.validate("SELECT * FROM app.customers FOR UPDATE"));
    }

    @Test
    void validate_selectForUpdateOfColumn_throwsInvalidSqlException() {
        assertThrows(InvalidSqlException.class,
                () -> sqlValidator.validate("SELECT * FROM app.customers WHERE id = 1 FOR UPDATE OF id"));
    }
}
