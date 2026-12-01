package com.studentmanagement;

import com.studentmanagement.model.Grade;
import com.studentmanagement.util.CsvFileManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvFileManagerTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void shouldReturnEmptyDataWhenFileDoesNotExist()
            throws IOException {

        CsvFileManager manager = new CsvFileManager(
                temporaryDirectory.resolve("records.csv")
        );

        CsvFileManager.Data data = manager.load();

        assertEquals(0, data.students().getStudentCount());
        assertEquals(0, data.courses().getCourseCount());
        assertEquals(0, data.enrollments().getEnrollmentCount());
    }

    @Test
    void shouldSaveAndRestoreAcademicRecords()
            throws IOException {

        Path file = temporaryDirectory.resolve("records.csv");

        CsvFileManager manager = new CsvFileManager(file);

        CsvFileManager.Data original = manager.load();

        original.students().addStudent(
                "ST001", "Arun Kumar",
                "arun@example.com", "CSE", 3
        );

        original.courses().addCourse(
                "CSE101",
                "Computer Science",
                List.of("Java", "Database")
        );

        original.enrollments().enrollStudent(
                "ST001", "CSE101"
        );

        original.enrollments().recordMark(
                "ST001", "CSE101", "Java", 90
        );

        original.enrollments().recordMark(
                "ST001", "CSE101", "Database", 80
        );

        manager.save(original);

        assertTrue(Files.exists(file));

        CsvFileManager.Data restored = manager.load();

        assertEquals(1, restored.students().getStudentCount());
        assertEquals(1, restored.courses().getCourseCount());
        assertEquals(1, restored.enrollments().getEnrollmentCount());

        assertEquals(
                "Arun Kumar",
                restored.students().getStudent("ST001").getName()
        );

        assertEquals(
                Grade.A,
                restored.enrollments().getFinalGrade(
                        "ST001", "CSE101"
                ).orElseThrow()
        );

        assertEquals(
                90,
                restored.enrollments().getEnrollment(
                        "ST001", "CSE101"
                ).getMarks().get("Java").intValue()
        );
    }

    @Test
    void shouldPreserveCommasAndQuotationMarks()
            throws IOException {

        CsvFileManager manager = new CsvFileManager(
                temporaryDirectory.resolve("quoted-records.csv")
        );

        CsvFileManager.Data data = manager.load();

        String name = "Arun \"AK\" Kumar, Jr.";

        data.students().addStudent(
                "ST001",
                name,
                "arun@example.com",
                "CSE",
                3
        );

        data.courses().addCourse(
                "CSE101",
                "Programming, Fundamentals",
                List.of("Java", "SQL \"Basics\"")
        );

        manager.save(data);

        CsvFileManager.Data restored = manager.load();

        assertEquals(
                name,
                restored.students().getStudent("ST001").getName()
        );

        assertEquals(
                "Programming, Fundamentals",
                restored.courses().getCourse("CSE101").getName()
        );

        assertEquals(
                List.of("Java", "SQL \"Basics\""),
                restored.courses().getCourse("CSE101").getSubjects()
        );
    }

    @Test
    void shouldReplacePreviouslySavedRecords()
            throws IOException {

        CsvFileManager manager = new CsvFileManager(
                temporaryDirectory.resolve("records.csv")
        );

        CsvFileManager.Data data = manager.load();

        data.students().addStudent(
                "ST001", "Arun",
                "arun@example.com", "CSE", 3
        );

        manager.save(data);

        data.students().deleteStudent("ST001");

        manager.save(data);

        assertEquals(
                0,
                manager.load().students().getStudentCount()
        );
    }

    @Test
    void shouldRejectCorruptedCsvFile()
            throws IOException {

        Path file = temporaryDirectory.resolve("invalid.csv");

        Files.writeString(
                file,
                "invalid,csv,header\n"
        );

        CsvFileManager manager = new CsvFileManager(file);

        assertThrows(IOException.class, manager::load);

        assertEquals(
                "invalid,csv,header\n",
                Files.readString(file)
        );
    }

    @Test
    void shouldRejectOrphanEnrollment()
            throws IOException {

        Path file = temporaryDirectory.resolve("orphan.csv");

        Files.writeString(
                file,
                "record_type,id,value1,value2,value3,value4\n"
                        + "ENROLLMENT,ST999,CSE101,,,\n"
        );

        CsvFileManager manager = new CsvFileManager(file);

        assertThrows(IOException.class, manager::load);
    }

    @Test
    void shouldRejectDuplicateMarks()
            throws IOException {

        Path file = temporaryDirectory.resolve("duplicates.csv");

        Files.writeString(
                file,
                """
                record_type,id,value1,value2,value3,value4
                STUDENT,ST001,Arun,arun@example.com,CSE,3
                COURSE,CSE101,Computer Science,,,
                SUBJECT,CSE101,Java,,,
                ENROLLMENT,ST001,CSE101,,,
                MARK,ST001,CSE101,Java,90,
                MARK,ST001,CSE101,Java,80,
                """
        );

        CsvFileManager manager = new CsvFileManager(file);

        assertThrows(IOException.class, manager::load);
    }
}
