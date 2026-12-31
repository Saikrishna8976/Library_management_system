
-- Library Management System relational schema.
-- Execute separately in library_db and library_test_db.
-- Run only when initializing an empty database.

BEGIN;

-- Member entity.
CREATE TABLE public.member (

    id BIGINT GENERATED ALWAYS AS IDENTITY,

    name VARCHAR(100) NOT NULL,

    email VARCHAR(255) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_member
        PRIMARY KEY (id),

    CONSTRAINT uq_member_email
        UNIQUE (email)
);

-- Book entity.
CREATE TABLE public.book (

    id BIGINT GENERATED ALWAYS AS IDENTITY,

    title VARCHAR(255) NOT NULL,

    author VARCHAR(150) NOT NULL,

    total_copies INTEGER NOT NULL,

    available_copies INTEGER NOT NULL,

    CONSTRAINT pk_book
        PRIMARY KEY (id),

    CONSTRAINT chk_book_total_copies
        CHECK (total_copies >= 0),

    CONSTRAINT chk_book_available_copies
        CHECK (available_copies >= 0),

    CONSTRAINT chk_book_copy_limit
        CHECK (available_copies <= total_copies)
);

-- Borrowing record entity.
CREATE TABLE public.borrow_record (

    id BIGINT GENERATED ALWAYS AS IDENTITY,

    member_id BIGINT NOT NULL,

    book_id BIGINT NOT NULL,

    borrowed_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    returned_at TIMESTAMPTZ,

    CONSTRAINT pk_borrow_record
        PRIMARY KEY (id),

    CONSTRAINT fk_borrow_record_member
        FOREIGN KEY (member_id)
        REFERENCES public.member(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_borrow_record_book
        FOREIGN KEY (book_id)
        REFERENCES public.book(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_borrow_return_date
        CHECK (
            returned_at IS NULL
            OR returned_at >= borrowed_at
        )
);

COMMIT;
