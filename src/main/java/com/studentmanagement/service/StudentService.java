package com.studentmanagement.service;

import com.studentmanagement.exception.DuplicateRecordException;
import com.studentmanagement.exception.RecordNotFoundException;
import com.studentmanagement.exception.ValidationException;
import com.studentmanagement.model.Student;
import com.studentmanagement.model.analytics.AnalyticsRecords.AdmissionStatistics;
import com.studentmanagement.model.analytics.AnalyticsRecords.TenureInfo;
import com.studentmanagement.repository.EnrollmentRepository;
import com.studentmanagement.repository.FeeRepository;
import com.studentmanagement.repository.StudentRepository;
import com.studentmanagement.util.InputValidator;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class StudentService {

    public static final DateTimeFormatter ADMISSION_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final StudentRepository studentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final FeeRepository feeRepository;
    private final Clock clock;

    public StudentService(
            StudentRepository studentRepository,
            EnrollmentRepository enrollmentRepository
    ) {
        this(studentRepository, enrollmentRepository, new FeeRepository(), Clock.systemDefaultZone());
    }

    public StudentService(
            StudentRepository studentRepository,
            EnrollmentRepository enrollmentRepository,
            FeeRepository feeRepository
    ) {
        this(studentRepository, enrollmentRepository, feeRepository, Clock.systemDefaultZone());
    }

    public StudentService(
            StudentRepository studentRepository,
            EnrollmentRepository enrollmentRepository,
            FeeRepository feeRepository,
            Clock clock
    ) {
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.feeRepository = feeRepository;
        this.clock = clock;
    }

    public Student addStudent(
            String id,
            String name,
            String email,
            String department,
            int year
    ) {
        return addStudent(id, name, email, department, year, Optional.empty());
    }

    public Student addStudent(
            String id,
            String name,
            String email,
            String department,
            int year,
            LocalDate admissionDate
    ) {
        return addStudent(
                id,
                name,
                email,
                department,
                year,
                Optional.ofNullable(admissionDate)
        );
    }

    public Student addStudent(
            String id,
            String name,
            String email,
            String department,
            int year,
            Optional<LocalDate> admissionDate
    ) {
        Student student = createStudent(
                id, name, email, department, year, admissionDate
        );

        checkEmailAvailability(student.getEmail(), student.getId());
        studentRepository.add(student);
        return student;
    }

    public Student getStudent(String id) {

        String normalizedId =
                InputValidator.normalizeId(id, "Student ID");

        return studentRepository.findById(normalizedId)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Student not found: " + normalizedId
                ));
    }

    public Student updateStudent(
            String id,
            String name,
            String email,
            String department,
            int year
    ) {
        Student existing = getStudent(id);

        Student updated = createStudent(
                existing.getId(),
                name,
                email,
                department,
                year,
                existing.getAdmissionDate()
        );

        checkEmailAvailability(updated.getEmail(), updated.getId());
        studentRepository.update(updated);
        return updated;
    }

    public Student updateAdmissionDate(String id, LocalDate admissionDate) {

        Student existing = getStudent(id);
        LocalDate validated = InputValidator.validateAdmissionDate(
                admissionDate,
                LocalDate.now(clock)
        );

        Student updated = createStudent(
                existing.getId(),
                existing.getName(),
                existing.getEmail(),
                existing.getDepartment(),
                existing.getYear(),
                Optional.of(validated)
        );

        studentRepository.update(updated);
        return updated;
    }

    public void clearAdmissionDate(String id) {

        Student existing = getStudent(id);

        Student updated = createStudent(
                existing.getId(),
                existing.getName(),
                existing.getEmail(),
                existing.getDepartment(),
                existing.getYear(),
                Optional.empty()
        );

        studentRepository.update(updated);
    }

    public void deleteStudent(String id) {

        Student student = getStudent(id);

        if (!enrollmentRepository
                .findByStudentId(student.getId()).isEmpty()) {

            throw new ValidationException(
                    "Remove the student's enrollments before deleting."
            );
        }

        studentRepository.deleteById(student.getId());
        feeRepository.findById(student.getId())
                .ifPresent(account -> feeRepository.deleteById(account.getStudentId()));
    }

    public List<Student> getAllStudents() {
        return studentRepository.findAll().stream()
                .sorted()
                .toList();
    }

    public List<Student> searchStudents(String keyword) {

        String query = InputValidator
                .requireText(keyword, "Search keyword")
                .toLowerCase(Locale.ROOT);

        Predicate<Student> matches = student ->
                containsIgnoreCase(student.getId(), query)
                        || containsIgnoreCase(student.getName(), query)
                        || containsIgnoreCase(student.getEmail(), query)
                        || containsIgnoreCase(student.getDepartment(), query);

        return getAllStudents().stream()
                .filter(matches)
                .toList();
    }

    public List<Student> filterByDepartment(String department) {

        String normalizedDepartment = InputValidator
                .normalizeId(department, "Department");

        return filterStudents(
                student -> student.getDepartment().equals(normalizedDepartment)
        );
    }

    public List<Student> filterByYear(int year) {

        InputValidator.validateYear(year);

        return filterStudents(student -> student.getYear() == year);
    }

    public List<Student> filterByAdmissionYear(int admissionYear) {

        if (admissionYear < 1900 || admissionYear > LocalDate.now(clock).getYear()) {
            throw new ValidationException(
                    "Admission year is outside the supported range."
            );
        }

        return filterStudents(student ->
                student.getAdmissionDate()
                        .map(date -> date.getYear() == admissionYear)
                        .orElse(false)
        );
    }

    public List<Student> filterStudents(Predicate<Student> predicate) {
        return getAllStudents().stream()
                .filter(predicate)
                .toList();
    }

    public List<Student> sortByName() {
        return studentRepository.findAll().stream()
                .sorted(
                        Comparator.comparing(
                                        Student::getName,
                                        String.CASE_INSENSITIVE_ORDER
                                )
                                .thenComparing(Student::getId)
                )
                .toList();
    }

    public List<Student> sortByDepartment() {
        return studentRepository.findAll().stream()
                .sorted(
                        Comparator.comparing(Student::getDepartment)
                                .thenComparing(Student::getName)
                                .thenComparing(Student::getId)
                )
                .toList();
    }

    public TenureInfo calculateTenure(String id) {
        return calculateTenure(id, clock);
    }

    public TenureInfo calculateTenure(String id, Clock referenceClock) {

        Student student = getStudent(id);
        LocalDate today = LocalDate.now(referenceClock);

        return student.getAdmissionDate()
                .map(admissionDate -> {
                    if (admissionDate.isAfter(today)) {
                        throw new ValidationException(
                                "Admission date cannot be after the reference date."
                        );
                    }

                    Period period = Period.between(admissionDate, today);
                    long days = ChronoUnit.DAYS.between(admissionDate, today);

                    String description = String.format(
                            Locale.ROOT,
                            "%d year(s), %d month(s), %d day(s)",
                            period.getYears(),
                            period.getMonths(),
                            period.getDays()
                    );

                    return new TenureInfo(
                            student.getId(),
                            ADMISSION_DATE_FORMAT.format(admissionDate),
                            description,
                            days,
                            true
                    );
                })
                .orElseGet(() -> new TenureInfo(
                        student.getId(),
                        "Unknown",
                        "Admission date unknown",
                        0L,
                        false
                ));
    }

    public AdmissionStatistics getAdmissionStatistics() {

        List<Student> students = getAllStudents();

        long known = students.stream()
                .filter(Student::hasAdmissionDate)
                .count();

        Map<Integer, Long> byYear = students.stream()
                .map(Student::getAdmissionDate)
                .flatMap(Optional::stream)
                .collect(Collectors.groupingBy(
                        LocalDate::getYear,
                        Collectors.counting()
                ));

        return new AdmissionStatistics(
                (int) known,
                students.size() - (int) known,
                Map.copyOf(byYear)
        );
    }

    public int getStudentCount() {
        return studentRepository.count();
    }

    private Student createStudent(
            String id,
            String name,
            String email,
            String department,
            int year,
            Optional<LocalDate> admissionDate
    ) {
        Optional<LocalDate> validatedAdmission = Optional.empty();

        if (admissionDate != null && admissionDate.isPresent()) {
            validatedAdmission = Optional.of(
                    InputValidator.validateAdmissionDate(
                            admissionDate.orElseThrow(),
                            LocalDate.now(clock)
                    )
            );
        }

        return new Student(
                InputValidator.normalizeId(id, "Student ID"),
                InputValidator.requireText(name, "Name"),
                InputValidator.validateEmail(email),
                InputValidator.normalizeId(department, "Department"),
                InputValidator.validateYear(year),
                validatedAdmission
        );
    }

    private void checkEmailAvailability(
            String email,
            String currentStudentId
    ) {
        studentRepository.findAll().stream()
                .filter(student -> student.getEmail().equalsIgnoreCase(email))
                .filter(student -> !student.getId().equals(currentStudentId))
                .findAny()
                .ifPresent(student -> {
                    throw new DuplicateRecordException(
                            "Email is already registered: " + email
                    );
                });
    }

    private static boolean containsIgnoreCase(String value, String query) {
        return value.toLowerCase(Locale.ROOT).contains(query);
    }
}
