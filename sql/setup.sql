
-- Execute using the PostgreSQL administrator account.
-- Connect to the postgres database.
-- Execute CREATE DATABASE statements individually.
-- Skip role and database creation if they already exist.

-- Create application and test users.
CREATE USER library_user WITH LOGIN;

CREATE USER library_test_user WITH LOGIN;

-- Configure passwords separately using pgAdmin.
-- Never store actual passwords in this script.

-- Create application database.
CREATE DATABASE library_db
    OWNER library_user;

-- Create test database.
CREATE DATABASE library_test_db
    OWNER library_test_user;

-- Restrict public database access.
REVOKE CONNECT ON DATABASE library_db FROM PUBLIC;

REVOKE CONNECT ON DATABASE library_test_db FROM PUBLIC;

-- Grant application database access.
GRANT CONNECT ON DATABASE library_db
TO library_user;

-- Grant test database access.
GRANT CONNECT ON DATABASE library_test_db
TO library_test_user;

-- Prevent cross-database access.
REVOKE CONNECT ON DATABASE library_db
FROM library_test_user;

REVOKE CONNECT ON DATABASE library_test_db
FROM library_user;
