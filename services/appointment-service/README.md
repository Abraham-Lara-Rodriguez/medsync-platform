# Appointment Service

Appointment schedules visits, updates appointments, and applies status changes. It stores patient and doctor UUIDs in its own PostgreSQL database.

## Email notifications

The system currently sends a confirmation email when an appointment is created.
The appointment and its `AppointmentScheduled` event are written in the same
PostgreSQL transaction. A scheduled publisher reads the outbox, publishes to
the `notification-service-group` topic, and marks the event published after
Kafka acknowledges it. Failed Kafka publications are scheduled for retry.

The API can return `201 Created` while email delivery is still pending.
[Notification Service](../notification-service/README.md) consumes the event
and sends the email. See the [appointment sequence](../../documents/architecture/create-appointment.html).

- [ ] TODO Add an email when an appointment is rescheduled.
- [ ] TODO Add an email when an appointment is cancelled.
- [ ] TODO Define which other appointment edits and status changes should notify the patient.

## API

Use the gateway at `http://localhost:8222` with `/api/v1/appointments`.
Send a bearer access token with the authority shown below.

| Method | Route | Access | Success | Purpose |
| --- | --- | --- | ---: | --- |
| `GET` | `/api/v1/appointments` | `APPOINTMENT_READ` | 200 | List appointments with pagination |
| `GET` | `/api/v1/appointments/{id}` | `APPOINTMENT_READ` | 200 | Get an appointment by UUID |
| `POST` | `/api/v1/appointments` | `APPOINTMENT_CREATE` | 201 | Create an appointment |
| `PUT` | `/api/v1/appointments/{id}` | `APPOINTMENT_UPDATE` | 200 | Update schedule, type, reason, and notes |
| `PATCH` | `/api/v1/appointments/status/{id}` | `APPOINTMENT_CANCEL` | 200 | Request a status transition |

## Behavior

The [appointment creation sequence](../../documents/architecture/create-appointment.html) follows the gateway request through the database write and the asynchronous confirmation in Mailpit. Download the HTML to open the interactive diagram locally.

- On creation, the service calls Patient and Doctor through OpenFeign to verify that both records exist and are active. It forwards the caller’s bearer token, so the caller also needs `PATIENT_READ` and `DOCTOR_READ` for these lookups.
- A dependency timeout returns `504`. An unavailable dependency returns `503`. Access denials and unexpected dependency responses return `502`.
- Creation and schedule updates check for overlapping appointments for the same doctor and date. The overlap query includes cancelled appointments and excludes the appointment being updated. The check runs before the write in application code.
- New appointments start in `SCHEDULED`. The status endpoint accepts requests for `CONFIRMED`, `COMPLETED`, `CANCELLED`, and `NO_SHOW`, subject to domain transition rules. All four actions currently use the endpoint authority `APPOINTMENT_CANCEL`.
- Appointment lists default to 20 results per page sorted by ID.

## Configuration

Use `APPOINTMENT_SERVER_DB_*`, `APPOINTMENT_SERVER_PORT`, and `APPOINTMENT_SERVER_PROFILES` with the shared JWT signing key. The creation flow needs both Patient and Doctor reachable through service discovery.

See the [platform setup](../../README.md#run-with-docker-compose) and [Docker environment template](../../deployment/env/.env.docker.example).

## Tests and coverage

The November 25, 2026 run at `f9c0300` passed **140 tests** with zero failures, errors, or skips. JaCoCo measured **90.6% line coverage** and **77.4% branch coverage**. The service met its configured coverage checks.

The December 2, 2026 targeted run passed all **23** cases in
`AppointmentServiceImplTest`, including the scheduled-event outbox assertion.

To generate the reports locally, run these two commands from the repository root with Docker available for Testcontainers. The first runs the tests and generates JaCoCo coverage. The second renders the Surefire HTML from those test results.

```sh
mvn -pl services/appointment-service -am clean verify
mvn -pl services/appointment-service surefire-report:report-only
```

After the commands complete, open the generated HTML files:

- JaCoCo — `services/appointment-service/target/site/jacoco/index.html`
- Surefire — `services/appointment-service/target/reports/surefire.html`
