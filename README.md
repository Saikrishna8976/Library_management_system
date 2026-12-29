
# Library Management System

## Overview

A Java-based Library Management System focused on
relational database persistence using PostgreSQL and JDBC.

## Objectives

- Manage library members and books.
- Maintain book availability.
- Maintain borrowing history.
- Restrict members to three active borrowed books.
- Ensure transactional and atomic borrowing operations.

## Technology Stack

- Java 17
- Maven
- PostgreSQL
- JDBC
- JUnit 5
- SLF4J and Logback
- ResourceBundle
- Javadoc
- Git

## Development Approach

Test-Driven Development (TDD):

1. Write failing tests.
2. Implement the functionality.
3. Refactor the implementation.
4. Verify all tests.

## Database Configuration

Application database: library_db

Test database: library_test_db

Configure the environment variables listed in
.env.example before running the application or tests.

Do not commit database passwords to Git.

## Build and Test

    mvn clean verify

## Generate Test Report

    mvn surefire-report:report-only

Report location:

    target/site/surefire-report.html

## Generate Javadoc

    mvn javadoc:javadoc
    mvn javadoc:test-javadoc

## Application Logs

    logs/application.log

## Project Status

- [x] Maven configuration
- [x] ResourceBundle implementation
- [x] Application logging
- [x] JDBC connectivity implementation
- [x] Entity identification
- [ ] Relational database schema
- [ ] CRUD operations
- [ ] Transactional borrowing
- [ ] SQL joins
- [ ] Database indexing
