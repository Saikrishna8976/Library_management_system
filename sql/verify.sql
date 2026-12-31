
-- Library Management System database verification.

-- Verify the current database connection.
SELECT
    current_database() AS database_name,
    current_user AS database_user,
    current_schema() AS schema_name;


-- Verify required tables.
SELECT
    table_schema,
    table_name
FROM information_schema.tables
WHERE table_schema = 'public'
  AND table_name IN (
      'member',
      'book',
      'borrow_record'
  )
ORDER BY table_name;


-- Verify table columns.
SELECT
    table_name,
    column_name,
    data_type,
    is_nullable,
    column_default,
    is_identity
FROM information_schema.columns
WHERE table_schema = 'public'
  AND table_name IN (
      'member',
      'book',
      'borrow_record'
  )
ORDER BY table_name, ordinal_position;


-- Verify primary keys, foreign keys and constraints.
SELECT
    table_name,
    constraint_name,
    constraint_type
FROM information_schema.table_constraints
WHERE table_schema = 'public'
  AND table_name IN (
      'member',
      'book',
      'borrow_record'
  )
ORDER BY table_name, constraint_type;


-- Verify foreign key relationships.
SELECT
    tc.constraint_name,
    tc.table_name,
    kcu.column_name,
    ccu.table_name AS referenced_table,
    ccu.column_name AS referenced_column
FROM information_schema.table_constraints tc
INNER JOIN information_schema.key_column_usage kcu
    ON tc.constraint_catalog = kcu.constraint_catalog
   AND tc.constraint_schema = kcu.constraint_schema
   AND tc.constraint_name = kcu.constraint_name
INNER JOIN information_schema.constraint_column_usage ccu
    ON tc.constraint_catalog = ccu.constraint_catalog
   AND tc.constraint_schema = ccu.constraint_schema
   AND tc.constraint_name = ccu.constraint_name
WHERE tc.constraint_type = 'FOREIGN KEY'
  AND tc.table_schema = 'public'
  AND tc.table_name = 'borrow_record';


-- Verify indexes.
SELECT
    tablename,
    indexname,
    indexdef
FROM pg_indexes
WHERE schemaname = 'public'
  AND tablename IN (
      'member',
      'book',
      'borrow_record'
  )
ORDER BY tablename, indexname;


-- Verify table permissions.
SELECT
    grantee,
    table_name,
    privilege_type
FROM information_schema.role_table_grants
WHERE table_schema = 'public'
  AND grantee IN (
      'library_user',
      'library_test_user'
  )
ORDER BY grantee, table_name, privilege_type;


-- Verify member borrowing limit.
-- Expected result: zero rows.
SELECT
    member_id,
    COUNT(*) AS active_borrows
FROM public.borrow_record
WHERE returned_at IS NULL
GROUP BY member_id
HAVING COUNT(*) > 3;


-- Verify inventory boundaries.
-- Expected result: zero rows.
SELECT
    id,
    title,
    total_copies,
    available_copies
FROM public.book
WHERE total_copies < 0
   OR available_copies < 0
   OR available_copies > total_copies;


-- Verify inventory consistency.
-- Expected result: zero rows.
SELECT
    b.id,
    b.title,
    b.total_copies,
    b.available_copies,
    COUNT(br.id) AS active_borrows
FROM public.book b
LEFT JOIN public.borrow_record br
    ON b.id = br.book_id
   AND br.returned_at IS NULL
GROUP BY
    b.id,
    b.title,
    b.total_copies,
    b.available_copies
HAVING b.available_copies
       <> b.total_copies - COUNT(br.id);
