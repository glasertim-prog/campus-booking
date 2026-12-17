# CampusBooking

[![Java CI](https://github.com/glasertim-prog/campus-booking/actions/workflows/ci.yml/badge.svg)](https://github.com/glasertim-prog/campus-booking/actions/workflows/ci.yml)

CampusBooking is a Java web application for booking campus rooms
and study spaces. Users can browse rooms, reserve time periods,
review their bookings and cancel reservations.

The project focuses on backend development, relational database
design, concurrency control and automated testing.

It is developed incrementally as a personal learning project
to gain practical experience with modern Java development
and software engineering practices.

## Features

- Browse rooms and their seating capacities.
- Book a room by selecting a start and end time.
- Prevent overlapping bookings for the same room.
- Prevent double bookings under concurrent requests.
- View active, past and cancelled bookings.
- Cancel upcoming and ongoing bookings.
- Confirm cancellations through a browser dialog.
- Preserve form inputs when booking validation fails.
- Persist users, rooms and bookings in PostgreSQL.
- Automatically manage database schema migrations.

The application currently uses a fixed demo user.
Authentication and registration are planned.

## Technology stack

| Category | Technology |
|---|---|
| Language | Java 25 |
| Backend | Spring Boot, Spring MVC |
| Persistence | Spring Data JPA, Hibernate |
| Database | PostgreSQL 17 |
| Database migrations | Flyway |
| Frontend | Thymeleaf, HTML, CSS |
| Build automation | Maven |
| Unit testing | JUnit Jupiter |
| Integration testing | Spring Boot Test, PostgreSQL |
| End-to-end testing | Playwright, Chromium |
| Containerization | Docker, Docker Compose |
| Continuous integration | GitHub Actions |

## Booking rules

- A booking requires a valid user, room and time period.
- The end time must be strictly after the start time.
- A booking cannot exceed six hours.
- A booking cannot start in the past.
- Active bookings for the same room must not overlap.
- Adjacent bookings are allowed.
- Only the booking owner can cancel a booking.
- Bookings cannot be cancelled after they have ended.
- Cancelled bookings remain visible in the booking history.
- Cancelled bookings release their reserved time period.

Time-dependent checks use the `Europe/Berlin` time zone.

### Example

Given an active booking for room B-501 from 10:00 to 12:00:

| Requested period | Room | Result |
|---|---|---|
| 08:00 – 10:00 | B-501 | Accepted |
| 09:00 – 11:00 | B-501 | Rejected |
| 10:00 – 12:00 | B-501 | Rejected |
| 11:00 – 13:00 | B-501 | Rejected |
| 12:00 – 14:00 | B-501 | Accepted |
| 10:00 – 12:00 | A-200 | Accepted |

The example assumes that all requested periods are in the future.

## Architecture

CampusBooking separates web request handling, business logic
and database access.

The booking service depends on a repository interface that
operates on domain models. A persistence adapter implements
this interface and handles the conversion between domain
models and JPA entities.

```mermaid
flowchart TD
    Browser[Browser]
    Controller[BookingController]
    Service[BookingService]
    Model[Domain Models]
    Repository[BookingRepository Interface]
    Adapter[JpaBookingAdapter]
    JPA[Spring Data JPA Repositories]
    Database[(PostgreSQL)]

    Browser --> Controller
    Controller --> Service
    Service --> Model
    Service --> Repository
    Adapter -. implements .-> Repository
    Adapter --> JPA
    JPA --> Database
```

### Project structure

```text
src/main/java/de/tyma/campusbooking/
├── config/                  Application configuration
├── controller/              HTTP request handling
├── dto/                     View data objects
├── exception/               Application-specific exceptions
├── model/                   Domain models and business rules
├── repository/              Domain repository interfaces
├── service/                 Application services
└── persistence/
    ├── adapter/             Domain and persistence mapping
    ├── entity/              JPA entities
    └── repository/          Spring Data JPA repositories

src/main/resources/
├── db/migration/            Flyway SQL migrations
├── static/css/              Stylesheets
└── templates/               Thymeleaf templates

src/test/java/de/tyma/campusbooking/
├── model/                   Domain model unit tests
├── service/                 Service and concurrency tests
├── persistence/adapter/     Database integration tests
├── support/                 Test repository implementations
└── e2e/                     Browser end-to-end tests

docs/                        Project concept and user flows
```

### Design decisions

- `BookingPeriod` encapsulates start and end times, validates
  booking duration and detects overlapping periods.
- `Booking` controls the transition from `ACTIVE` to `CANCELLED`.
- `BookingService` coordinates booking creation, cancellation,
  ownership checks and time-dependent validation.
- `BookingRepository` defines the persistence operations required
  by the booking service.
- `JpaBookingAdapter` maps domain models to JPA entities and
  translates database booking conflicts into application exceptions.
- `BookingView` and `RoomView` expose data for the web interface
  without exposing mutable domain objects directly.
- An injected `Clock` allows deterministic testing of time-dependent
  behaviour.
- An in-memory implementation of `BookingRepository` allows
  isolated service tests without a database connection.

## Database

The application uses PostgreSQL for persistent storage.
Flyway manages the database schema through versioned SQL migrations.

### Data model

```mermaid
erDiagram
    USERS ||--o{ BOOKINGS : creates
    ROOMS ||--o{ BOOKINGS : receives

    USERS {
        int user_id PK
        varchar name
        varchar email UK
    }

    ROOMS {
        int room_id PK
        varchar room_number UK
        int capacity
    }

    BOOKINGS {
        int booking_id PK
        int user_id FK
        int room_id FK
        timestamp start_time
        timestamp end_time
        varchar status
    }
```

Database constraints enforce referential integrity, valid booking
durations, valid booking statuses and unique room numbers and
email addresses.

### Database migrations

| Migration | Purpose |
|---|---|
| [V1](src/main/resources/db/migration/V1__create_rooms.sql) | Create the rooms table |
| [V2](src/main/resources/db/migration/V2__create_users.sql) | Create the users table |
| [V3](src/main/resources/db/migration/V3__create_bookings.sql) | Create bookings and prevent overlapping reservations |

Flyway applies pending migrations automatically during
application startup.

## Concurrency control

Two users may attempt to reserve the same room at nearly
the same time.

Both requests can pass an application-level availability check
before either booking has been committed.

```mermaid
sequenceDiagram
    participant A as Request A
    participant B as Request B
    participant DB as PostgreSQL

    A->>DB: Check availability
    DB-->>A: Available
    B->>DB: Check availability
    DB-->>B: Available
    A->>DB: Insert booking and commit
    DB-->>A: Success
    B->>DB: Insert conflicting booking
    DB-->>B: Exclusion constraint violation
```

CampusBooking uses two levels of protection:

1. The booking service checks existing active bookings before
   attempting to save a new reservation.
2. PostgreSQL enforces an exclusion constraint that prevents
   conflicting active bookings from being committed.

The database constraint uses the `btree_gist` extension and
PostgreSQL timestamp ranges.

```sql
CONSTRAINT ex_bookings_no_overlap
    EXCLUDE USING gist (
        room_id WITH =,
        tsrange(start_time, end_time, '[)') WITH &&
    )
    WHERE (status = 'ACTIVE')
```

The half-open interval `[)` includes the start time and excludes
the end time. This allows adjacent bookings without introducing
artificial gaps.

The persistence adapter translates database exclusion violations
into a `BookingConflictException`, allowing the controller to
display a meaningful error message.

A dedicated concurrency integration test verifies that two
competing booking requests result in exactly one persisted booking.

## Getting started

### Requirements

- JDK 25
- Maven
- Docker with Docker Compose

Check your local environment:

```shell
java -version
mvn -version
docker --version
docker compose version
```

IntelliJ IDEA's bundled Maven can also be used.

### 1. Clone the repository

```shell
git clone https://github.com/glasertim-prog/campus-booking.git
cd campus-booking
```

### 2. Configure PostgreSQL

Create a `.env` file in the project root, next to `compose.yaml`.

```dotenv
POSTGRES_DB=campus_booking
POSTGRES_USER=campus
POSTGRES_PASSWORD=your_local_password
```

Replace `your_local_password` with a local development password.

The `.env` file is excluded from version control.

### 3. Start the database

```shell
docker compose up -d
```

Check the container status:

```shell
docker compose ps
```

Wait until PostgreSQL reports a healthy status.

The database is available at `localhost:5432` and uses a
persistent Docker volume.

### 4. Configure the application

Spring Boot requires the following environment variables:

| Variable | Example value |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/campus_booking` |
| `DB_USER` | `campus` |
| `DB_PASSWORD` | `your_local_password` |

Use the same credentials as in your `.env` file.

Docker Compose reads `.env` automatically. The Spring Boot
application requires its environment variables to be configured
separately.

For PowerShell:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/campus_booking"
$env:DB_USER="campus"
$env:DB_PASSWORD="your_local_password"
```

Alternatively, configure these variables in the IntelliJ IDEA
run configuration.

### 5. Run the application

```shell
mvn spring-boot:run
```

Alternatively, run the main method in `CampusBookingApplication`
from IntelliJ IDEA.

Flyway creates the required database tables during startup.

### 6. Insert example data

On a fresh development database, connect to PostgreSQL after
the first application startup.

Open a second terminal and run:

```shell
docker compose exec db psql -U campus -d campus_booking
```

Insert the demo user and example rooms:

```sql
INSERT INTO users (name, email)
VALUES ('Tyma', 'tyma@example.com')
RETURNING user_id;

INSERT INTO rooms (room_number, capacity)
VALUES
    ('B-501', 25),
    ('A-200', 30);
```

The current implementation expects the demo user to have ID `1`.
Verify the returned ID when setting up the database.

Exit the PostgreSQL terminal with:

```text
\q
```

Open [http://localhost:8080](http://localhost:8080) in your browser.

### 7. Try the booking flow

1. Select a room from the overview.
2. Choose a future time period of up to six hours.
3. Submit the booking.
4. Attempt to reserve an overlapping period for the same room.
5. Review the conflict message.
6. Cancel the original booking.
7. Book the released period again.

Bookings remain available after restarting the application.

### Stop the database

```shell
docker compose down
```

The database volume is retained between restarts.

## Testing

The project uses multiple testing levels to verify business
rules, persistence behaviour and complete user interactions.

| Test type | Purpose |
|---|---|
| Unit tests | Domain validation and service logic |
| Integration tests | JPA mapping, database queries and constraints |
| Concurrency tests | Protection against simultaneous double bookings |
| End-to-end tests | Complete browser-based booking workflows |

### Unit tests

```shell
mvn test
```

Unit tests run without PostgreSQL or Docker.

They cover:

- Room and user validation.
- Booking-period validation and overlap detection.
- Booking creation and cancellation.
- Ownership checks.
- Time-dependent booking restrictions.
- Filtering bookings by user.
- Booking conflicts and adjacent reservations.

Service tests use an in-memory repository and a controllable
clock to remain independent and repeatable.

### Integration test setup

Create a separate database for integration and end-to-end tests.

```shell
docker compose exec db psql -U campus -d postgres -c "CREATE DATABASE campus_booking_test;"
```

The test profile uses:

```text
jdbc:postgresql://localhost:5432/campus_booking_test
```

Configure `DB_USER` and `DB_PASSWORD` for the Maven test
execution using the PostgreSQL credentials defined earlier.

For PowerShell, set the test database URL in the terminal
used for running tests:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/campus_booking_test"
```

Flyway automatically creates the required tables in the
test database.

> **Important:** End-to-end tests clear the bookings, rooms
> and users tables and reset their identity sequences.
> Use a dedicated test database without development data.

### Install Chromium

Playwright requires a browser installation.

```shell
mvn exec:java "-Dexec.mainClass=com.microsoft.playwright.CLI" "-Dexec.classpathScope=test" "-Dexec.args=install chromium"
```

### Run the complete test suite

```shell
mvn verify -Pe2e
```

The `e2e` Maven profile enables the Maven Failsafe Plugin
and executes integration test classes ending in `IT`.

### Database integration tests

`JpaBookingAdapterIT` verifies:

- Persisting and retrieving bookings.
- Database-generated identifiers.
- Domain-to-entity mapping.
- Updating existing bookings.
- Preventing reactivation of cancelled bookings.
- Filtering by user, room and booking status.
- Database-level overlap prevention.
- Rebooking cancelled time periods.

### Concurrency tests

`BookingConcurrencyIT` uses two threads and independent
database transactions to simulate competing booking requests.

The test coordinates both requests after their availability
checks and verifies that:

- Both requests initially observe an available room.
- Exactly one booking succeeds.
- The conflicting booking is rejected.
- Exactly one booking is persisted.

### End-to-end tests

Playwright tests the application through a Chromium browser
using a running Spring Boot server.

Covered workflows include:

- Opening a booking form.
- Creating a booking.
- Preventing duplicate submissions after page reload.
- Displaying booking conflicts.
- Preserving form inputs after validation errors.
- Cancelling and rebooking rooms.
- Handling unknown room IDs.

## Continuous integration

GitHub Actions runs the complete test suite on every push
and pull request.

Each workflow run:

1. Starts a PostgreSQL 17 service container.
2. Checks out the repository.
3. Configures Eclipse Temurin JDK 25.
4. Restores the Maven dependency cache when available.
5. Installs Chromium and its required system dependencies.
6. Runs the complete Maven build and test suite.

```shell
mvn --batch-mode verify -Pe2e
```

The PostgreSQL service container is removed automatically
after the job finishes.

Workflow configuration:
[.github/workflows/ci.yml](.github/workflows/ci.yml)

## Current limitations

- All web interactions use a fixed demo user.
- Registration and authentication are not implemented.
- Room administration is not available through the web interface.
- Example data must be inserted manually for local development.
- Date and time values use `LocalDateTime`, and daylight-saving
  transitions are not handled explicitly.
- Concurrent cancellation requests are not explicitly protected
  by a dedicated locking mechanism.

The application is currently intended for local development
and demonstration.

## Documentation

- [Project concept](docs/concept.md)
- [Book a room](docs/flows/book-room.md)
- [Cancel a booking](docs/flows/cancel-booking.md)

## Roadmap

- [x] Domain models and booking rules
- [x] Automated unit testing
- [x] Spring Boot web application
- [x] Server-rendered Thymeleaf frontend
- [x] PostgreSQL integration
- [x] Database migrations with Flyway
- [x] Database-level double-booking prevention
- [x] Concurrent booking integration tests
- [x] Browser end-to-end tests
- [x] Automated CI pipeline with PostgreSQL
- [ ] User registration and authentication
- [ ] Role-based authorization with Spring Security
- [ ] Room administration
- [ ] Room availability overview
- [ ] Deployment
- [ ] Configurable booking limits and time buffers