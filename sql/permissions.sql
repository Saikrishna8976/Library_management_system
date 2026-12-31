
-- Application database permissions.
-- Execute in library_db as the administrator or object owner.

BEGIN;

-- Prevent execution against the wrong database.
DO $$
BEGIN
    IF current_database() <> 'library_db' THEN
        RAISE EXCEPTION
            'This script must run in library_db';
    END IF;
END;
$$;

-- Grant schema access.
GRANT USAGE ON SCHEMA public
TO library_user;

-- Grant application table permissions.
GRANT SELECT, INSERT, UPDATE, DELETE
ON TABLE
    public.member,
    public.book,
    public.borrow_record
TO library_user;

-- Grant sequence permissions.
GRANT USAGE, SELECT
ON ALL SEQUENCES IN SCHEMA public
TO library_user;

COMMIT;
