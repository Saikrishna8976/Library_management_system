
-- Test database permissions.
-- Execute in library_test_db as the administrator or object owner.

BEGIN;

-- Prevent execution against the wrong database.
DO $$
BEGIN
    IF current_database() <> 'library_test_db' THEN
        RAISE EXCEPTION
            'This script must run in library_test_db';
    END IF;
END;
$$;

-- Grant schema access.
GRANT USAGE ON SCHEMA public
TO library_test_user;

-- Grant test table permissions.
GRANT SELECT, INSERT, UPDATE, DELETE
ON TABLE
    public.member,
    public.book,
    public.borrow_record
TO library_test_user;

-- Grant sequence permissions.
GRANT USAGE, SELECT
ON ALL SEQUENCES IN SCHEMA public
TO library_test_user;

COMMIT;
