# Student Management and Academic Analytics System

A console-based academic administration application built with Java 21 and Maven. It extends the original student management baseline with admission tenure tracking, fee and scholarship handling, academic analytics, concurrent report generation, and CSV/text report export.

The application follows a layered architecture and uses CSV-based persistent storage without requiring an external database.

## Features

### Student Management

- Register, view, update, and delete student records.
- Validate student identifiers, email addresses, and academic years.
- Prevent duplicate student IDs and email addresses.
- Search students by ID, name, email, or department.
- Filter students by department, academic year, or admission year.
- Sort students by ID, name, or department.

### Course Management

- Create, view, update, and delete courses.
- Configure multiple subjects for each course.
- Prevent duplicate course codes and subject names.
- Search courses by code, name, or subject.
- Protect courses with existing student enrollments.

### Enrollment Management

- Enroll students in multiple courses.
- View student-specific and course-specific enrollments.
- Prevent duplicate and invalid enrollments.
- Remove enrollments and their associated marks.
- Maintain referential integrity between academic records.

### Marks and Grades

- Record, update, and remove individual subject marks.
- Enter marks for all subjects in a single operation.
- Calculate total marks, averages, and grades.
- Represent completed, failed, and pending outcomes with a sealed academic-result hierarchy.
- Incomplete academic results are never treated as zero.

### Performance Reports

- Academic administration dashboard.
- Individual student performance reports.
- Course-wise academic results.
- Subject-weighted overall student averages.
- Course averages and highest scores.
- Pass and failure statistics.
- Merit rankings with tie handling.
- Department-wise student distribution.

### Academic Analytics

- Department-wise academic performance.
- Subject-wise average, highest, and lowest marks.
- Subject-wise pass and failure percentages.
- Overall student merit rankings.
- Grade distribution.
- Top-performing students.
- Academically at-risk student identification.
- Combined department and academic-year filters.
- Completed and pending enrollment statistics.

### Admission and Tenure Management

- Optional admission dates using `LocalDate`.
- Admission-date validation against a reference date/clock.
- Tenure calculation with `Period` and `ChronoUnit`.
- Formatted admission dates with `DateTimeFormatter`.
- Admission-year filtering and admission statistics.
- Legacy students without an admission date remain valid and are shown as unknown.

### Fees and Scholarship Management

- Assign academic fees and record payments with `BigDecimal`.
- Track outstanding balances and paid status.
- Classify accounts as fully paid or partially paid.
- Deterministic scholarship eligibility based on completed academic performance.
- Configurable scholarship discount through `ScholarshipPolicy`.
- Department-wise fee summaries.

### Concurrent Report Generation

- Independent analytical reports generated with virtual threads.
- `ExecutorService`, `CompletableFuture`, and `CompletableFuture.allOf()`.
- Immutable snapshots taken before concurrent processing.
- Exception handling and orderly executor shutdown.

### Report Export

- Student performance, department analytics, subject performance, merit ranking, and fee summary CSV exports.
- Consolidated academic summary in plain text.
- UTF-8 encoding, CSV escaping, and Java NIO file operations.
- Reports are written under the local `reports/` directory.

### Data Persistence

- CSV-based storage with UTF-8 encoding.
- Automatic restoration of previously saved records.
- Backward-compatible loading of existing `academic-records.csv` files.
- Optional `ADMISSION` and `FEE` records for extended fields.
- Temporary-file-based saving with atomic replacement where supported.
- Invalid loads leave the original file untouched.
- Manual saving and automatic saving on normal exit.

## Technology Stack

| Technology | Purpose |
| --- | --- |
| Java 21 | Application development |
| Apache Maven | Build and dependency management |
| JUnit 5 | Automated testing |
| Java Collections Framework | In-memory data management |
| Java Stream API | Filtering, sorting, aggregation, and analytics |
| Java NIO | File operations and persistent storage |
| CSV | Academic record storage |

The application has no external runtime dependencies beyond the JDK and Maven test libraries.

## Architecture

```text
Console Interface
        |
   Service Layer
        |
 Repository Layer
        |
    Domain Models

CSV Persistence <--> Application Services
Reports Directory <--> Export / Concurrent Reporting
```

Package layout:

```text
com.studentmanagement
|-- model / model.analytics
|-- repository
|-- service
|-- ui
|-- util
`-- exception
```

## Project Structure

```text
01-Student-Management-System/
|-- data/
|-- reports/
|-- src/
|   |-- main/java/com/studentmanagement/
|   `-- test/java/com/studentmanagement/
|-- .gitignore
|-- pom.xml
`-- README.md
```

## Prerequisites

- JDK 21 or a compatible newer JDK.
- Apache Maven 3.9 or later.

Verify the development environment:

```bash
java -version
mvn -version
```

## Getting Started

Build the application:

```bash
mvn clean package
```

Run the executable JAR:

```bash
java -jar target/student-management-system.jar
```

Use an isolated data file when experimenting:

```bash
java -jar target/student-management-system.jar data/demo-records.csv
```

## Application Menu

```text
----------------------------------------------------
  STUDENT MANAGEMENT AND ACADEMIC ANALYTICS
----------------------------------------------------
Students: 0 | Courses: 0 | Enrollments: 0

1. Student Management
2. Course Management
3. Enrollment Management
4. Marks and Grades
5. Performance Reports
6. Advanced Search and Filter
7. Academic Analytics
8. Admission and Tenure Management
9. Fees and Scholarship Management
10. Concurrent Report Generation
11. Export Academic Reports
12. Save Data
13. Exit
```

## Grading Policy

| Marks | Grade | Description |
| --- | --- | --- |
| 90-100 | A+ | Outstanding |
| 80 to below 90 | A | Excellent |
| 70 to below 80 | B | Very Good |
| 60 to below 70 | C | Good |
| 50 to below 60 | D | Pass |
| Below 50 | F | Fail |

A final course grade is calculated only after all required subjects have been graded.

A mark below 50 in any subject results in an overall failing course grade, regardless of the average.

Pending marks are excluded from final grades and overall averages. They are never substituted with zero.

Merit rankings include completed passing results only. Students with identical averages share the same rank.

## Scholarship Policy

Scholarship eligibility requires:

- at least one enrollment
- every enrollment fully graded
- no failing course grades
- subject-weighted overall average at or above `80.00`

Eligible students receive a `25.00%` discount on assigned fees.

All fee amounts use `BigDecimal` with scale `2` and `HALF_UP` rounding. Negative amounts, invalid discounts, and overpayments are rejected.

## Concurrency Design

`ConcurrentReportService` captures immutable analytical snapshots and then evaluates independent report tasks through `Executors.newVirtualThreadPerTaskExecutor()`. Results are joined with `CompletableFuture.allOf()` before the executor is closed.

## Data Storage

Academic records are stored in:

```text
data/academic-records.csv
```

Generated reports are stored in:

```text
reports/
```

Legacy student rows remain readable without admission or fee data. When those details exist, they are persisted as separate `ADMISSION` and `FEE` records.

## Testing

Run all tests:

```bash
mvn test
```

Perform a clean build and verification:

```bash
mvn clean verify
```

The suite covers student, course, enrollment, reporting, analytics, admission, fees, scholarship, concurrency, export, and CSV compatibility scenarios. Temporary directories isolate test data from local academic records.

## Verification status

| Area | Status |
|------|--------|
| Domain services, CSV persistence compatibility, analytics, fees/scholarship, concurrent reporting and export | **Verified** by the automated JUnit suite (`mvn clean verify`) |
| Interactive console menus and end-to-end operator workflows | **Implemented**; exercised manually via the packaged JAR |
| Local `data/` and `reports/` directories | Runtime artifacts; excluded from publication by `.gitignore` |

## Limitations

- Designed for single-user console-based operation.
- Does not provide authentication or multi-user access.
- Academic records are stored locally rather than in a database.
- Unsaved changes may be lost if the process is forcibly terminated.
- Scholarship rules are intentionally simple and policy-driven rather than configurable at runtime through a UI.
