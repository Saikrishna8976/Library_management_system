
-- Database index performance verification.
-- Prefer executing against the test database.

-- Refresh query planner statistics.
ANALYZE public.member;

ANALYZE public.book;

ANALYZE public.borrow_record;


-- Analyze email lookup.
PREPARE email_lookup(VARCHAR) AS
SELECT
    id,
    name,
    email,
    created_at
FROM public.member
WHERE email = $1;

EXPLAIN (ANALYZE, BUFFERS)
EXECUTE email_lookup('member@example.com');

DEALLOCATE email_lookup;


-- Analyze borrowing history lookup.
PREPARE member_history_lookup(BIGINT) AS
SELECT
    id,
    member_id,
    book_id,
    borrowed_at,
    returned_at
FROM public.borrow_record
WHERE member_id = $1;

EXPLAIN (ANALYZE, BUFFERS)
EXECUTE member_history_lookup(1);

DEALLOCATE member_history_lookup;


-- Analyze active borrowing count.
PREPARE active_member_lookup(BIGINT) AS
SELECT COUNT(*)
FROM public.borrow_record
WHERE member_id = $1
  AND returned_at IS NULL;

EXPLAIN (ANALYZE, BUFFERS)
EXECUTE active_member_lookup(1);

DEALLOCATE active_member_lookup;


-- Analyze book borrowing lookup.
PREPARE book_borrow_lookup(BIGINT) AS
SELECT
    id,
    member_id,
    borrowed_at,
    returned_at
FROM public.borrow_record
WHERE book_id = $1;

EXPLAIN (ANALYZE, BUFFERS)
EXECUTE book_borrow_lookup(1);

DEALLOCATE book_borrow_lookup;


-- Analyze top three most borrowed books.
EXPLAIN (ANALYZE, BUFFERS)
SELECT
    b.id,
    b.title,
    b.author,
    COUNT(br.id) AS borrow_count
FROM public.book b
INNER JOIN public.borrow_record br
    ON b.id = br.book_id
GROUP BY b.id, b.title, b.author
ORDER BY borrow_count DESC, b.id ASC
LIMIT 3;


-- View index usage statistics.
SELECT
    relname AS table_name,
    indexrelname AS index_name,
    idx_scan AS index_scans,
    idx_tup_read AS index_tuples_read,
    idx_tup_fetch AS index_tuples_fetched
FROM pg_stat_user_indexes
WHERE schemaname = 'public'
ORDER BY relname, indexrelname;


-- View index storage sizes.
SELECT
    indexrelname AS index_name,
    pg_size_pretty(
        pg_relation_size(indexrelid)
    ) AS index_size
FROM pg_stat_user_indexes
WHERE schemaname = 'public'
ORDER BY pg_relation_size(indexrelid) DESC;
