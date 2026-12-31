
-- Library Management System SQL queries.

-- Query 1: View all available books.
SELECT
    id,
    title,
    author,
    total_copies,
    available_copies
FROM public.book
WHERE available_copies > 0
ORDER BY id ASC;


-- Query 2: View complete borrowing history.
SELECT
    br.id AS borrow_record_id,
    m.id AS member_id,
    m.name AS member_name,
    b.id AS book_id,
    b.title AS book_title,
    br.borrowed_at,
    br.returned_at
FROM public.borrow_record br
INNER JOIN public.member m
    ON br.member_id = m.id
INNER JOIN public.book b
    ON br.book_id = b.id
ORDER BY br.borrowed_at DESC, br.id DESC;


-- Query 3: View borrowing history by member.
-- Replace the supplied member ID when executing.
PREPARE borrow_history_by_member(BIGINT) AS
SELECT
    br.id AS borrow_record_id,
    m.id AS member_id,
    m.name AS member_name,
    b.id AS book_id,
    b.title AS book_title,
    br.borrowed_at,
    br.returned_at
FROM public.borrow_record br
INNER JOIN public.member m
    ON br.member_id = m.id
INNER JOIN public.book b
    ON br.book_id = b.id
WHERE br.member_id = $1
ORDER BY br.borrowed_at DESC, br.id DESC;

EXECUTE borrow_history_by_member(1);

DEALLOCATE borrow_history_by_member;


-- Query 4: Top three most borrowed books.
SELECT
    b.id AS book_id,
    b.title AS book_title,
    b.author,
    COUNT(br.id) AS borrow_count
FROM public.book b
INNER JOIN public.borrow_record br
    ON b.id = br.book_id
GROUP BY
    b.id,
    b.title,
    b.author
ORDER BY
    borrow_count DESC,
    b.id ASC
LIMIT 3;


-- Query 5: View active borrowing records.
SELECT
    br.id AS borrow_record_id,
    m.name AS member_name,
    b.title AS book_title,
    br.borrowed_at
FROM public.borrow_record br
INNER JOIN public.member m
    ON br.member_id = m.id
INNER JOIN public.book b
    ON br.book_id = b.id
WHERE br.returned_at IS NULL
ORDER BY br.borrowed_at DESC, br.id DESC;


-- Query 6: View returned borrowing records.
SELECT
    br.id AS borrow_record_id,
    m.name AS member_name,
    b.title AS book_title,
    br.borrowed_at,
    br.returned_at
FROM public.borrow_record br
INNER JOIN public.member m
    ON br.member_id = m.id
INNER JOIN public.book b
    ON br.book_id = b.id
WHERE br.returned_at IS NOT NULL
ORDER BY br.returned_at DESC, br.id DESC;


-- Query 7: Count active borrowings for a member.
PREPARE active_borrow_count(BIGINT) AS
SELECT COUNT(*) AS active_borrows
FROM public.borrow_record
WHERE member_id = $1
  AND returned_at IS NULL;

EXECUTE active_borrow_count(1);

DEALLOCATE active_borrow_count;


-- Query 8: View book inventory.
SELECT
    id,
    title,
    author,
    total_copies,
    available_copies,
    total_copies - available_copies AS borrowed_copies
FROM public.book
ORDER BY id ASC;


-- Query 9: Identify members exceeding the borrowing limit.
-- Expected result: zero rows.
SELECT
    m.id AS member_id,
    m.name AS member_name,
    COUNT(br.id) AS active_borrows
FROM public.member m
INNER JOIN public.borrow_record br
    ON m.id = br.member_id
WHERE br.returned_at IS NULL
GROUP BY m.id, m.name
HAVING COUNT(br.id) > 3;


-- Query 10: Identify inconsistent inventory.
-- Expected result: zero rows.
SELECT
    b.id AS book_id,
    b.title,
    b.total_copies,
    b.available_copies,
    COUNT(br.id) AS active_borrows,
    b.total_copies - COUNT(br.id)
        AS expected_available_copies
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


-- Query 11: View registered member count.
SELECT COUNT(*) AS total_members
FROM public.member;


-- Query 12: View inventory summary.
SELECT
    COUNT(*) AS total_book_titles,
    COALESCE(SUM(total_copies), 0) AS total_copies,
    COALESCE(SUM(available_copies), 0) AS available_copies,
    COALESCE(
        SUM(total_copies - available_copies), 0
    ) AS borrowed_copies
FROM public.book;
