
# Database Normalization

## First Normal Form (1NF)

All columns contain atomic values.
Each borrowing operation is stored as a separate record.

## Second Normal Form (2NF)

All tables satisfy 1NF.
Non-key attributes depend on the complete candidate key.
There are no partial dependencies on composite keys.

## Third Normal Form (3NF)

All tables satisfy 2NF.
Member details are stored in the member table.
Book details are stored in the book table.
Borrowing details are stored in the borrow_record table.

Member names and book titles are not duplicated
inside borrowing records.

## Functional Dependencies

Member:
- id determines name, email and created_at.
- email is an alternate candidate key.

Book:
- id determines title, author, total_copies
  and available_copies.

BorrowRecord:
- id determines member_id, book_id,
  borrowed_at and returned_at.

## Inventory Consistency

Available copies are stored as an inventory counter
as required by the project.

This counter is also derivable from total copies
and active borrowing records.

Transactional operations are necessary to maintain
consistency between inventory and borrowing history.

## Benefits

- Reduced duplication.
- Improved data consistency.
- Prevention of insertion anomalies.
- Prevention of update anomalies.
- Prevention of deletion anomalies.
- Improved maintainability.
