package com.studentmanagement;

import com.studentmanagement.model.AcademicResult;
import com.studentmanagement.model.Grade;
import com.studentmanagement.model.analytics.AnalyticsRecords.MeritEntry;
import com.studentmanagement.model.analytics.AnalyticsRecords.SubjectPerformance;
import com.studentmanagement.repository.CourseRepository;
import com.studentmanagement.repository.EnrollmentRepository;
import com.studentmanagement.repository.StudentRepository;
import com.studentmanagement.service.AcademicAnalyticsService;
import com.studentmanagement.service.CourseService;
import com.studentmanagement.service.EnrollmentService;
import com.studentmanagement.service.ReportService;
import com.studentmanagement.service.StudentService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AcademicAnalyticsServiceTest {

    private StudentService students;
    private EnrollmentService enrollments;
    private AcademicAnalyticsService analytics;

    @BeforeEach
    void setUp() {

        EnrollmentRepository repository = new EnrollmentRepository();

        students = new StudentService(
                new StudentRepository(),
                repository
        );

        CourseService courses = new CourseService(
                new CourseRepository(),
                repository
        );

        enrollments = new EnrollmentService(
                repository,
                students,
                courses
        );

        ReportService reports = new ReportService(
                students,
                courses,
                enrollments
        );

        analytics = new AcademicAnalyticsService(
                students,
                courses,
                enrollments,
                reports
        );

        courses.addCourse(
                "CSE101",
                "Computer Science",
                List.of("Java", "Database")
        );

        addStudent("ST001", "Arun", "CSE", 3);
        addStudent("ST002", "Priya", "CSE", 3);
        addStudent("ST003", "Ravi", "IT", 2);
        addStudent("ST004", "Divya", "IT", 2);

        recordMarks("ST001", 90, 90);
        recordMarks("ST002", 95, 85);
        recordMarks("ST003", 80, 80);
        enrollments.recordMark("ST004", "CSE101", "Java", 40);
    }

    private void addStudent(
            String id,
            String name,
            String department,
            int year
    ) {
        students.addStudent(
                id,
                name,
                id.toLowerCase() + "@example.com",
                department,
                year
        );

        enrollments.enrollStudent(id, "CSE101");
    }

    private void recordMarks(String id, int javaMarks, int databaseMarks) {
        enrollments.recordMark(id, "CSE101", "Java", javaMarks);
        enrollments.recordMark(id, "CSE101", "Database", databaseMarks);
    }

    @Test
    void shouldBuildDepartmentAndSubjectAnalytics() {

        assertFalse(analytics.getDepartmentPerformance().isEmpty());

        SubjectPerformance java = analytics.getSubjectPerformance().stream()
                .filter(subject -> subject.subject().equals("Java"))
                .findFirst()
                .orElseThrow();

        assertEquals(4, java.gradedCount());
        assertTrue(java.average().isPresent());
        assertTrue(java.passPercentage().isPresent());
        assertTrue(java.failPercentage().isPresent());
    }

    @Test
    void shouldRankStudentsAndHandleOverallTies() {

        List<MeritEntry> ranking = analytics.getOverallMeritRanking();

        assertEquals(3, ranking.size());
        assertEquals(1, ranking.get(0).rank());
        assertEquals(1, ranking.get(1).rank());
        assertEquals(3, ranking.get(2).rank());
    }

    @Test
    void shouldTreatIncompleteResultsAsPendingNotZero() {

        AcademicResult result = enrollments.resolveAcademicResult(
                enrollments.getEnrollment("ST004", "CSE101")
        );

        assertInstanceOf(AcademicResult.Pending.class, result);

        AcademicResult.Pending pending = (AcademicResult.Pending) result;

        assertEquals(1, pending.recordedSubjects());
        assertTrue(pending.recordedAverage().isPresent());
        assertEquals(40.0, pending.recordedAverage().orElseThrow(), 0.001);

        assertTrue(
                analytics.getOverallMeritRanking().stream()
                        .noneMatch(entry -> entry.studentId().equals("ST004"))
        );
    }

    @Test
    void shouldIdentifyAtRiskAndFilterByDepartmentYear() {

        assertFalse(analytics.identifyAtRiskStudents().isEmpty());

        var filtered = analytics.filterByDepartmentAndYear("CSE", 3);

        assertEquals("CSE", filtered.department());
        assertEquals(3, filtered.academicYear());
        assertEquals(2, filtered.enrollmentProgress().total());
        assertEquals(2, filtered.enrollmentProgress().completed());
    }

    @Test
    void shouldDescribeSealedAcademicResults() {

        AcademicResult completed = enrollments.resolveAcademicResult(
                enrollments.getEnrollment("ST001", "CSE101")
        );

        assertTrue(analytics.describeResult(completed).contains("Completed"));

        enrollments.recordMark("ST004", "CSE101", "Database", 80);

        AcademicResult failed = enrollments.resolveAcademicResult(
                enrollments.getEnrollment("ST004", "CSE101")
        );

        assertInstanceOf(AcademicResult.Failed.class, failed);
        assertEquals(Grade.F, ((AcademicResult.Failed) failed).grade());
    }
}
