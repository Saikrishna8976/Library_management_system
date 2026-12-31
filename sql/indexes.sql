
-- Library Management System database indexes.
-- Execute in both library_db and library_test_db.
-- Execute as the table owner or administrator.

BEGIN;

-- Index for member borrowing history.
CREATE INDEX IF NOT EXISTS idx_borrow_record_member_id
ON public.borrow_record(member_id);

-- Index for book borrowing history and statistics.
CREATE INDEX IF NOT EXISTS idx_borrow_record_book_id
ON public.borrow_record(book_id);

-- Partial index for active borrowing count.
CREATE INDEX IF NOT EXISTS idx_borrow_record_active_member
ON public.borrow_record(member_id)
WHERE returned_at IS NULL;

-- The UNIQUE constraint on member.email automatically
-- creates a unique index.
-- No additional email index is required.

-- Primary key constraints automatically create indexes.
-- No additional primary key indexes are required.

COMMIT;
