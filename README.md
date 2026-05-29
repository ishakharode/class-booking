# Class Offering Booking System

A production-ready backend service for a global live-learning platform where teachers conduct online classes for students across different timezones.

---

## Tech Stack

| Layer        | Technology                          |
|--------------|-------------------------------------|
| Language     | Java 17                             |
| Framework    | Spring Boot 3.2.5                   |
| Database     | MySQL 8.3                           |
| ORM          | Spring Data JPA / Hibernate         |
| Migrations   | Flyway                              |
| API Docs     | SpringDoc OpenAPI (Swagger UI)      |
| Build        | Maven 3.9                           |
| Container    | Docker + Docker Compose             |
| Tests        | JUnit 5 + H2 in-memory              |

---

## Setup Instructions

### Option A — Docker Compose (recommended)

```bash
# Clone the repo
git clone https://github.com/your-username/class-booking.git
cd class-booking

# Build and start MySQL + app
docker-compose up --build
```

The app will be available at http://localhost:8080  
Swagger UI: http://localhost:8080/swagger-ui.html

### Option B — Local (MySQL must be running)

```bash
# 1. Create the database
mysql -u root -p -e "CREATE DATABASE class_booking;"

# 2. Set environment variables (or edit application.properties)
export DB_URL=jdbc:mysql://localhost:3306/class_booking?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
export DB_USERNAME=root
export DB_PASSWORD=your_password

# 3. Run
./mvnw spring-boot:run
```

### Run Tests

```bash
./mvnw test
```

---

## Environment Variables

| Variable      | Default                                      | Description          |
|---------------|----------------------------------------------|----------------------|
| `DB_URL`      | `jdbc:mysql://localhost:3306/class_booking…` | JDBC connection URL  |
| `DB_USERNAME` | `root`                                       | DB username          |
| `DB_PASSWORD` | `password`                                   | DB password          |

---

## API Documentation

Full interactive docs at: **http://localhost:8080/swagger-ui.html**

### Authentication (simplified)

Pass the user's ID in the `X-User-Id` header on every request.  
*(In production this would be a JWT token; simplified here for clarity.)*

Seed users created by Flyway migration V2:

| ID | Name          | Role    | Timezone           |
|----|---------------|---------|--------------------|
| 1  | Alice Teacher | TEACHER | America/New_York   |
| 2  | Bob Teacher   | TEACHER | Asia/Kolkata       |
| 3  | Carol Parent  | PARENT  | Europe/London      |
| 4  | Dave Parent   | PARENT  | Asia/Tokyo         |

Seed courses: Python Coding (1), Art Drawing Class (2), Public Speaking (3), Minecraft Coding (4).

---

### Teacher APIs

#### Create Offering
```
POST /api/v1/teacher/offerings
X-User-Id: 1

{
  "courseId": 4,
  "title": "Minecraft Coding — Saturday Batch",
  "description": "8-week weekend coding course",
  "maxStudents": 20
}
```

#### Add Sessions
```
POST /api/v1/teacher/offerings/{offeringId}/sessions
X-User-Id: 1

{
  "sessions": [
    { "startTime": "2025-06-07T18:00:00", "endTime": "2025-06-07T19:00:00" },
    { "startTime": "2025-06-14T18:00:00", "endTime": "2025-06-14T19:00:00" },
    { "startTime": "2025-06-21T18:00:00", "endTime": "2025-06-21T19:00:00" }
  ]
}
```
Times are interpreted in the teacher's stored timezone (`America/New_York` for user 1).  
To specify explicit timezone offset: `"2025-06-07T18:00:00-04:00"`.

#### View My Offerings
```
GET /api/v1/teacher/offerings
X-User-Id: 1
```

---

### Parent APIs

#### Browse Available Offerings
```
GET /api/v1/parent/offerings
X-User-Id: 3

# Session times shown in parent's timezone (Europe/London)
# Override with ?timezone=Asia/Kolkata
```

#### Book an Offering
```
POST /api/v1/parent/bookings
X-User-Id: 3

{
  "offeringId": 1
}
```

Returns `409 Conflict` with conflicting session details if a schedule clash is detected.

#### View My Bookings
```
GET /api/v1/parent/bookings
X-User-Id: 3
```

#### Cancel a Booking
```
DELETE /api/v1/parent/bookings/{bookingId}
X-User-Id: 3
```

---

## Database Schema

```
users
  id, name, email, role (TEACHER|PARENT), timezone, created_at, updated_at

courses
  id, title, description, teacher_id → users.id, created_at, updated_at

offerings
  id, course_id → courses.id, teacher_id → users.id,
  title, description, teacher_timezone, max_students,
  status (DRAFT|PUBLISHED|CANCELLED), created_at, updated_at

sessions
  id, offering_id → offerings.id, teacher_id → users.id,
  start_time (UTC), end_time (UTC),         ← always stored as UTC
  created_at, updated_at

bookings
  id, parent_id → users.id, offering_id → offerings.id,
  status (CONFIRMED|CANCELLED), booked_at, updated_at
  UNIQUE (parent_id, offering_id)           ← DB-level duplicate guard
```

---

## Timezone Handling

```
Teacher submits: "2025-06-07T18:00:00"  (no offset)
Teacher profile:  timezone = "America/New_York"
                  → EDT = UTC-4 in June
Stored in DB:     2025-06-07T22:00:00Z  (UTC)

Parent views (Europe/London BST = UTC+1):
  startTimeLocal  = "2025-06-07 23:00:00"
  displayTimezone = "Europe/London"

Parent views (Asia/Tokyo JST = UTC+9):
  startTimeLocal  = "2025-06-08 07:00:00"
  displayTimezone = "Asia/Tokyo"
```

- All datetimes stored as UTC `Instant` (maps to `DATETIME` in MySQL with server timezone set to UTC).
- `TimezoneUtil` handles parsing (with or without explicit offset) and display formatting.
- Timezone IDs follow the IANA database (e.g. `America/New_York`, `Asia/Kolkata`).

---

## Concurrency Handling

Three layers of defence against race conditions:

### 1. SERIALIZABLE Transaction Isolation
`bookOffering()` runs with `@Transactional(isolation = Isolation.SERIALIZABLE)`.  
This prevents phantom reads and write skew — the DB serializes concurrent transactions that touch the same rows.

### 2. Pessimistic Write Lock (SELECT … FOR UPDATE)
Before running conflict detection, we acquire an exclusive lock on the `offerings` row:
```java
entityManager.find(Offering.class, offeringId, LockModeType.PESSIMISTIC_WRITE);
```
This serializes concurrent booking attempts for the same offering — only one transaction holds the lock at a time; others wait.

### 3. Database Unique Constraint
`UNIQUE (parent_id, offering_id)` on the `bookings` table is the last safety net.  
A duplicate concurrent request that somehow slips through application logic hits this constraint and receives a clear error.

**Result:**
- Multiple parents booking the same offering → all succeed independently.
- A parent sending duplicate concurrent requests → only the first succeeds.
- Overlapping offerings → conflict detection prevents the booking.

---

## Assumptions

1. **Authentication is simplified** — user ID passed via header. Production would use JWT.
2. **Offerings are immediately PUBLISHED** on creation (no draft workflow needed for the assignment).
3. **No capacity enforcement** — `max_students` is stored but not enforced in booking logic (easy to add).
4. **Session times are validated** client-side for end > start; DB also has a CHECK constraint.
5. **Cancelled bookings free up the slot** — a parent can re-book after cancelling.
6. **Teachers own courses** — only the course's teacher can create offerings for that course.

---

## Project Structure

```
src/main/java/com/undoschool/booking/
├── ClassBookingApplication.java
├── config/
│   ├── OpenApiConfig.java       — Swagger configuration
│   └── TimezoneUtil.java        — All timezone conversion logic
├── controller/
│   ├── TeacherController.java   — Teacher APIs
│   └── ParentController.java    — Parent APIs
├── dto/
│   ├── request/                 — Incoming request bodies
│   └── response/                — Outgoing response DTOs
├── exception/
│   ├── GlobalExceptionHandler.java
│   ├── BookingConflictException.java
│   ├── BadRequestException.java
│   └── ResourceNotFoundException.java
├── model/                       — JPA entities
├── repository/                  — Spring Data repositories
└── service/
    ├── OfferingService.java      — Teacher ops + offering display
    └── BookingService.java       — Booking logic + conflict detection
```
