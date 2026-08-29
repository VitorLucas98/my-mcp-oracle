#!/bin/bash
# Creates the defense-in-depth, database-level read-only Oracle user that the
# MCP server connects as (constitution Principle III / plan.md Section 22).
# Grants only CREATE SESSION plus SELECT on each existing ACADEMY table —
# never DML/DDL privileges. Runs once, after 01_create_schema.sql, during
# first-time container initialization.
set -euo pipefail

: "${ORACLE_PASSWORD:?ORACLE_PASSWORD must be set}"
: "${ORACLE_DATABASE:?ORACLE_DATABASE must be set}"
: "${APP_USER:?APP_USER must be set}"
: "${MCP_READER_USER:?MCP_READER_USER must be set}"
: "${MCP_READER_PASSWORD:?MCP_READER_PASSWORD must be set}"

sqlplus -s /nolog <<SQL
WHENEVER SQLERROR EXIT SQL.SQLCODE
CONNECT sys/"${ORACLE_PASSWORD}"@//localhost:1521/${ORACLE_DATABASE} AS SYSDBA

CREATE USER ${MCP_READER_USER} IDENTIFIED BY "${MCP_READER_PASSWORD}";
GRANT CREATE SESSION TO ${MCP_READER_USER};

BEGIN
  FOR t IN (SELECT table_name FROM all_tables WHERE owner = UPPER('${APP_USER}')) LOOP
    EXECUTE IMMEDIATE 'GRANT SELECT ON ' || UPPER('${APP_USER}') || '.' || t.table_name
      || ' TO ${MCP_READER_USER}';
  END LOOP;
END;
/

EXIT
SQL
