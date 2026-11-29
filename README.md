# CampusBooking

CampusBooking is a Java web application for booking campus rooms.
Users can browse rooms, reserve a time period and cancel bookings
through a server-rendered web interface.

This learning project is developed step by step to gain practical
experience with Java, automated testing, Spring Boot and CI.

## Current features

- Browse predefined rooms and their capacities.
- Book a room by selecting a start and end time.
- Validate booking periods and reject bookings starting in the past.
- Detect overlapping active bookings for the same room.
- View bookings, including cancelled and past bookings.
- Cancel bookings before or during their reserved period.
- Confirm cancellations through a browser dialog.
- Display booking errors while preserving form inputs.
- Run model and service unit tests automatically with GitHub Actions.

The application currently uses a fixed demo user and in-memory
storage. No database or login is required for local development.

## Technology

Currently used:

- Java 25
- Spring Boot and Spring MVC
- Thymeleaf
- HTML and CSS
- Maven
- JUnit Jupiter
- GitHub Actions

Planned:

- PostgreSQL and persistent storage
- Authentication and user-specific access
- Browser end-to-end tests

## Getting started

### Requirements

- JDK 25
- Maven available in your terminal, or IntelliJ IDEA's bundled Maven

Check which Java version Maven uses:

```shell
mvn -version
```

### Clone the repository

```shell
git clone https://github.com/glasertim-prog/campus-booking.git
cd campus-booking
```

### Build and verify

```shell
mvn verify
```

This compiles the application, runs the automated tests and packages
the application.

To run the unit tests without packaging:

```shell
mvn test
```

### Run the application

```shell
mvn spring-boot:run
```

Alternatively, open the project in IntelliJ IDEA, reload the Maven
project and run the main method in `CampusBookingApplication`.

Open [http://localhost:8080](http://localhost:8080) in your browser.

The application includes predefined example rooms. All browser
interactions currently use the same demo user.

Time-based checks use a clock configured for `Europe/Berlin`.

### Try the booking flow

1. Select a room from the overview.
2. Choose a future time period of up to six hours.
3. Submit the booking and open the booking overview.
4. Try booking an overlapping period for the same room.
5. Cancel the original booking.
6. Book the released period again.

Bookings are stored in memory and are lost when the application restarts.

## Booking rules

- Start and end times must be provided.
- The end must be strictly after the start.
- A booking must not exceed six hours.
- Bookings cannot start in the past.
- Active bookings for the same room must not overlap.
- A booking may start exactly when another booking ends.
- Different rooms can be booked for the same time period.
- Only the booking owner may cancel a booking.
- Cancellation is allowed before or during the booking, but not
  at or after its end time.
- Cancelled bookings remain visible and no longer block availability.
- Repeated cancellation is rejected.

Conflict detection currently handles sequential requests.
Concurrent booking requests are not yet safely coordinated.

## Project structure

```text
src/main/java/de/tyma/campusbooking/
├── config/       Spring configuration and application clock
├── controller/   HTTP requests, form handling and page selection
├── dto/          RoomView and BookingView records
├── model/        Domain objects and booking status
└── service/      Booking workflows and room lookup

src/main/resources/
├── templates/    Thymeleaf pages
└── static/css/   Shared styling

src/test/java/    Model and service unit tests
docs/            Project concept and user flows
```

### Design decisions

- `BookingPeriod` keeps start and end times together and validates
  the duration. It also provides overlap detection.
- `Booking` controls its transition from `ACTIVE` to `CANCELLED`.
- `BookingService` handles conflicts, ownership checks and
  time-dependent booking rules.
- Controllers delegate business operations to services and prepare
  data for Thymeleaf.
- View records expose display data without exposing mutable
  booking objects.
- An injected `Clock` makes time-dependent behaviour testable
  without waiting or relying on the actual date.

## Testing

JUnit tests cover:

- Room and user validation.
- Booking-period boundaries and overlap detection.
- Booking creation and cancellation.
- Conflicts between bookings for the same room.
- Adjacent periods and bookings for different rooms.
- Cancellation ownership and time limits.
- Filtering bookings by user.
- Booking-view snapshots and collection isolation.

Service tests use fresh service instances and a controllable clock
to keep test cases independent and repeatable.

Browser end-to-end tests are planned but not implemented yet.

## Continuous integration

GitHub Actions runs on pushes and pull requests.

The workflow checks out the repository, sets up Temurin JDK 25
and runs the following command on an Ubuntu runner:

```shell
mvn --batch-mode verify
```

Workflow configuration:
[.github/workflows/ci.yml](.github/workflows/ci.yml)

## Current limitations

- The web interface uses a fixed demo user; authentication and
  registration are not implemented.
- Rooms are predefined and bookings are not persisted.
- Checking availability and saving a booking are not atomic.
  Concurrent requests may still create conflicting bookings.
- Error handling for malformed requests and unknown room IDs
  is not yet consistent across all endpoints.
- Date and time values use `LocalDateTime`; daylight-saving
  transitions are not handled explicitly.

The current version is intended for local learning and demonstration.

## Documentation

- [Project concept](docs/concept.md)
- [Book a room](docs/flows/book-room.md)
- [Cancel a booking](docs/flows/cancel-booking.md)

## Next steps

- Add controller and browser end-to-end tests.
- Improve form validation and consistent error handling.
- Introduce persistent storage with PostgreSQL.
- Prevent conflicting bookings under concurrent requests.
- Add authentication and user-specific access.
- Explore booking limits and time buffers in later versions.