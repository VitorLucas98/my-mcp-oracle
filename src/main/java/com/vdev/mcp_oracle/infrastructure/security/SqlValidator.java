package com.vdev.mcp_oracle.infrastructure.security;

import com.vdev.mcp_oracle.domain.exception.InvalidSqlException;
import com.vdev.mcp_oracle.domain.exception.UnsupportedSqlCommandException;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.execute.Execute;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Structural SQL validation for {@code execute_query} (JSqlParser 4.9 — a
 * real AST walk, not string/prefix matching, per research.md §3 and
 * constitution Principle X). Confirms the submitted text parses to exactly
 * one statement, that the statement is a {@code SELECT} with no locking
 * clause (e.g. {@code FOR UPDATE}), and extracts every referenced table for
 * the authorization stage that follows (FR-007–FR-010).
 */
@Component
public class SqlValidator {

    /**
     * @return every table referenced by the statement (including subqueries,
     *     CTEs and joins), each carrying its schema qualifier if present.
     * @throws InvalidSqlException if the SQL fails to parse, resolves to more
     *     than one statement, or is a {@code SELECT} using a locking clause.
     * @throws UnsupportedSqlCommandException if the SQL parses successfully
     *     but is not a {@code SELECT} (DML/DDL/PL-SQL/administrative).
     */
    public List<SqlTableReference> validate(String sql) {
        Statements statements;
        try {
            statements = CCJSqlParserUtil.parseStatements(sql);
        } catch (JSQLParserException e) {
            throw new InvalidSqlException("SQL statement could not be parsed", e);
        }

        if (statements.size() != 1) {
            throw new InvalidSqlException("Exactly one SQL statement is permitted per request");
        }

        Statement statement = statements.get(0);
        if (!(statement instanceof Select select)) {
            throw new UnsupportedSqlCommandException(commandKeyword(statement));
        }

        if (select instanceof PlainSelect plainSelect && plainSelect.getForMode() != null) {
            throw new InvalidSqlException("SELECT ... FOR UPDATE and similar locking clauses are not permitted");
        }

        return extractTables(select);
    }

    private List<SqlTableReference> extractTables(Select select) {
        TableCollectingVisitor finder = new TableCollectingVisitor();
        finder.getTables((Statement) select);

        Set<SqlTableReference> references = new LinkedHashSet<>();
        for (Table table : finder.capturedTables) {
            references.add(new SqlTableReference(table.getSchemaName(), table.getName()));
        }
        return List.copyOf(references);
    }

    private String commandKeyword(Statement statement) {
        if (statement instanceof Execute execute && execute.getExecType() != null) {
            return execute.getExecType().name();
        }
        String simpleName = statement.getClass().getSimpleName();
        if (simpleName.endsWith("Statement")) {
            simpleName = simpleName.substring(0, simpleName.length() - "Statement".length());
        }
        return simpleName.replaceAll("([a-z])([A-Z])", "$1 $2").toUpperCase();
    }

    private static final class TableCollectingVisitor extends TablesNamesFinder {
        private final List<Table> capturedTables = new ArrayList<>();

        @Override
        protected String extractTableName(Table table) {
            capturedTables.add(table);
            return super.extractTableName(table);
        }
    }
}
