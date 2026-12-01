package com.studentmanagement.service;

import com.studentmanagement.exception.RecordNotFoundException;
import com.studentmanagement.exception.ValidationException;
import com.studentmanagement.model.AcademicEvaluator;
import com.studentmanagement.model.FeeAccount;
import com.studentmanagement.model.ScholarshipPolicy;
import com.studentmanagement.model.Student;
import com.studentmanagement.model.analytics.AnalyticsRecords.DepartmentFeeSummary;
import com.studentmanagement.repository.FeeRepository;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class FeeService {

    private final FeeRepository feeRepository;
    private final StudentService studentService;
    private final ReportService reportService;
    private final AcademicEvaluator scholarshipEvaluator;

    public FeeService(
            FeeRepository feeRepository,
            StudentService studentService,
            ReportService reportService
    ) {
        this(
                feeRepository,
                studentService,
                reportService,
                defaultScholarshipEvaluator()
        );
    }

    public FeeService(
            FeeRepository feeRepository,
            StudentService studentService,
            ReportService reportService,
            AcademicEvaluator scholarshipEvaluator
    ) {
        this.feeRepository = feeRepository;
        this.studentService = studentService;
        this.reportService = reportService;
        this.scholarshipEvaluator = scholarshipEvaluator;
    }

    public static AcademicEvaluator defaultScholarshipEvaluator() {
        return (
                studentId,
                overallAverage,
                allCoursesCompleted,
                hasFailingCourse,
                completedCourseCount
        ) -> allCoursesCompleted
                && !hasFailingCourse
                && completedCourseCount >= ScholarshipPolicy.MINIMUM_COMPLETED_COURSES
                && overallAverage.isPresent()
                && BigDecimal.valueOf(overallAverage.getAsDouble())
                .compareTo(ScholarshipPolicy.MINIMUM_OVERALL_AVERAGE) >= 0;
    }

    public FeeAccount assignFees(String studentId, BigDecimal amount) {

        Student student = studentService.getStudent(studentId);
        BigDecimal normalized = FeeAccount.normalizeMoney(amount, "Assigned fees");

        if (normalized.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Assigned fees must be greater than zero.");
        }

        Optional<FeeAccount> existing = feeRepository.findById(student.getId());

        if (existing.isPresent()) {
            FeeAccount account = existing.orElseThrow();
            account.assignFees(normalized);
            feeRepository.update(account);
            return account.copy();
        }

        FeeAccount account = new FeeAccount(student.getId(), normalized, BigDecimal.ZERO);
        feeRepository.add(account);
        return account.copy();
    }

    public FeeAccount recordPayment(String studentId, BigDecimal payment) {

        FeeAccount account = getAccount(studentId);
        account.recordPayment(payment);
        feeRepository.update(account);
        return account.copy();
    }

    public FeeAccount getAccount(String studentId) {

        Student student = studentService.getStudent(studentId);

        return feeRepository.findById(student.getId())
                .map(FeeAccount::copy)
                .orElseThrow(() -> new RecordNotFoundException(
                        "No fee account found for student: " + student.getId()
                ));
    }

    public Optional<FeeAccount> findAccount(String studentId) {

        Student student = studentService.getStudent(studentId);

        return feeRepository.findById(student.getId()).map(FeeAccount::copy);
    }

    public List<FeeAccount> getAllAccounts() {
        return feeRepository.findAll().stream()
                .map(FeeAccount::copy)
                .sorted(Comparator.comparing(FeeAccount::getStudentId))
                .toList();
    }

    public List<FeeAccount> getFullyPaidAccounts() {
        return getAllAccounts().stream()
                .filter(FeeAccount::isFullyPaid)
                .toList();
    }

    public List<FeeAccount> getPartiallyPaidAccounts() {
        return getAllAccounts().stream()
                .filter(FeeAccount::isPartiallyPaid)
                .toList();
    }

    public boolean isScholarshipEligible(String studentId) {

        Student student = studentService.getStudent(studentId);

        OptionalDouble overallAverage =
                reportService.getStudentOverallAverage(student.getId());

        var enrollments = reportService.getStudentReport(student.getId());

        boolean allCompleted = !enrollments.isEmpty()
                && enrollments.stream().allMatch(result -> result.grade().isPresent());

        boolean hasFailingCourse = enrollments.stream()
                .anyMatch(result -> result.grade()
                        .map(grade -> grade == com.studentmanagement.model.Grade.F)
                        .orElse(false));

        long completed = enrollments.stream()
                .filter(result -> result.grade().isPresent())
                .count();

        return scholarshipEvaluator.evaluate(
                student.getId(),
                overallAverage,
                allCompleted,
                hasFailingCourse,
                (int) completed
        );
    }

    public FeeAccount applyScholarship(String studentId) {

        if (!isScholarshipEligible(studentId)) {
            throw new ValidationException(
                    "Student is not eligible for a scholarship discount."
            );
        }

        FeeAccount account = getMutableAccount(studentId);
        account.applyScholarshipDiscount(ScholarshipPolicy.DISCOUNT_PERCENT);
        feeRepository.update(account);
        return account.copy();
    }

    public List<DepartmentFeeSummary> getDepartmentFeeSummaries() {

        Map<String, Student> studentsById = studentService.getAllStudents().stream()
                .collect(Collectors.toMap(Student::getId, Function.identity()));

        Predicate<FeeAccount> hasStudent = account ->
                studentsById.containsKey(account.getStudentId());

        return getAllAccounts().stream()
                .filter(hasStudent)
                .collect(Collectors.groupingBy(
                        account -> studentsById.get(account.getStudentId()).getDepartment()
                ))
                .entrySet().stream()
                .map(entry -> {
                    List<FeeAccount> accounts = entry.getValue();

                    BigDecimal assigned = accounts.stream()
                            .map(FeeAccount::getTotalAssigned)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal paid = accounts.stream()
                            .map(FeeAccount::getAmountPaid)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal outstanding = accounts.stream()
                            .map(FeeAccount::getOutstandingBalance)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    long fullyPaid = accounts.stream().filter(FeeAccount::isFullyPaid).count();
                    long partiallyPaid = accounts.stream().filter(FeeAccount::isPartiallyPaid).count();

                    return new DepartmentFeeSummary(
                            entry.getKey(),
                            accounts.size(),
                            assigned,
                            paid,
                            outstanding,
                            fullyPaid,
                            partiallyPaid
                    );
                })
                .sorted(Comparator.comparing(DepartmentFeeSummary::department))
                .toList();
    }

    public void restoreAccount(FeeAccount account) {

        if (feeRepository.existsById(account.getStudentId())) {
            feeRepository.update(account);
        } else {
            feeRepository.add(account);
        }
    }

    private FeeAccount getMutableAccount(String studentId) {

        Student student = studentService.getStudent(studentId);

        return feeRepository.findById(student.getId())
                .orElseThrow(() -> new RecordNotFoundException(
                        "No fee account found for student: " + student.getId()
                ));
    }
}
