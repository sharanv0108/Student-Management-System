package com.studentmanagement;

import com.studentmanagement.exception.DuplicateRecordException;
import com.studentmanagement.exception.RecordNotFoundException;
import com.studentmanagement.exception.ValidationException;
import com.studentmanagement.model.Student;
import com.studentmanagement.repository.StudentRepository;
import com.studentmanagement.repository.EnrollmentRepository;
import com.studentmanagement.service.StudentService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StudentServiceTest {

    private StudentService students;

    @BeforeEach
    void setUp() {
        students = new StudentService(
                new StudentRepository(),
                new EnrollmentRepository()
        );
    }

    @Test
    void shouldRegisterStudent() {

        Student student = students.addStudent(
                "st001",
                "Arun Kumar",
                "arun@example.com",
                "cse",
                3
        );

        assertEquals("ST001", student.getId());
        assertEquals("CSE", student.getDepartment());
        assertEquals(1, students.getStudentCount());
        assertEquals("Arun Kumar", student.getName());
    }

    @Test
    void shouldRejectDuplicateStudentId() {

        students.addStudent(
                "ST001", "Arun",
                "arun@example.com", "CSE", 3
        );

        assertThrows(
                DuplicateRecordException.class,
                () -> students.addStudent(
                        "st001", "Priya",
                        "priya@example.com", "IT", 2
                )
        );
    }

    @Test
    void shouldRejectDuplicateEmail() {

        students.addStudent(
                "ST001", "Arun",
                "arun@example.com", "CSE", 3
        );

        assertThrows(
                DuplicateRecordException.class,
                () -> students.addStudent(
                        "ST002", "Priya",
                        "ARUN@example.com", "IT", 2
                )
        );
    }

    @Test
    void shouldRejectInvalidStudentDetails() {

        assertThrows(
                ValidationException.class,
                () -> students.addStudent(
                        "ST001", "Arun",
                        "invalid-email", "CSE", 3
                )
        );

        assertThrows(
                ValidationException.class,
                () -> students.addStudent(
                        "ST002", "Priya",
                        "priya@example.com", "IT", 5
                )
        );

        assertEquals(0, students.getStudentCount());
    }

    @Test
    void shouldUpdateAndDeleteStudent() {

        students.addStudent(
                "ST001", "Arun",
                "arun@example.com", "CSE", 2
        );

        students.updateStudent(
                "ST001", "Arun Kumar",
                "arun@example.com", "CSE", 3
        );

        Student updated = students.getStudent("st001");

        assertEquals("Arun Kumar", updated.getName());
        assertEquals(3, updated.getYear());

        students.deleteStudent("ST001");

        assertEquals(0, students.getStudentCount());

        assertThrows(
                RecordNotFoundException.class,
                () -> students.getStudent("ST001")
        );
    }

    @Test
    void shouldSearchFilterAndSortStudents() {

        students.addStudent(
                "ST003", "Ravi",
                "ravi@example.com", "ECE", 2
        );

        students.addStudent(
                "ST001", "Arun",
                "arun@example.com", "CSE", 3
        );

        students.addStudent(
                "ST002", "Priya",
                "priya@example.com", "CSE", 2
        );

        assertEquals(2, students.filterByDepartment("cse").size());
        assertEquals(2, students.filterByYear(2).size());
        assertEquals(1, students.searchStudents("ARUN").size());

        List<Student> sorted = students.sortByName();

        assertEquals("Arun", sorted.get(0).getName());
        assertEquals("Priya", sorted.get(1).getName());
        assertEquals("Ravi", sorted.get(2).getName());
    }
}
