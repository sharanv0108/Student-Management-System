package com.studentmanagement;

import com.studentmanagement.exception.ValidationException;
import com.studentmanagement.model.FeeAccount;
import com.studentmanagement.model.ScholarshipPolicy;
import com.studentmanagement.model.Student;
import com.studentmanagement.repository.CourseRepository;
import com.studentmanagement.repository.EnrollmentRepository;
import com.studentmanagement.repository.FeeRepository;
import com.studentmanagement.repository.StudentRepository;
import com.studentmanagement.service.CourseService;
import com.studentmanagement.service.EnrollmentService;
import com.studentmanagement.service.FeeService;
import com.studentmanagement.service.ReportService;
import com.studentmanagement.service.StudentService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AdmissionAndFeeServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-01-15T00:00:00Z"),
            ZoneOffset.UTC
    );

    private StudentService students;
    private EnrollmentService enrollments;
    private FeeService fees;

    @BeforeEach
    void setUp() {

        EnrollmentRepository enrollmentRepository = new EnrollmentRepository();
        FeeRepository feeRepository = new FeeRepository();

        students = new StudentService(
                new StudentRepository(),
                enrollmentRepository,
                feeRepository,
                FIXED_CLOCK
        );

        CourseService courses = new CourseService(
                new CourseRepository(),
                enrollmentRepository
        );

        enrollments = new EnrollmentService(
                enrollmentRepository,
                students,
                courses
        );

        ReportService reports = new ReportService(
                students,
                courses,
                enrollments
        );

        fees = new FeeService(
                feeRepository,
                students,
                reports
        );

        courses.addCourse(
                "CSE101",
                "Computer Science",
                List.of("Java", "Database")
        );
    }

    @Test
    void shouldSupportLegacyStudentsWithoutAdmissionDate() {

        Student student = students.addStudent(
                "ST001",
                "Arun",
                "arun@example.com",
                "CSE",
                3
        );

        assertTrue(student.getAdmissionDate().isEmpty());

        var tenure = students.calculateTenure("ST001", FIXED_CLOCK);

        assertFalse(tenure.admissionKnown());
        assertEquals("Unknown", tenure.formattedAdmissionDate());
    }

    @Test
    void shouldValidateAdmissionDateAndCalculateTenure() {

        students.addStudent(
                "ST001",
                "Arun",
                "arun@example.com",
                "CSE",
                3,
                LocalDate.of(2024, 1, 15)
        );

        assertThrows(
                ValidationException.class,
                () -> students.updateAdmissionDate(
                        "ST001",
                        LocalDate.of(2027, 1, 1)
                )
        );

        var tenure = students.calculateTenure("ST001", FIXED_CLOCK);

        assertTrue(tenure.admissionKnown());
        assertEquals(2, LocalDate.of(2024, 1, 15).until(LocalDate.of(2026, 1, 15)).getYears());
        assertEquals(731, tenure.completedDays());
        assertEquals(1, students.filterByAdmissionYear(2024).size());
    }

    @Test
    void shouldCalculateFeesWithBigDecimalPrecision() {

        students.addStudent(
                "ST001",
                "Arun",
                "arun@example.com",
                "CSE",
                3
        );

        FeeAccount assigned = fees.assignFees(
                "ST001",
                new BigDecimal("10000.555")
        );

        assertEquals(new BigDecimal("10000.56"), assigned.getTotalAssigned());

        FeeAccount paid = fees.recordPayment(
                "ST001",
                new BigDecimal("2500.1")
        );

        assertEquals(new BigDecimal("2500.10"), paid.getAmountPaid());
        assertEquals(new BigDecimal("7500.46"), paid.getOutstandingBalance());
        assertTrue(paid.isPartiallyPaid());
        assertFalse(paid.isFullyPaid());
    }

    @Test
    void shouldRejectInvalidFeeOperations() {

        students.addStudent(
                "ST001",
                "Arun",
                "arun@example.com",
                "CSE",
                3
        );

        fees.assignFees("ST001", new BigDecimal("5000.00"));

        assertThrows(
                IllegalArgumentException.class,
                () -> fees.recordPayment("ST001", new BigDecimal("-10"))
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> fees.recordPayment("ST001", new BigDecimal("6000.00"))
        );
    }

    @Test
    void shouldEvaluateScholarshipEligibilityDeterministically() {

        students.addStudent(
                "ST001",
                "Arun",
                "arun@example.com",
                "CSE",
                3
        );

        enrollments.enrollStudent("ST001", "CSE101");
        enrollments.recordMark("ST001", "CSE101", "Java", 90);
        enrollments.recordMark("ST001", "CSE101", "Database", 85);

        fees.assignFees("ST001", new BigDecimal("20000.00"));

        assertTrue(fees.isScholarshipEligible("ST001"));

        FeeAccount discounted = fees.applyScholarship("ST001");

        BigDecimal expected = new BigDecimal("20000.00")
                .multiply(
                        BigDecimal.ONE.subtract(
                                ScholarshipPolicy.DISCOUNT_PERCENT
                                        .divide(new BigDecimal("100"))
                        )
                )
                .setScale(2, FeeAccount.MONEY_ROUNDING);

        assertEquals(expected, discounted.getTotalAssigned());
    }

    @Test
    void shouldRejectScholarshipWithoutCompletedPerformance() {

        students.addStudent(
                "ST001",
                "Arun",
                "arun@example.com",
                "CSE",
                3
        );

        enrollments.enrollStudent("ST001", "CSE101");
        enrollments.recordMark("ST001", "CSE101", "Java", 95);

        fees.assignFees("ST001", new BigDecimal("10000.00"));

        assertFalse(fees.isScholarshipEligible("ST001"));

        assertThrows(
                ValidationException.class,
                () -> fees.applyScholarship("ST001")
        );
    }
}
