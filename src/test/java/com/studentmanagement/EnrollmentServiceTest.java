package com.studentmanagement;

import com.studentmanagement.exception.DuplicateRecordException;
import com.studentmanagement.exception.RecordNotFoundException;
import com.studentmanagement.exception.ValidationException;
import com.studentmanagement.model.Enrollment;
import com.studentmanagement.model.Grade;
import com.studentmanagement.repository.CourseRepository;
import com.studentmanagement.repository.StudentRepository;
import com.studentmanagement.repository.EnrollmentRepository;
import com.studentmanagement.service.CourseService;
import com.studentmanagement.service.StudentService;
import com.studentmanagement.service.EnrollmentService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EnrollmentServiceTest {

    private StudentService students;
    private EnrollmentService enrollments;

    @BeforeEach
    void setUp() {

        EnrollmentRepository repository =
                new EnrollmentRepository();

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

        students.addStudent(
                "ST001", "Arun",
                "arun@example.com", "CSE", 3
        );

        courses.addCourse(
                "CSE101",
                "Computer Science",
                List.of("Java", "Database", "Networks")
        );
    }

    @Test
    void shouldEnrollExistingStudent() {

        Enrollment enrollment = enrollments.enrollStudent(
                "st001", "cse101"
        );

        assertEquals("ST001", enrollment.getStudentId());
        assertEquals("CSE101", enrollment.getCourseCode());
        assertEquals(1, enrollments.getEnrollmentCount());
        assertFalse(enrollment.hasMarks());
    }

    @Test
    void shouldRejectInvalidAndDuplicateEnrollments() {

        assertThrows(
                RecordNotFoundException.class,
                () -> enrollments.enrollStudent("ST999", "CSE101")
        );

        assertThrows(
                RecordNotFoundException.class,
                () -> enrollments.enrollStudent("ST001", "CSE999")
        );

        enrollments.enrollStudent("ST001", "CSE101");

        assertThrows(
                DuplicateRecordException.class,
                () -> enrollments.enrollStudent("ST001", "CSE101")
        );
    }

    @Test
    void shouldCalculateCorrectAcademicResult() {

        Enrollment enrollment = enrollments.enrollStudent(
                "ST001", "CSE101"
        );

        enrollments.recordMark("ST001", "CSE101", "Java", 92);
        enrollments.recordMark("ST001", "CSE101", "Database", 85);
        enrollments.recordMark("ST001", "CSE101", "Networks", 78);

        assertEquals(255, enrollment.getTotalMarks());

        assertEquals(
                85.0,
                enrollment.getAverageMarks().orElseThrow(),
                0.001
        );

        assertEquals(
                Grade.A,
                enrollments.getFinalGrade(
                        "ST001", "CSE101"
                ).orElseThrow()
        );

        assertTrue(enrollments.isFullyGraded(enrollment));
    }

    @Test
    void shouldKeepIncompleteResultPending() {

        Enrollment enrollment = enrollments.enrollStudent(
                "ST001", "CSE101"
        );

        enrollments.recordMark(
                "ST001", "CSE101", "Java", 90
        );

        assertFalse(enrollments.isFullyGraded(enrollment));

        assertTrue(
                enrollments.getFinalGrade(
                        "ST001", "CSE101"
                ).isEmpty()
        );
    }

    @Test
    void shouldFailWhenAnySubjectIsFailed() {

        enrollments.enrollStudent("ST001", "CSE101");

        enrollments.recordMark("ST001", "CSE101", "Java", 95);
        enrollments.recordMark("ST001", "CSE101", "Database", 95);
        enrollments.recordMark("ST001", "CSE101", "Networks", 40);

        assertEquals(
                Grade.F,
                enrollments.getFinalGrade(
                        "ST001", "CSE101"
                ).orElseThrow()
        );
    }

    @Test
    void shouldValidateUpdateAndRemoveMarks() {

        Enrollment enrollment = enrollments.enrollStudent(
                "ST001", "CSE101"
        );

        assertThrows(
                ValidationException.class,
                () -> enrollments.recordMark(
                        "ST001", "CSE101", "Java", 105
                )
        );

        assertThrows(
                ValidationException.class,
                () -> enrollments.recordMark(
                        "ST001", "CSE101", "Python", 90
                )
        );

        enrollments.recordMark("ST001", "CSE101", "Java", 80);
        enrollments.recordMark("ST001", "CSE101", "java", 95);

        assertEquals(
                95,
                enrollment.getMarks().get("Java").intValue()
        );

        assertEquals(1, enrollment.getRecordedSubjectCount());

        enrollments.removeMark("ST001", "CSE101", "Java");

        assertFalse(enrollment.hasMarks());

        assertThrows(
                RecordNotFoundException.class,
                () -> enrollments.removeMark(
                        "ST001", "CSE101", "Java"
                )
        );
    }

    @Test
    void shouldProtectStudentWithExistingEnrollment() {

        enrollments.enrollStudent("ST001", "CSE101");

        assertThrows(
                ValidationException.class,
                () -> students.deleteStudent("ST001")
        );

        enrollments.removeEnrollment("ST001", "CSE101");

        students.deleteStudent("ST001");

        assertEquals(0, students.getStudentCount());
        assertEquals(0, enrollments.getEnrollmentCount());
    }

    @Test
    void shouldCalculateGradeBoundaries() {

        assertEquals(Grade.A_PLUS, Grade.fromMarks(100));
        assertEquals(Grade.A_PLUS, Grade.fromMarks(90));
        assertEquals(Grade.A, Grade.fromMarks(89.99));
        assertEquals(Grade.A, Grade.fromMarks(80));
        assertEquals(Grade.B, Grade.fromMarks(70));
        assertEquals(Grade.C, Grade.fromMarks(60));
        assertEquals(Grade.D, Grade.fromMarks(50));
        assertEquals(Grade.F, Grade.fromMarks(49.99));
        assertEquals(Grade.F, Grade.fromMarks(0));

        assertThrows(
                IllegalArgumentException.class,
                () -> Grade.fromMarks(-1)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> Grade.fromMarks(101)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> Grade.fromMarks(Double.NaN)
        );
    }
}
