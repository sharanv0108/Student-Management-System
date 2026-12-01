package com.studentmanagement;

import com.studentmanagement.model.Grade;
import com.studentmanagement.repository.CourseRepository;
import com.studentmanagement.repository.StudentRepository;
import com.studentmanagement.repository.EnrollmentRepository;
import com.studentmanagement.service.CourseService;
import com.studentmanagement.service.StudentService;
import com.studentmanagement.service.EnrollmentService;
import com.studentmanagement.service.ReportService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ReportServiceTest {

    private StudentService students;
    private CourseService courses;
    private EnrollmentService enrollments;
    private ReportService reports;

    @BeforeEach
    void setUp() {

        EnrollmentRepository repository =
                new EnrollmentRepository();

        students = new StudentService(
                new StudentRepository(),
                repository
        );

        courses = new CourseService(
                new CourseRepository(),
                repository
        );

        enrollments = new EnrollmentService(
                repository,
                students,
                courses
        );

        reports = new ReportService(
                students,
                courses,
                enrollments
        );

        courses.addCourse(
                "CSE101",
                "Computer Science",
                List.of("Java", "Database")
        );

        addStudent("ST001", "Arun", "CSE");
        addStudent("ST002", "Priya", "CSE");
        addStudent("ST003", "Ravi", "IT");
        addStudent("ST004", "Divya", "IT");
        addStudent("ST005", "Karthik", "ECE");

        recordMarks("ST001", 90, 90);
        recordMarks("ST002", 95, 85);
        recordMarks("ST003", 80, 80);
        recordMarks("ST004", 40, 80);
    }

    private void addStudent(
            String id,
            String name,
            String department
    ) {
        students.addStudent(
                id,
                name,
                id.toLowerCase(java.util.Locale.ROOT) + "@example.com",
                department,
                3
        );

        enrollments.enrollStudent(id, "CSE101");
    }

    private void recordMarks(
            String id,
            int javaMarks,
            int databaseMarks
    ) {
        enrollments.recordMark(
                id, "CSE101", "Java", javaMarks
        );

        enrollments.recordMark(
                id, "CSE101", "Database", databaseMarks
        );
    }

    @Test
    void shouldGenerateDashboardSummary() {

        ReportService.DashboardSummary summary =
                reports.getDashboardSummary();

        assertEquals(5, summary.students());
        assertEquals(1, summary.courses());
        assertEquals(5, summary.enrollments());
        assertEquals(4, summary.completedEnrollments());
        assertEquals(1, summary.pendingEnrollments());
    }

    @Test
    void shouldCalculateCourseStatistics() {

        ReportService.CourseStatistics statistics =
                reports.getCourseStatistics("CSE101");

        assertEquals(5, statistics.enrolledStudents());
        assertEquals(4, statistics.completedStudents());
        assertEquals(1, statistics.pendingStudents());
        assertEquals(3, statistics.passedStudents());
        assertEquals(1, statistics.failedStudents());

        assertEquals(
                80.0,
                statistics.averageMarks().orElseThrow(),
                0.001
        );

        assertEquals(
                90.0,
                statistics.highestAverage().orElseThrow(),
                0.001
        );

        assertEquals(
                75.0,
                statistics.passPercentage().orElseThrow(),
                0.001
        );
    }

    @Test
    void shouldRankPassingStudentsAndHandleTies() {

        List<ReportService.RankedStudent> ranking =
                reports.getCourseRanking("CSE101");

        assertEquals(3, ranking.size());

        assertEquals("ST001", ranking.get(0).studentId());
        assertEquals("ST002", ranking.get(1).studentId());
        assertEquals("ST003", ranking.get(2).studentId());

        assertEquals(1, ranking.get(0).rank());
        assertEquals(1, ranking.get(1).rank());
        assertEquals(3, ranking.get(2).rank());

        assertEquals(Grade.A_PLUS, ranking.get(0).grade());
        assertEquals(Grade.A, ranking.get(2).grade());
    }

    @Test
    void shouldGenerateIndividualAndDepartmentReports() {

        List<ReportService.CourseResult> results =
                reports.getStudentReport("ST001");

        assertEquals(1, results.size());

        assertEquals(
                Grade.A_PLUS,
                results.get(0).grade().orElseThrow()
        );

        assertEquals(
                90.0,
                reports.getStudentOverallAverage(
                        "ST001"
                ).orElseThrow(),
                0.001
        );

        assertTrue(
                reports.getStudentOverallAverage(
                        "ST005"
                ).isEmpty()
        );

        assertEquals(
                Map.of("CSE", 2, "IT", 2, "ECE", 1),
                reports.getDepartmentStatistics()
        );
    }

    @Test
    void shouldWeightOverallAverageBySubjectCount() {

        courses.addCourse(
                "CSE102",
                "Web Development",
                List.of("HTML")
        );

        enrollments.enrollStudent("ST001", "CSE102");

        assertTrue(
                reports.getStudentOverallAverage("ST001").isEmpty()
        );

        enrollments.recordMark(
                "ST001", "CSE102", "HTML", 60
        );

        assertEquals(
                80.0,
                reports.getStudentOverallAverage(
                        "ST001"
                ).orElseThrow(),
                0.001
        );
    }
}
