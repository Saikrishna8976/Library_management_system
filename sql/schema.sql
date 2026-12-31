
-- Library Management System database schema

BEGIN;

-- Member table
CREATE TABLE member (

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

-- Book table
CREATE TABLE book (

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

-- Borrow record table
CREATE TABLE borrow_record (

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
        REFERENCES member(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_borrow_record_book
        FOREIGN KEY (book_id)
        REFERENCES book(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_borrow_return_date
        CHECK (
            returned_at IS NULL
            OR returned_at >= borrowed_at
        )
);

COMMIT;
