package com.studentmanagement;

import com.studentmanagement.repository.CourseRepository;
import com.studentmanagement.repository.EnrollmentRepository;
import com.studentmanagement.repository.FeeRepository;
import com.studentmanagement.repository.StudentRepository;
import com.studentmanagement.service.AcademicAnalyticsService;
import com.studentmanagement.service.ConcurrentReportService;
import com.studentmanagement.service.CourseService;
import com.studentmanagement.service.EnrollmentService;
import com.studentmanagement.service.FeeService;
import com.studentmanagement.service.ReportExportService;
import com.studentmanagement.service.ReportService;
import com.studentmanagement.service.StudentService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConcurrentAndExportServiceTest {

    @TempDir
    Path temporaryDirectory;

    private ConcurrentReportService concurrentReports;
    private ReportExportService exportService;
    private FeeService fees;

    @BeforeEach
    void setUp() {

        EnrollmentRepository enrollmentRepository = new EnrollmentRepository();
        FeeRepository feeRepository = new FeeRepository();

        StudentService students = new StudentService(
                new StudentRepository(),
                enrollmentRepository,
                feeRepository
        );

        CourseService courses = new CourseService(
                new CourseRepository(),
                enrollmentRepository
        );

        EnrollmentService enrollments = new EnrollmentService(
                enrollmentRepository,
                students,
                courses
        );

        ReportService reports = new ReportService(
                students,
                courses,
                enrollments
        );

        fees = new FeeService(feeRepository, students, reports);

        AcademicAnalyticsService analytics = new AcademicAnalyticsService(
                students,
                courses,
                enrollments,
                reports
        );

        concurrentReports = new ConcurrentReportService(analytics);

        exportService = new ReportExportService(
                temporaryDirectory.resolve("reports"),
                reports,
                analytics,
                fees
        );

        courses.addCourse(
                "CSE101",
                "Computer Science",
                List.of("Java", "Database")
        );

        students.addStudent(
                "ST001",
                "Arun",
                "arun@example.com",
                "CSE",
                3
        );

        enrollments.enrollStudent("ST001", "CSE101");
        enrollments.recordMark("ST001", "CSE101", "Java", 90);
        enrollments.recordMark("ST001", "CSE101", "Database", 88);

        fees.assignFees("ST001", new BigDecimal("15000.00"));
        fees.recordPayment("ST001", new BigDecimal("5000.00"));
    }

    @Test
    void shouldGenerateConcurrentReportsSuccessfully() {

        ConcurrentReportService.ReportOutcome outcome =
                concurrentReports.generateReports(3);

        assertTrue(outcome.isSuccessful());
        assertNotNull(outcome.bundle());
        assertEquals(1, outcome.bundle().enrollmentProgress().completed());
        assertFalse(outcome.bundle().meritRanking().isEmpty());
        assertFalse(outcome.bundle().topPerformers().isEmpty());
    }

    @Test
    void shouldExportReportsWithUtf8Encoding() throws Exception {

        Path performance = exportService.exportStudentPerformanceCsv();
        Path department = exportService.exportDepartmentAnalyticsCsv();
        Path subject = exportService.exportSubjectPerformanceCsv();
        Path merit = exportService.exportMeritRankingCsv();
        Path feeSummary = exportService.exportFeeSummaryCsv();
        Path summary = exportService.exportConsolidatedSummary();

        assertTrue(Files.exists(performance));
        assertTrue(Files.exists(department));
        assertTrue(Files.exists(subject));
        assertTrue(Files.exists(merit));
        assertTrue(Files.exists(feeSummary));
        assertTrue(Files.exists(summary));

        String performanceText = Files.readString(performance, StandardCharsets.UTF_8);
        String feeText = Files.readString(feeSummary, StandardCharsets.UTF_8);
        String summaryText = Files.readString(summary, StandardCharsets.UTF_8);

        assertTrue(performanceText.contains("ST001"));
        assertTrue(feeText.contains("15000.00"));
        assertTrue(summaryText.contains("CONSOLIDATED ACADEMIC SUMMARY"));
    }
}
