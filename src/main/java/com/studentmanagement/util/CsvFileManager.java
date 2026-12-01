package com.studentmanagement.util;

import com.studentmanagement.model.Course;
import com.studentmanagement.model.Enrollment;
import com.studentmanagement.model.FeeAccount;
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

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CsvFileManager {

    private static final String HEADER =
            "record_type,id,value1,value2,value3,value4";

    private final Path filePath;

    public CsvFileManager(Path filePath) {
        this.filePath = filePath.toAbsolutePath().normalize();
    }

    public record Data(
            StudentService students,
            CourseService courses,
            EnrollmentService enrollments,
            FeeService fees
    ) {
    }

    public Data load() throws IOException {

        StudentRepository studentRepository = new StudentRepository();
        CourseRepository courseRepository = new CourseRepository();
        EnrollmentRepository enrollmentRepository = new EnrollmentRepository();
        FeeRepository feeRepository = new FeeRepository();

        StudentService students = new StudentService(
                studentRepository,
                enrollmentRepository,
                feeRepository
        );

        CourseService courses = new CourseService(
                courseRepository,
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

        FeeService fees = new FeeService(
                feeRepository,
                students,
                reports
        );

        Data data = new Data(students, courses, enrollments, fees);

        if (Files.notExists(filePath)) {
            return data;
        }

        List<List<String>> rows = readRows();

        Map<String, String> courseNames = new LinkedHashMap<>();
        Map<String, List<String>> courseSubjects = new LinkedHashMap<>();
        Map<String, LocalDate> admissionDates = new LinkedHashMap<>();
        Map<String, FeeAccount> feeAccounts = new LinkedHashMap<>();

        try {

            for (List<String> row : rows) {

                switch (row.get(0)) {

                    case "STUDENT" -> students.addStudent(
                            row.get(1),
                            row.get(2),
                            row.get(3),
                            row.get(4),
                            Integer.parseInt(row.get(5))
                    );

                    case "COURSE" -> {

                        String code = InputValidator.normalizeId(
                                row.get(1), "Course code"
                        );

                        if (courseNames.putIfAbsent(code, row.get(2)) != null) {
                            throw new IllegalArgumentException(
                                    "Duplicate course: " + code
                            );
                        }
                    }

                    case "SUBJECT" -> {

                        String code = InputValidator.normalizeId(
                                row.get(1), "Course code"
                        );

                        courseSubjects
                                .computeIfAbsent(code, key -> new ArrayList<>())
                                .add(row.get(2));
                    }

                    case "ADMISSION" -> {

                        String studentId = InputValidator.normalizeId(
                                row.get(1), "Student ID"
                        );

                        LocalDate admissionDate =
                                InputValidator.parseAdmissionDate(row.get(2));

                        if (admissionDates.putIfAbsent(studentId, admissionDate) != null) {
                            throw new IllegalArgumentException(
                                    "Duplicate admission date for " + studentId
                            );
                        }
                    }

                    case "FEE" -> {

                        String studentId = InputValidator.normalizeId(
                                row.get(1), "Student ID"
                        );

                        BigDecimal assigned = new BigDecimal(row.get(2));
                        BigDecimal paid = new BigDecimal(row.get(3));

                        FeeAccount account = new FeeAccount(studentId, assigned, paid);

                        if (feeAccounts.putIfAbsent(studentId, account) != null) {
                            throw new IllegalArgumentException(
                                    "Duplicate fee account for " + studentId
                            );
                        }
                    }

                    case "ENROLLMENT", "MARK" -> {
                    }

                    default -> throw new IllegalArgumentException(
                            "Unknown record type: " + row.get(0)
                    );
                }
            }

            for (String code : courseSubjects.keySet()) {

                if (!courseNames.containsKey(code)) {
                    throw new IllegalArgumentException(
                            "Subject references unknown course: " + code
                    );
                }
            }

            for (Map.Entry<String, String> entry : courseNames.entrySet()) {

                courses.addCourse(
                        entry.getKey(),
                        entry.getValue(),
                        courseSubjects.getOrDefault(entry.getKey(), List.of())
                );
            }

            for (Map.Entry<String, LocalDate> entry : admissionDates.entrySet()) {
                students.updateAdmissionDate(entry.getKey(), entry.getValue());
            }

            for (FeeAccount account : feeAccounts.values()) {
                students.getStudent(account.getStudentId());
                fees.restoreAccount(account);
            }

            for (List<String> row : rows) {

                if (row.get(0).equals("ENROLLMENT")) {
                    enrollments.enrollStudent(row.get(1), row.get(2));
                }
            }

            for (List<String> row : rows) {

                if (row.get(0).equals("MARK")) {

                    Enrollment enrollment = enrollments.getEnrollment(
                            row.get(1),
                            row.get(2)
                    );

                    String subject = InputValidator.requireText(
                            row.get(3), "Subject"
                    );

                    for (String existing : enrollment.getMarks().keySet()) {

                        if (existing.equalsIgnoreCase(subject)) {
                            throw new IllegalArgumentException(
                                    "Duplicate mark for " + subject
                            );
                        }
                    }

                    enrollments.recordMark(
                            row.get(1),
                            row.get(2),
                            subject,
                            Integer.parseInt(row.get(4))
                    );
                }
            }

        } catch (RuntimeException e) {

            throw new IOException(
                    "Invalid academic records: " + e.getMessage(),
                    e
            );
        }

        return data;
    }

    public void save(Data data) throws IOException {

        Path parent = filePath.getParent();

        Files.createDirectories(parent);

        Path temporaryFile = Files.createTempFile(
                parent,
                "academic-records-",
                ".tmp"
        );

        try {

            try (BufferedWriter writer = Files.newBufferedWriter(
                    temporaryFile,
                    StandardCharsets.UTF_8
            )) {

                writer.write(HEADER);
                writer.newLine();

                for (Student student : data.students().getAllStudents()) {

                    writeRow(
                            writer,
                            "STUDENT",
                            student.getId(),
                            student.getName(),
                            student.getEmail(),
                            student.getDepartment(),
                            Integer.toString(student.getYear())
                    );

                    student.getAdmissionDate().ifPresent(date -> {
                        try {
                            writeRow(
                                    writer,
                                    "ADMISSION",
                                    student.getId(),
                                    date.toString()
                            );
                        } catch (IOException e) {
                            throw new IllegalStateException(e);
                        }
                    });
                }

                for (FeeAccount account : data.fees().getAllAccounts()) {

                    writeRow(
                            writer,
                            "FEE",
                            account.getStudentId(),
                            account.getTotalAssigned().toPlainString(),
                            account.getAmountPaid().toPlainString()
                    );
                }

                for (Course course : data.courses().getAllCourses()) {

                    writeRow(
                            writer,
                            "COURSE",
                            course.getCode(),
                            course.getName()
                    );

                    for (String subject : course.getSubjects()) {

                        writeRow(
                                writer,
                                "SUBJECT",
                                course.getCode(),
                                subject
                        );
                    }
                }

                for (Enrollment enrollment :
                        data.enrollments().getAllEnrollments()) {

                    writeRow(
                            writer,
                            "ENROLLMENT",
                            enrollment.getStudentId(),
                            enrollment.getCourseCode()
                    );

                    for (Map.Entry<String, Integer> entry :
                            enrollment.getMarks().entrySet()) {

                        writeRow(
                                writer,
                                "MARK",
                                enrollment.getStudentId(),
                                enrollment.getCourseCode(),
                                entry.getKey(),
                                entry.getValue().toString()
                        );
                    }
                }
            }

            try {

                Files.move(
                        temporaryFile,
                        filePath,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                );

            } catch (AtomicMoveNotSupportedException e) {

                Files.move(
                        temporaryFile,
                        filePath,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

        } catch (IllegalStateException e) {

            if (e.getCause() instanceof IOException ioException) {
                throw ioException;
            }

            throw e;

        } finally {
            Files.deleteIfExists(temporaryFile);
        }
    }

    private List<List<String>> readRows() throws IOException {

        List<List<String>> rows = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(
                filePath,
                StandardCharsets.UTF_8
        )) {

            String header = reader.readLine();

            if (!HEADER.equals(header)) {
                throw new IOException("Invalid CSV file header.");
            }

            String line;
            int lineNumber = 1;

            while ((line = reader.readLine()) != null) {

                lineNumber++;

                if (line.isBlank()) {
                    continue;
                }

                try {

                    List<String> fields = parseRow(line);

                    if (fields.size() != 6) {
                        throw new IllegalArgumentException(
                                "Expected six CSV fields."
                        );
                    }

                    rows.add(fields);

                } catch (IllegalArgumentException e) {

                    throw new IOException(
                            "Invalid CSV at line " + lineNumber
                                    + ": " + e.getMessage(),
                            e
                    );
                }
            }
        }

        return rows;
    }

    private static void writeRow(
            BufferedWriter writer,
            String... fields
    ) throws IOException {

        List<String> values = new ArrayList<>();

        for (int i = 0; i < 6; i++) {

            String value = i < fields.length ? fields[i] : "";

            values.add(escapeField(value));
        }

        writer.write(String.join(",", values));
        writer.newLine();
    }

    private static String escapeField(String value) {

        if (value.contains("\r") || value.contains("\n")) {
            throw new IllegalArgumentException(
                    "CSV fields must be single-line values."
            );
        }

        if (value.contains(",") || value.contains("\"")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }

        return value;
    }

    private static List<String> parseRow(String line) {

        List<String> fields = new ArrayList<>();

        int position = 0;

        while (true) {

            StringBuilder field = new StringBuilder();

            if (position < line.length()
                    && line.charAt(position) == '"') {

                position++;
                boolean closed = false;

                while (position < line.length()) {

                    char current = line.charAt(position++);

                    if (current == '"') {

                        if (position < line.length()
                                && line.charAt(position) == '"') {

                            field.append('"');
                            position++;

                        } else {
                            closed = true;
                            break;
                        }

                    } else {
                        field.append(current);
                    }
                }

                if (!closed) {
                    throw new IllegalArgumentException(
                            "Unclosed quoted field."
                    );
                }

            } else {

                while (position < line.length()
                        && line.charAt(position) != ',') {

                    char current = line.charAt(position++);

                    if (current == '"') {
                        throw new IllegalArgumentException(
                                "Unexpected quotation mark."
                        );
                    }

                    field.append(current);
                }
            }

            fields.add(field.toString());

            if (position == line.length()) {
                break;
            }

            if (line.charAt(position) != ',') {
                throw new IllegalArgumentException(
                        "Expected a field separator."
                );
            }

            position++;
        }

        return fields;
    }
}
