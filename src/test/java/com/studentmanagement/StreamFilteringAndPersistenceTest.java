package com.studentmanagement;

import com.studentmanagement.model.Student;
import com.studentmanagement.util.CsvFileManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StreamFilteringAndPersistenceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void shouldFilterStudentsUsingStreamPredicates() throws Exception {

        CsvFileManager manager = new CsvFileManager(
                temporaryDirectory.resolve("filter.csv")
        );

        CsvFileManager.Data data = manager.load();

        data.students().addStudent(
                "ST001", "Arun", "arun@example.com", "CSE", 3,
                LocalDate.of(2023, 6, 1)
        );

        data.students().addStudent(
                "ST002", "Priya", "priya@example.com", "IT", 2,
                LocalDate.of(2024, 7, 1)
        );

        data.students().addStudent(
                "ST003", "Ravi", "ravi@example.com", "CSE", 2
        );

        List<Student> cseYearTwo = data.students().filterStudents(
                student -> student.getDepartment().equals("CSE")
                        && student.getYear() == 2
        );

        assertEquals(1, cseYearTwo.size());
        assertEquals("ST003", cseYearTwo.get(0).getId());
        assertEquals(1, data.students().filterByAdmissionYear(2023).size());
    }

    @Test
    void shouldPersistAdmissionAndFeeFieldsAndRemainBackwardCompatible()
            throws Exception {

        Path legacyFile = temporaryDirectory.resolve("legacy.csv");

        Files.writeString(
                legacyFile,
                """
                record_type,id,value1,value2,value3,value4
                STUDENT,ST001,Arun Kumar,arun@example.com,CSE,3
                COURSE,CSE101,Computer Science,,,
                SUBJECT,CSE101,Java,,,
                SUBJECT,CSE101,Database,,,
                ENROLLMENT,ST001,CSE101,,,
                MARK,ST001,CSE101,Java,90,
                MARK,ST001,CSE101,Database,80,
                """
        );

        CsvFileManager manager = new CsvFileManager(legacyFile);
        CsvFileManager.Data loaded = manager.load();

        assertTrue(
                loaded.students().getStudent("ST001").getAdmissionDate().isEmpty()
        );

        assertTrue(loaded.fees().findAccount("ST001").isEmpty());

        loaded.students().updateAdmissionDate(
                "ST001",
                LocalDate.of(2022, 8, 15)
        );

        loaded.fees().assignFees("ST001", new BigDecimal("12000.00"));
        loaded.fees().recordPayment("ST001", new BigDecimal("3000.00"));

        manager.save(loaded);

        String saved = Files.readString(legacyFile);

        assertTrue(saved.contains("ADMISSION,ST001,2022-08-15"));
        assertTrue(saved.contains("FEE,ST001,12000.00,3000.00"));

        CsvFileManager.Data restored = manager.load();

        assertEquals(
                LocalDate.of(2022, 8, 15),
                restored.students().getStudent("ST001")
                        .getAdmissionDate()
                        .orElseThrow()
        );

        assertEquals(
                new BigDecimal("9000.00"),
                restored.fees().getAccount("ST001").getOutstandingBalance()
        );

        assertEquals(
                90,
                restored.enrollments().getEnrollment("ST001", "CSE101")
                        .getMarks()
                        .get("Java")
                        .intValue()
        );
    }

    @Test
    void shouldRejectInvalidAdmissionRecordsWithoutDestroyingFile()
            throws Exception {

        Path file = temporaryDirectory.resolve("invalid-admission.csv");

        Files.writeString(
                file,
                """
                record_type,id,value1,value2,value3,value4
                STUDENT,ST001,Arun,arun@example.com,CSE,3
                ADMISSION,ST001,not-a-date,,,
                """
        );

        CsvFileManager manager = new CsvFileManager(file);

        assertThrows(Exception.class, manager::load);

        assertTrue(Files.readString(file).contains("ADMISSION,ST001,not-a-date"));
    }
}
