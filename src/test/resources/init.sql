-- Target the pluggable database
ALTER SESSION SET CONTAINER = FREEPDB1;

-- Create testuser if it doesn't already exist (sometimes Testcontainers creates it, but doing so via sysdba ensures it has proper session and tablespace rights)
DECLARE
  user_count NUMBER;
BEGIN
  SELECT COUNT(*) INTO user_count FROM dba_users WHERE username = 'TESTUSER';
  IF user_count = 0 THEN
    EXECUTE IMMEDIATE 'CREATE USER testuser IDENTIFIED BY testpass';
  END IF;
END;
/
GRANT CREATE TABLE, CREATE SESSION, UNLIMITED TABLESPACE TO testuser;

-- Create additional users/schemas for testing
CREATE USER schema_a IDENTIFIED BY pass_a;
GRANT CREATE TABLE, CREATE SESSION, UNLIMITED TABLESPACE TO schema_a;

CREATE USER schema_b IDENTIFIED BY pass_b;
GRANT CREATE TABLE, CREATE SESSION, UNLIMITED TABLESPACE TO schema_b;

-- Create table in testuser schema
CREATE TABLE testuser.employees (
    employee_id NUMBER(6) NOT NULL,
    first_name VARCHAR2(20),
    salary NUMBER(8,2)
);

-- Create denied table in testuser schema
CREATE TABLE testuser.salaries (
    employee_id NUMBER(6) NOT NULL,
    salary_amount NUMBER(8,2)
);

-- Create duplicate tables in schema_a and schema_b to test unqualified name ambiguity resolution
CREATE TABLE schema_a.duplicated (
    id NUMBER(10) NOT NULL
);

CREATE TABLE schema_b.duplicated (
    id NUMBER(10) NOT NULL,
    extra_col VARCHAR2(50)
);

-- Grant select privileges to testuser so they appear in ALL_TABLES/ALL_TAB_COLUMNS
GRANT SELECT ON schema_a.duplicated TO testuser;
GRANT SELECT ON schema_b.duplicated TO testuser;

-- Tables for find_columns IT tests (T049)
-- EMPLOYEE_ID appears in both EMPLOYEES and CONTRACTS → multi-table match (US4.1)
-- SALARY_AMOUNT appears only in SALARIES (a denied table) → no authorized match (US4.2)
CREATE TABLE testuser.contracts (
    contract_id   NUMBER(10) NOT NULL,
    employee_id   NUMBER(6),
    contract_date DATE
);

