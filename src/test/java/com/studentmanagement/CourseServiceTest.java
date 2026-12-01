package com.studentmanagement;

import com.studentmanagement.exception.DuplicateRecordException;
import com.studentmanagement.exception.RecordNotFoundException;
import com.studentmanagement.exception.ValidationException;
import com.studentmanagement.model.Course;
import com.studentmanagement.model.Enrollment;
import com.studentmanagement.repository.CourseRepository;
import com.studentmanagement.repository.EnrollmentRepository;
import com.studentmanagement.service.CourseService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CourseServiceTest {

    private CourseService courses;
    private EnrollmentRepository enrollmentRepository;

    @BeforeEach
    void setUp() {

        enrollmentRepository = new EnrollmentRepository();

        courses = new CourseService(
                new CourseRepository(),
                enrollmentRepository
        );
    }

    @Test
    void shouldCreateCourseWithSubjects() {

        Course course = courses.addCourse(
                "cse101",
                "Computer Science",
                List.of("Java", "Database", "Networks")
        );

        assertEquals("CSE101", course.getCode());
        assertEquals(3, course.getSubjectCount());
        assertEquals(1, courses.getCourseCount());
    }

    @Test
    void shouldRejectDuplicateCourse() {

        courses.addCourse(
                "CSE101",
                "Computer Science",
                List.of("Java")
        );

        assertThrows(
                DuplicateRecordException.class,
                () -> courses.addCourse(
                        "cse101",
                        "Programming",
                        List.of("Python")
                )
        );
    }

    @Test
    void shouldRejectInvalidSubjects() {

        assertThrows(
                IllegalArgumentException.class,
                () -> courses.addCourse(
                        "CSE101",
                        "Computer Science",
                        List.of("Java", "java")
                )
        );

        assertThrows(
                ValidationException.class,
                () -> courses.addCourse(
                        "CSE102",
                        "Programming",
                        List.of()
                )
        );
    }

    @Test
    void shouldUpdateSearchAndDeleteCourse() {

        courses.addCourse(
                "CSE101",
                "Computer Science",
                List.of("Java")
        );

        courses.updateCourse(
                "CSE101",
                "Software Development",
                List.of("Java", "SQL")
        );

        assertEquals(
                "Software Development",
                courses.getCourse("CSE101").getName()
        );

        assertEquals(1, courses.searchCourses("sql").size());

        courses.deleteCourse("CSE101");

        assertEquals(0, courses.getCourseCount());

        assertThrows(
                RecordNotFoundException.class,
                () -> courses.getCourse("CSE101")
        );
    }

    @Test
    void shouldProtectCoursesWithEnrollments() {

        courses.addCourse(
                "CSE101",
                "Computer Science",
                List.of("Java")
        );

        enrollmentRepository.add(
                new Enrollment("ST001", "CSE101")
        );

        assertThrows(
                ValidationException.class,
                () -> courses.deleteCourse("CSE101")
        );

        assertThrows(
                ValidationException.class,
                () -> courses.updateCourse(
                        "CSE101",
                        "Computer Science",
                        List.of("Python")
                )
        );

        courses.updateCourse(
                "CSE101",
                "Software Engineering",
                List.of("Java")
        );

        assertEquals(
                "Software Engineering",
                courses.getCourse("CSE101").getName()
        );
    }
}
