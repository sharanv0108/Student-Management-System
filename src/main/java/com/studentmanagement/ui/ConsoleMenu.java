package com.studentmanagement.ui;

import com.studentmanagement.exception.DuplicateRecordException;
import com.studentmanagement.exception.RecordNotFoundException;
import com.studentmanagement.exception.ValidationException;
import com.studentmanagement.model.Course;
import com.studentmanagement.model.Enrollment;
import com.studentmanagement.model.FeeAccount;
import com.studentmanagement.model.Grade;
import com.studentmanagement.model.ScholarshipPolicy;
import com.studentmanagement.model.Student;
import com.studentmanagement.model.analytics.AnalyticsRecords.AdmissionStatistics;
import com.studentmanagement.model.analytics.AnalyticsRecords.AtRiskStudent;
import com.studentmanagement.model.analytics.AnalyticsRecords.DepartmentFeeSummary;
import com.studentmanagement.model.analytics.AnalyticsRecords.DepartmentPerformance;
import com.studentmanagement.model.analytics.AnalyticsRecords.FilteredAnalytics;
import com.studentmanagement.model.analytics.AnalyticsRecords.GradeDistribution;
import com.studentmanagement.model.analytics.AnalyticsRecords.MeritEntry;
import com.studentmanagement.model.analytics.AnalyticsRecords.SubjectPerformance;
import com.studentmanagement.model.analytics.AnalyticsRecords.TenureInfo;
import com.studentmanagement.model.analytics.AnalyticsRecords.TopPerformer;
import com.studentmanagement.service.AcademicAnalyticsService;
import com.studentmanagement.service.ConcurrentReportService;
import com.studentmanagement.service.CourseService;
import com.studentmanagement.service.EnrollmentService;
import com.studentmanagement.service.FeeService;
import com.studentmanagement.service.ReportExportService;
import com.studentmanagement.service.ReportService;
import com.studentmanagement.service.StudentService;
import com.studentmanagement.util.CsvFileManager;
import com.studentmanagement.util.InputValidator;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Scanner;
import java.util.function.IntConsumer;

public class ConsoleMenu {

    private final Scanner scanner;
    private final CsvFileManager fileManager;
    private final CsvFileManager.Data data;

    private final StudentService students;
    private final CourseService courses;
    private final EnrollmentService enrollments;
    private final FeeService fees;
    private final ReportService reports;
    private final AcademicAnalyticsService analytics;
    private final ConcurrentReportService concurrentReports;
    private final ReportExportService exportService;

    public ConsoleMenu(
            Scanner scanner,
            CsvFileManager fileManager,
            CsvFileManager.Data data
    ) {
        this(scanner, fileManager, data, Path.of("reports"));
    }

    public ConsoleMenu(
            Scanner scanner,
            CsvFileManager fileManager,
            CsvFileManager.Data data,
            Path reportsDirectory
    ) {
        this.scanner = scanner;
        this.fileManager = fileManager;
        this.data = data;

        this.students = data.students();
        this.courses = data.courses();
        this.enrollments = data.enrollments();
        this.fees = data.fees();

        this.reports = new ReportService(
                students, courses, enrollments
        );

        this.analytics = new AcademicAnalyticsService(
                students, courses, enrollments, reports
        );

        this.concurrentReports = new ConcurrentReportService(analytics);

        this.exportService = new ReportExportService(
                reportsDirectory,
                reports,
                analytics,
                fees
        );
    }

    public boolean run() {

        try {

            while (true) {

                heading("STUDENT MANAGEMENT AND ACADEMIC ANALYTICS");

                System.out.printf(
                        "Students: %d | Courses: %d | Enrollments: %d%n",
                        students.getStudentCount(),
                        courses.getCourseCount(),
                        enrollments.getEnrollmentCount()
                );

                printOptions(
                        "Student Management",
                        "Course Management",
                        "Enrollment Management",
                        "Marks and Grades",
                        "Performance Reports",
                        "Advanced Search and Filter",
                        "Academic Analytics",
                        "Admission and Tenure Management",
                        "Fees and Scholarship Management",
                        "Concurrent Report Generation",
                        "Export Academic Reports",
                        "Save Data",
                        "Exit"
                );

                int choice = readInt("Enter your choice: ", 1, 13);

                try {

                    switch (choice) {

                        case 1 -> studentMenu();
                        case 2 -> courseMenu();
                        case 3 -> enrollmentMenu();
                        case 4 -> marksMenu();
                        case 5 -> reportMenu();
                        case 6 -> searchMenu();
                        case 7 -> analyticsMenu();
                        case 8 -> admissionMenu();
                        case 9 -> feeMenu();
                        case 10 -> concurrentReportMenu();
                        case 11 -> exportMenu();
                        case 12 -> save();

                        case 13 -> {
                            save();
                            System.out.println("Application closed.");
                            return true;
                        }
                    }

                } catch (IOException e) {

                    System.out.println(
                            "Unable to complete file operation: " + e.getMessage()
                    );

                } catch (IllegalArgumentException
                         | DuplicateRecordException
                         | RecordNotFoundException e) {

                    showError(e);
                }
            }

        } catch (EndOfInput e) {

            try {
                save();
                return true;
            } catch (IOException error) {
                System.err.println(
                        "Unable to save data: " + error.getMessage()
                );
                return false;
            }
        }
    }

    private void studentMenu() {

        submenu(
                "STUDENT MANAGEMENT",
                new String[]{
                        "Register Student",
                        "View Student",
                        "List All Students",
                        "Update Student",
                        "Delete Student"
                },
                choice -> {

                    switch (choice) {
                        case 1 -> addStudent();
                        case 2 -> showStudent(
                                students.getStudent(
                                        readText("Student ID: ")
                                )
                        );
                        case 3 -> printStudents(
                                students.getAllStudents()
                        );
                        case 4 -> updateStudent();
                        case 5 -> deleteStudent();
                    }
                }
        );
    }

    private void addStudent() {

        String id = readText("Student ID: ");
        String name = readText("Name: ");
        String email = readText("Email: ");
        String department = readText("Department: ");
        int year = readInt("Academic year (1-4): ", 1, 4);

        Student student;

        if (confirm("Record an admission date now?")) {
            LocalDate admissionDate = readAdmissionDate();
            student = students.addStudent(
                    id, name, email, department, year, admissionDate
            );
        } else {
            student = students.addStudent(
                    id, name, email, department, year
            );
        }

        System.out.println(
                "Student registered: " + student.getId()
        );
    }

    private void updateStudent() {

        Student existing = students.getStudent(
                readText("Student ID: ")
        );

        System.out.println("Press Enter to keep an existing value.");

        String name = readOrDefault(
                "Name", existing.getName()
        );

        String email = readOrDefault(
                "Email", existing.getEmail()
        );

        String department = readOrDefault(
                "Department", existing.getDepartment()
        );

        int year = Integer.parseInt(
                readOrDefault(
                        "Academic year",
                        Integer.toString(existing.getYear())
                )
        );

        students.updateStudent(
                existing.getId(),
                name,
                email,
                department,
                year
        );

        System.out.println("Student updated successfully.");
    }

    private void deleteStudent() {

        Student student = students.getStudent(
                readText("Student ID: ")
        );

        if (confirm("Delete " + student.getName() + "?")) {

            students.deleteStudent(student.getId());

            System.out.println("Student deleted.");
        }
    }

    private void showStudent(Student student) {

        heading("STUDENT DETAILS");

        System.out.println("ID         : " + student.getId());
        System.out.println("Name       : " + student.getName());
        System.out.println("Email      : " + student.getEmail());
        System.out.println("Department : " + student.getDepartment());
        System.out.println("Year       : " + student.getYear());
        System.out.println("Role       : " + student.getRole());
        System.out.println(
                "Admission  : "
                        + student.getAdmissionDate()
                        .map(StudentService.ADMISSION_DATE_FORMAT::format)
                        .orElse("Unknown")
        );

        System.out.println(
                "Enrollments: "
                        + enrollments.getStudentEnrollments(
                                student.getId()
                        ).size()
        );
    }

    private void printStudents(List<Student> records) {

        if (records.isEmpty()) {
            System.out.println("No students found.");
            return;
        }

        System.out.printf(
                "%-12s %-25s %-30s %-10s %s%n",
                "ID", "NAME", "EMAIL", "DEPT", "YEAR"
        );

        separator(90);

        records.forEach(System.out::println);

        System.out.println("Total students: " + records.size());
    }

    private void courseMenu() {

        submenu(
                "COURSE MANAGEMENT",
                new String[]{
                        "Add Course",
                        "View Course",
                        "List All Courses",
                        "Update Course",
                        "Delete Course"
                },
                choice -> {

                    switch (choice) {
                        case 1 -> addCourse();

                        case 2 -> showCourse(
                                courses.getCourse(
                                        readText("Course code: ")
                                )
                        );

                        case 3 -> printCourses(
                                courses.getAllCourses()
                        );

                        case 4 -> updateCourse();
                        case 5 -> deleteCourse();
                    }
                }
        );
    }

    private void addCourse() {

        String code = readText("Course code: ");
        String name = readText("Course name: ");

        Course course = courses.addCourse(
                code, name, readSubjects()
        );

        System.out.println(
                "Course created: " + course.getCode()
        );
    }

    private void updateCourse() {

        Course existing = courses.getCourse(
                readText("Course code: ")
        );

        String name = readOrDefault(
                "Course name", existing.getName()
        );

        List<String> subjects = existing.getSubjects();

        if (confirm("Replace the existing subjects?")) {
            subjects = readSubjects();
        }

        courses.updateCourse(
                existing.getCode(), name, subjects
        );

        System.out.println("Course updated successfully.");
    }

    private void deleteCourse() {

        Course course = courses.getCourse(
                readText("Course code: ")
        );

        if (confirm("Delete " + course.getName() + "?")) {

            courses.deleteCourse(course.getCode());

            System.out.println("Course deleted.");
        }
    }

    private List<String> readSubjects() {

        int count = readInt("Number of subjects: ", 1, 100);

        List<String> subjects = new ArrayList<>();

        for (int i = 1; i <= count; i++) {

            subjects.add(
                    readText("Subject " + i + ": ")
            );
        }

        return subjects;
    }

    private void showCourse(Course course) {

        heading("COURSE DETAILS");

        System.out.println("Code    : " + course.getCode());
        System.out.println("Name    : " + course.getName());
        System.out.println("Subjects: " + course.getSubjectCount());

        int number = 1;

        for (String subject : course.getSubjects()) {
            System.out.println("  " + number++ + ". " + subject);
        }

        System.out.println(
                "Enrolled students: "
                        + enrollments.getCourseEnrollments(
                                course.getCode()
                        ).size()
        );
    }

    private void printCourses(List<Course> records) {

        if (records.isEmpty()) {
            System.out.println("No courses found.");
            return;
        }

        System.out.printf(
                "%-12s %-30s %s%n",
                "CODE", "COURSE NAME", "SUBJECTS"
        );

        separator(80);

        records.forEach(System.out::println);

        System.out.println("Total courses: " + records.size());
    }

    private void enrollmentMenu() {

        submenu(
                "ENROLLMENT MANAGEMENT",
                new String[]{
                        "Enroll Student",
                        "Remove Enrollment",
                        "List All Enrollments",
                        "View Student Enrollments",
                        "View Course Enrollments"
                },
                choice -> {

                    switch (choice) {

                        case 1 -> {

                            String studentId =
                                    readText("Student ID: ");

                            String courseCode =
                                    readText("Course code: ");

                            enrollments.enrollStudent(
                                    studentId, courseCode
                            );

                            System.out.println(
                                    "Enrollment successful."
                            );
                        }

                        case 2 -> {

                            String studentId =
                                    readText("Student ID: ");

                            String courseCode =
                                    readText("Course code: ");

                            enrollments.getEnrollment(
                                    studentId, courseCode
                            );

                            if (confirm(
                                    "Remove enrollment and its marks?"
                            )) {

                                enrollments.removeEnrollment(
                                        studentId, courseCode
                                );

                                System.out.println(
                                        "Enrollment removed."
                                );
                            }
                        }

                        case 3 -> printEnrollments(
                                enrollments.getAllEnrollments()
                        );

                        case 4 -> printEnrollments(
                                enrollments.getStudentEnrollments(
                                        readText("Student ID: ")
                                )
                        );

                        case 5 -> printEnrollments(
                                enrollments.getCourseEnrollments(
                                        readText("Course code: ")
                                )
                        );
                    }
                }
        );
    }

    private void printEnrollments(List<Enrollment> records) {

        if (records.isEmpty()) {
            System.out.println("No enrollments found.");
            return;
        }

        System.out.printf(
                "%-12s %-12s %-12s %s%n",
                "STUDENT ID", "COURSE CODE", "GRADED", "STATUS"
        );

        separator(60);

        for (Enrollment enrollment : records) {

            Course course = courses.getCourse(
                    enrollment.getCourseCode()
            );

            System.out.printf(
                    "%-12s %-12s %-12s %s%n",
                    enrollment.getStudentId(),
                    enrollment.getCourseCode(),
                    enrollment.getRecordedSubjectCount()
                            + "/" + course.getSubjectCount(),
                    enrollments.isFullyGraded(enrollment)
                            ? "Completed" : "Pending"
            );
        }

        System.out.println(
                "Total enrollments: " + records.size()
        );
    }

    private void marksMenu() {

        submenu(
                "MARKS AND GRADES",
                new String[]{
                        "Record or Update Subject Mark",
                        "Record All Subject Marks",
                        "Remove Subject Mark",
                        "View Marks and Final Grade"
                },
                choice -> {

                    switch (choice) {
                        case 1 -> recordMark();
                        case 2 -> recordAllMarks();
                        case 3 -> removeMark();
                        case 4 -> showMarks(selectEnrollment());
                    }
                }
        );
    }

    private Enrollment selectEnrollment() {

        String studentId = readText("Student ID: ");
        String courseCode = readText("Course code: ");

        return enrollments.getEnrollment(
                studentId, courseCode
        );
    }

    private String selectSubject(Course course) {

        List<String> subjects = course.getSubjects();

        for (int i = 0; i < subjects.size(); i++) {

            System.out.println(
                    (i + 1) + ". " + subjects.get(i)
            );
        }

        int choice = readInt(
                "Select subject: ", 1, subjects.size()
        );

        return subjects.get(choice - 1);
    }

    private void recordMark() {

        Enrollment enrollment = selectEnrollment();

        Course course = courses.getCourse(
                enrollment.getCourseCode()
        );

        String subject = selectSubject(course);

        Integer existing = enrollment.getMarks().get(subject);

        if (existing != null) {

            System.out.println("Existing mark: " + existing);

            if (!confirm("Replace this mark?")) {
                return;
            }
        }

        int mark = readInt("Marks (0-100): ", 0, 100);

        enrollments.recordMark(
                enrollment.getStudentId(),
                enrollment.getCourseCode(),
                subject,
                mark
        );

        System.out.println("Mark recorded successfully.");
    }

    private void recordAllMarks() {

        Enrollment enrollment = selectEnrollment();

        Course course = courses.getCourse(
                enrollment.getCourseCode()
        );

        if (enrollment.hasMarks()
                && !confirm("Replace all existing subject marks?")) {

            return;
        }

        List<String> subjects = course.getSubjects();

        int[] marks = new int[subjects.size()];

        for (int i = 0; i < subjects.size(); i++) {

            marks[i] = readInt(
                    subjects.get(i) + " (0-100): ",
                    0,
                    100
            );
        }

        for (int i = 0; i < subjects.size(); i++) {

            enrollments.recordMark(
                    enrollment.getStudentId(),
                    enrollment.getCourseCode(),
                    subjects.get(i),
                    marks[i]
            );
        }

        System.out.println("All subject marks recorded.");

        showMarks(enrollment);
    }

    private void removeMark() {

        Enrollment enrollment = selectEnrollment();

        Course course = courses.getCourse(
                enrollment.getCourseCode()
        );

        String subject = selectSubject(course);

        if (confirm("Remove marks for " + subject + "?")) {

            enrollments.removeMark(
                    enrollment.getStudentId(),
                    enrollment.getCourseCode(),
                    subject
            );

            System.out.println("Mark removed.");
        }
    }

    private void showMarks(Enrollment enrollment) {

        Student student = students.getStudent(
                enrollment.getStudentId()
        );

        Course course = courses.getCourse(
                enrollment.getCourseCode()
        );

        heading("ACADEMIC RESULT");

        System.out.println(
                "Student: " + student.getName()
                        + " (" + student.getId() + ")"
        );

        System.out.println(
                "Course : " + course.getName()
                        + " (" + course.getCode() + ")"
        );

        separator(55);

        System.out.printf(
                "%-35s %-10s %s%n",
                "SUBJECT", "MARKS", "GRADE"
        );

        Map<String, Integer> marks = enrollment.getMarks();

        for (String subject : course.getSubjects()) {

            Integer mark = marks.get(subject);

            System.out.printf(
                    "%-35s %-10s %s%n",
                    subject,
                    mark == null ? "Pending" : mark + "/100",
                    mark == null ? "-" : Grade.fromMarks(mark)
            );
        }

        separator(55);

        System.out.println(
                "Recorded total: "
                        + enrollment.getTotalMarks()
                        + "/"
                        + enrollment.getRecordedSubjectCount() * 100
        );

        System.out.println(
                "Average of recorded marks: "
                        + formatPercentage(
                                enrollment.getAverageMarks()
                        )
        );

        System.out.println(
                "Academic outcome: "
                        + analytics.describeResult(
                                enrollments.resolveAcademicResult(enrollment)
                        )
        );

        System.out.println(
                "Final grade: "
                        + enrollments.getFinalGrade(
                                student.getId(),
                                course.getCode()
                        ).map(Grade::getSymbol).orElse("Pending")
        );

        System.out.println(
                "Result: "
                        + enrollments.getFinalGrade(
                                student.getId(),
                                course.getCode()
                        ).map(grade -> grade == Grade.F
                                ? "FAIL" : "PASS")
                        .orElse("PENDING")
        );
    }

    private void reportMenu() {

        submenu(
                "PERFORMANCE REPORTS",
                new String[]{
                        "Dashboard Summary",
                        "Individual Student Report",
                        "Course Results",
                        "Course Statistics",
                        "Course Merit Ranking",
                        "Department Statistics"
                },
                choice -> {

                    switch (choice) {
                        case 1 -> showDashboard();

                        case 2 -> showStudentReport(
                                readText("Student ID: ")
                        );

                        case 3 -> printResults(
                                reports.getCourseReport(
                                        readText("Course code: ")
                                )
                        );

                        case 4 -> showCourseStatistics(
                                readText("Course code: ")
                        );

                        case 5 -> showRanking(
                                readText("Course code: ")
                        );

                        case 6 -> showDepartmentStatistics();
                    }
                }
        );
    }

    private void showDashboard() {

        ReportService.DashboardSummary summary =
                reports.getDashboardSummary();

        heading("ADMINISTRATION DASHBOARD");

        System.out.println("Students    : " + summary.students());
        System.out.println("Courses     : " + summary.courses());
        System.out.println("Enrollments : " + summary.enrollments());

        System.out.println(
                "Completed   : " + summary.completedEnrollments()
        );

        System.out.println(
                "Pending     : " + summary.pendingEnrollments()
        );
    }

    private void showStudentReport(String studentId) {

        Student student = students.getStudent(studentId);

        heading("STUDENT PERFORMANCE REPORT");

        System.out.println(
                student.getName() + " (" + student.getId() + ")"
        );

        printResults(
                reports.getStudentReport(student.getId())
        );

        System.out.println(
                "Overall average: "
                        + formatPercentage(
                                reports.getStudentOverallAverage(
                                        student.getId()
                                )
                        )
        );
    }

    private void printResults(
            List<ReportService.CourseResult> results
    ) {

        if (results.isEmpty()) {
            System.out.println("No academic results found.");
            return;
        }

        System.out.printf(
                "%-12s %-22s %-12s %-10s %-10s %s%n",
                "ID", "STUDENT", "COURSE",
                "GRADED", "AVERAGE", "GRADE"
        );

        separator(80);

        for (ReportService.CourseResult result : results) {

            System.out.printf(
                    "%-12s %-22s %-12s %-10s %-10s %s%n",
                    result.studentId(),
                    result.studentName(),
                    result.courseCode(),
                    result.recordedSubjects()
                            + "/" + result.totalSubjects(),
                    formatPercentage(result.average()),
                    result.grade().map(Grade::getSymbol)
                            .orElse("Pending")
            );
        }

        System.out.println(
                "Pending results show averages of recorded marks only."
        );
        System.out.println(
                "Incomplete academic results are never treated as zero."
        );
    }

    private void showCourseStatistics(String courseCode) {

        ReportService.CourseStatistics statistics =
                reports.getCourseStatistics(courseCode);

        heading("COURSE STATISTICS");

        System.out.println("Course    : " + statistics.courseName());
        System.out.println("Code      : " + statistics.courseCode());

        System.out.println(
                "Enrolled  : " + statistics.enrolledStudents()
        );

        System.out.println(
                "Completed : " + statistics.completedStudents()
        );

        System.out.println(
                "Pending   : " + statistics.pendingStudents()
        );

        System.out.println(
                "Passed    : " + statistics.passedStudents()
        );

        System.out.println(
                "Failed    : " + statistics.failedStudents()
        );

        System.out.println(
                "Average   : "
                        + formatPercentage(statistics.averageMarks())
        );

        System.out.println(
                "Highest   : "
                        + formatPercentage(statistics.highestAverage())
        );

        System.out.println(
                "Pass rate : "
                        + formatPercentage(statistics.passPercentage())
        );
    }

    private void showRanking(String courseCode) {

        List<ReportService.RankedStudent> ranking =
                reports.getCourseRanking(courseCode);

        heading("COURSE MERIT RANKING");

        System.out.println(
                "Course: " + courses.getCourse(courseCode).getName()
        );

        if (ranking.isEmpty()) {

            System.out.println(
                    "No completed passing results available."
            );

            return;
        }

        System.out.printf(
                "%-6s %-12s %-25s %-12s %s%n",
                "RANK", "ID", "STUDENT", "AVERAGE", "GRADE"
        );

        separator(65);

        for (ReportService.RankedStudent student : ranking) {

            System.out.printf(
                    Locale.ROOT,
                    "%-6d %-12s %-25s %-12.2f %s%n",
                    student.rank(),
                    student.studentId(),
                    student.studentName(),
                    student.average(),
                    student.grade()
            );
        }
    }

    private void showDepartmentStatistics() {

        heading("DEPARTMENT STATISTICS");

        Map<String, Integer> statistics =
                reports.getDepartmentStatistics();

        if (statistics.isEmpty()) {
            System.out.println("No students registered.");
            return;
        }

        System.out.printf(
                "%-20s %s%n",
                "DEPARTMENT", "STUDENTS"
        );

        separator(35);

        for (Map.Entry<String, Integer> entry :
                statistics.entrySet()) {

            System.out.printf(
                    "%-20s %d%n",
                    entry.getKey(),
                    entry.getValue()
            );
        }
    }

    private void searchMenu() {

        submenu(
                "ADVANCED SEARCH AND FILTER",
                new String[]{
                        "Search Students",
                        "Filter by Department",
                        "Filter by Academic Year",
                        "Filter by Admission Year",
                        "Sort Students by ID",
                        "Sort Students by Name",
                        "Sort Students by Department",
                        "Search Courses"
                },
                choice -> {

                    switch (choice) {

                        case 1 -> printStudents(
                                students.searchStudents(
                                        readText("Search keyword: ")
                                )
                        );

                        case 2 -> printStudents(
                                students.filterByDepartment(
                                        readText("Department: ")
                                )
                        );

                        case 3 -> printStudents(
                                students.filterByYear(
                                        readInt("Academic year: ", 1, 4)
                                )
                        );

                        case 4 -> printStudents(
                                students.filterByAdmissionYear(
                                        readInt("Admission year: ", 1970, LocalDate.now().getYear())
                                )
                        );

                        case 5 -> printStudents(
                                students.getAllStudents()
                        );

                        case 6 -> printStudents(
                                students.sortByName()
                        );

                        case 7 -> printStudents(
                                students.sortByDepartment()
                        );

                        case 8 -> printCourses(
                                courses.searchCourses(
                                        readText("Search keyword: ")
                                )
                        );
                    }
                }
        );
    }

    private void analyticsMenu() {

        submenu(
                "ACADEMIC ANALYTICS",
                new String[]{
                        "Department Performance",
                        "Subject Performance",
                        "Overall Merit Ranking",
                        "Grade Distribution",
                        "Top Performing Students",
                        "At-Risk Students",
                        "Department and Year Filter",
                        "Enrollment Progress"
                },
                choice -> {

                    switch (choice) {
                        case 1 -> showDepartmentPerformance();
                        case 2 -> showSubjectPerformance();
                        case 3 -> showOverallMerit();
                        case 4 -> showGradeDistribution();
                        case 5 -> showTopPerformers();
                        case 6 -> showAtRiskStudents();
                        case 7 -> showFilteredAnalytics();
                        case 8 -> showEnrollmentProgress();
                    }
                }
        );
    }

    private void showDepartmentPerformance() {

        heading("DEPARTMENT PERFORMANCE");

        List<DepartmentPerformance> rows =
                analytics.getDepartmentPerformance();

        if (rows.isEmpty()) {
            System.out.println("No department data available.");
            return;
        }

        System.out.printf(
                "%-10s %-8s %-10s %-8s %-8s %-10s %s%n",
                "DEPT", "STUDENTS", "COMPLETED", "PENDING",
                "AT RISK", "AVERAGE", "PASS %"
        );

        separator(80);

        for (DepartmentPerformance row : rows) {
            System.out.printf(
                    "%-10s %-8d %-10d %-8d %-8d %-10s %s%n",
                    row.department(),
                    row.studentCount(),
                    row.completedStudents(),
                    row.pendingStudents(),
                    row.atRiskStudents(),
                    formatAverage(row.averageMarks()),
                    formatPercentage(row.passPercentage())
            );
        }
    }

    private void showSubjectPerformance() {

        heading("SUBJECT PERFORMANCE");

        List<SubjectPerformance> rows =
                analytics.getSubjectPerformance();

        if (rows.isEmpty()) {
            System.out.println("No subject marks recorded.");
            return;
        }

        for (SubjectPerformance row : rows) {
            System.out.println(row.subject());
            System.out.println("  Graded : " + row.gradedCount());
            System.out.println("  Average: " + formatAverage(row.average()));
            System.out.println("  Highest: " + formatAverage(row.highest()));
            System.out.println("  Lowest : " + formatAverage(row.lowest()));
            System.out.println("  Pass % : " + formatPercentage(row.passPercentage()));
            System.out.println("  Fail % : " + formatPercentage(row.failPercentage()));
        }
    }

    private void showOverallMerit() {

        heading("OVERALL MERIT RANKING");

        List<MeritEntry> ranking = analytics.getOverallMeritRanking();

        if (ranking.isEmpty()) {
            System.out.println("No completed passing overall results available.");
            return;
        }

        System.out.printf(
                "%-6s %-12s %-20s %-8s %-8s %s%n",
                "RANK", "ID", "NAME", "DEPT", "AVG", "GRADE"
        );

        separator(70);

        for (MeritEntry entry : ranking) {
            System.out.printf(
                    Locale.ROOT,
                    "%-6d %-12s %-20s %-8s %-8.2f %s%n",
                    entry.rank(),
                    entry.studentId(),
                    entry.studentName(),
                    entry.department(),
                    entry.average(),
                    entry.grade()
            );
        }
    }

    private void showGradeDistribution() {

        heading("GRADE DISTRIBUTION");

        GradeDistribution distribution = analytics.getGradeDistribution();

        distribution.counts().forEach((grade, count) ->
                System.out.println(grade.getSymbol() + " : " + count)
        );

        System.out.println("Completed results: " + distribution.completedResults());
        System.out.println("Pending results  : " + distribution.pendingResults());
    }

    private void showTopPerformers() {

        int limit = readInt("Number of top students: ", 1, 50);

        heading("TOP PERFORMING STUDENTS");

        List<TopPerformer> top = analytics.getTopPerformingStudents(limit);

        if (top.isEmpty()) {
            System.out.println("No top performers available.");
            return;
        }

        top.forEach(student ->
                System.out.printf(
                        Locale.ROOT,
                        "%s (%s) - %.2f [%s]%n",
                        student.studentName(),
                        student.studentId(),
                        student.average(),
                        student.grade()
                )
        );
    }

    private void showAtRiskStudents() {

        heading("ACADEMICALLY AT-RISK STUDENTS");

        List<AtRiskStudent> atRisk = analytics.identifyAtRiskStudents();

        if (atRisk.isEmpty()) {
            System.out.println("No at-risk students identified.");
            return;
        }

        for (AtRiskStudent student : atRisk) {
            System.out.printf(
                    "%s (%s) [%s Y%d] - %s%n",
                    student.studentName(),
                    student.studentId(),
                    student.department(),
                    student.year(),
                    student.reason()
            );
        }
    }

    private void showFilteredAnalytics() {

        String department = readText("Department: ");
        int year = readInt("Academic year (1-4): ", 1, 4);

        FilteredAnalytics filtered =
                analytics.filterByDepartmentAndYear(department, year);

        heading("FILTERED ANALYTICS");

        System.out.println("Department: " + filtered.department());
        System.out.println("Year      : " + filtered.academicYear());
        System.out.println(
                "Enrollments completed/pending: "
                        + filtered.enrollmentProgress().completed()
                        + "/"
                        + filtered.enrollmentProgress().pending()
        );

        showOverallMeritFor(filtered.rankings());
    }

    private void showOverallMeritFor(List<MeritEntry> ranking) {

        if (ranking.isEmpty()) {
            System.out.println("No ranked students for this filter.");
            return;
        }

        ranking.forEach(entry ->
                System.out.printf(
                        Locale.ROOT,
                        "#%d %s %.2f%n",
                        entry.rank(),
                        entry.studentId(),
                        entry.average()
                )
        );
    }

    private void showEnrollmentProgress() {

        var progress = analytics.getEnrollmentProgress();

        heading("ENROLLMENT PROGRESS");

        System.out.println("Total    : " + progress.total());
        System.out.println("Completed: " + progress.completed());
        System.out.println("Pending  : " + progress.pending());
        System.out.println(
                "Rate     : " + formatPercentage(progress.completionPercentage())
        );
    }

    private void admissionMenu() {

        submenu(
                "ADMISSION AND TENURE MANAGEMENT",
                new String[]{
                        "Set Admission Date",
                        "View Tenure",
                        "Filter by Admission Year",
                        "Admission Statistics"
                },
                choice -> {

                    switch (choice) {
                        case 1 -> setAdmissionDate();
                        case 2 -> showTenure();
                        case 3 -> printStudents(
                                students.filterByAdmissionYear(
                                        readInt(
                                                "Admission year: ",
                                                1970,
                                                LocalDate.now().getYear()
                                        )
                                )
                        );
                        case 4 -> showAdmissionStatistics();
                    }
                }
        );
    }

    private void setAdmissionDate() {

        Student student = students.getStudent(readText("Student ID: "));
        LocalDate date = readAdmissionDate();

        students.updateAdmissionDate(student.getId(), date);

        System.out.println("Admission date updated.");
    }

    private void showTenure() {

        TenureInfo tenure = students.calculateTenure(
                readText("Student ID: ")
        );

        heading("STUDENT TENURE");

        System.out.println("Student ID     : " + tenure.studentId());
        System.out.println("Admission date : " + tenure.formattedAdmissionDate());
        System.out.println("Tenure         : " + tenure.tenureDescription());
        System.out.println("Completed days : " + tenure.completedDays());
    }

    private void showAdmissionStatistics() {

        AdmissionStatistics statistics = students.getAdmissionStatistics();

        heading("ADMISSION STATISTICS");

        System.out.println("Known admission dates  : " + statistics.knownAdmissionDates());
        System.out.println("Unknown admission dates: " + statistics.unknownAdmissionDates());

        if (statistics.admissionsByYear().isEmpty()) {
            System.out.println("No admission-year distribution available.");
            return;
        }

        statistics.admissionsByYear().forEach((year, count) ->
                System.out.println(year + " : " + count)
        );
    }

    private void feeMenu() {

        submenu(
                "FEES AND SCHOLARSHIP MANAGEMENT",
                new String[]{
                        "Assign Academic Fees",
                        "Record Fee Payment",
                        "View Fee Account",
                        "List Fully Paid Students",
                        "List Partially Paid Students",
                        "Check Scholarship Eligibility",
                        "Apply Scholarship Discount",
                        "Department Fee Summaries"
                },
                choice -> {

                    switch (choice) {
                        case 1 -> assignFees();
                        case 2 -> recordPayment();
                        case 3 -> showFeeAccount();
                        case 4 -> printFeeAccounts(fees.getFullyPaidAccounts());
                        case 5 -> printFeeAccounts(fees.getPartiallyPaidAccounts());
                        case 6 -> checkScholarship();
                        case 7 -> applyScholarship();
                        case 8 -> showDepartmentFeeSummaries();
                    }
                }
        );
    }

    private void assignFees() {

        String studentId = readText("Student ID: ");
        BigDecimal amount = readMoney("Total assigned fees: ");

        FeeAccount account = fees.assignFees(studentId, amount);

        System.out.println("Fees assigned: " + account.getTotalAssigned());
    }

    private void recordPayment() {

        String studentId = readText("Student ID: ");
        BigDecimal payment = readMoney("Payment amount: ");

        FeeAccount account = fees.recordPayment(studentId, payment);

        System.out.println("Outstanding balance: " + account.getOutstandingBalance());
    }

    private void showFeeAccount() {

        FeeAccount account = fees.getAccount(readText("Student ID: "));

        heading("FEE ACCOUNT");

        System.out.println("Student ID : " + account.getStudentId());
        System.out.println("Assigned   : " + account.getTotalAssigned());
        System.out.println("Paid       : " + account.getAmountPaid());
        System.out.println("Outstanding: " + account.getOutstandingBalance());
        System.out.println(
                "Status     : "
                        + (account.isFullyPaid()
                        ? "Fully paid"
                        : account.isPartiallyPaid()
                        ? "Partially paid"
                        : account.isUnpaid() ? "Unpaid" : "No dues")
        );
    }

    private void printFeeAccounts(List<FeeAccount> accounts) {

        if (accounts.isEmpty()) {
            System.out.println("No matching fee accounts.");
            return;
        }

        accounts.forEach(System.out::println);
    }

    private void checkScholarship() {

        String studentId = readText("Student ID: ");

        boolean eligible = fees.isScholarshipEligible(studentId);

        System.out.println(
                eligible
                        ? "Eligible for " + ScholarshipPolicy.DISCOUNT_PERCENT
                        + "% scholarship discount."
                        : "Not eligible for scholarship."
        );

        System.out.println(
                "Policy minimum average: "
                        + ScholarshipPolicy.MINIMUM_OVERALL_AVERAGE
        );
    }

    private void applyScholarship() {

        String studentId = readText("Student ID: ");

        if (!confirm("Apply scholarship discount to assigned fees?")) {
            return;
        }

        FeeAccount account = fees.applyScholarship(studentId);

        System.out.println(
                "Updated assigned fees: " + account.getTotalAssigned()
        );
    }

    private void showDepartmentFeeSummaries() {

        heading("DEPARTMENT FEE SUMMARIES");

        List<DepartmentFeeSummary> summaries = fees.getDepartmentFeeSummaries();

        if (summaries.isEmpty()) {
            System.out.println("No fee accounts available.");
            return;
        }

        for (DepartmentFeeSummary summary : summaries) {
            System.out.printf(
                    "%s | students=%d | assigned=%s | paid=%s | outstanding=%s%n",
                    summary.department(),
                    summary.studentCount(),
                    summary.totalAssigned(),
                    summary.totalPaid(),
                    summary.totalOutstanding()
            );
        }
    }

    private void concurrentReportMenu() {

        heading("CONCURRENT REPORT GENERATION");

        System.out.println("Generating independent reports on virtual threads...");

        ConcurrentReportService.ReportOutcome outcome =
                concurrentReports.generateReports();

        if (!outcome.isSuccessful() || outcome.bundle() == null) {
            outcome.failures().forEach(message ->
                    System.out.println("Failure: " + message)
            );
            return;
        }

        ConcurrentReportService.ReportBundle bundle = outcome.bundle();

        System.out.println(
                "Enrollment progress: "
                        + bundle.enrollmentProgress().completed()
                        + " completed / "
                        + bundle.enrollmentProgress().pending()
                        + " pending"
        );

        System.out.println(
                "Departments analysed: "
                        + bundle.departmentPerformance().size()
        );

        System.out.println(
                "Subjects analysed: "
                        + bundle.subjectPerformance().size()
        );

        System.out.println(
                "Merit entries: "
                        + bundle.meritRanking().size()
        );

        System.out.println(
                "Top performers returned: "
                        + bundle.topPerformers().size()
        );

        System.out.println("Concurrent report generation completed.");
    }

    private void exportMenu() {

        submenu(
                "EXPORT ACADEMIC REPORTS",
                new String[]{
                        "Export Student Performance CSV",
                        "Export Department Analytics CSV",
                        "Export Subject Performance CSV",
                        "Export Merit Ranking CSV",
                        "Export Fee Summary CSV",
                        "Export Consolidated Academic Summary",
                        "Export All Reports"
                },
                choice -> {

                    try {

                        switch (choice) {
                            case 1 -> announceExport(
                                    exportService.exportStudentPerformanceCsv()
                            );
                            case 2 -> announceExport(
                                    exportService.exportDepartmentAnalyticsCsv()
                            );
                            case 3 -> announceExport(
                                    exportService.exportSubjectPerformanceCsv()
                            );
                            case 4 -> announceExport(
                                    exportService.exportMeritRankingCsv()
                            );
                            case 5 -> announceExport(
                                    exportService.exportFeeSummaryCsv()
                            );
                            case 6 -> announceExport(
                                    exportService.exportConsolidatedSummary()
                            );
                            case 7 -> exportAll();
                        }

                    } catch (IOException e) {
                        throw new ValidationException(
                                "Unable to export report: " + e.getMessage()
                        );
                    }
                }
        );
    }

    private void exportAll() throws IOException {
        announceExport(exportService.exportStudentPerformanceCsv());
        announceExport(exportService.exportDepartmentAnalyticsCsv());
        announceExport(exportService.exportSubjectPerformanceCsv());
        announceExport(exportService.exportMeritRankingCsv());
        announceExport(exportService.exportFeeSummaryCsv());
        announceExport(exportService.exportConsolidatedSummary());
    }

    private void announceExport(Path file) {
        System.out.println("Report written: " + file);
    }

    private LocalDate readAdmissionDate() {
        return InputValidator.parseAdmissionDate(
                readText("Admission date (YYYY-MM-DD): ")
        );
    }

    private BigDecimal readMoney(String prompt) {

        while (true) {

            try {
                return FeeAccount.normalizeMoney(
                        InputValidator.parseMoney(readText(prompt), "Amount"),
                        "Amount"
                );
            } catch (IllegalArgumentException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private void submenu(
            String title,
            String[] options,
            IntConsumer action
    ) {

        while (true) {

            heading(title);

            printOptions(options);

            System.out.println("0. Back to Main Menu");

            int choice = readInt(
                    "Enter your choice: ", 0, options.length
            );

            if (choice == 0) {
                return;
            }

            try {

                action.accept(choice);

            } catch (IllegalArgumentException
                     | DuplicateRecordException
                     | RecordNotFoundException e) {

                showError(e);
            }
        }
    }

    private void printOptions(String... options) {

        for (int i = 0; i < options.length; i++) {

            System.out.println(
                    (i + 1) + ". " + options[i]
            );
        }
    }

    private String readText(String prompt) {

        System.out.print(prompt);

        if (!scanner.hasNextLine()) {
            throw new EndOfInput();
        }

        return scanner.nextLine().trim();
    }

    private String readOrDefault(
            String fieldName,
            String currentValue
    ) {

        String value = readText(
                fieldName + " [" + currentValue + "]: "
        );

        return value.isEmpty() ? currentValue : value;
    }

    private int readInt(String prompt, int min, int max) {

        while (true) {

            String input = readText(prompt);

            try {

                int value = Integer.parseInt(input);

                if (value >= min && value <= max) {
                    return value;
                }

            } catch (NumberFormatException ignored) {
            }

            System.out.printf(
                    "Enter a valid number between %d and %d.%n",
                    min, max
            );
        }
    }

    private boolean confirm(String message) {

        while (true) {

            String answer = readText(
                    message + " (y/n): "
            ).toLowerCase(Locale.ROOT);

            if (answer.equals("y") || answer.equals("yes")) {
                return true;
            }

            if (answer.equals("n") || answer.equals("no")) {
                System.out.println("Operation cancelled.");
                return false;
            }

            System.out.println("Please enter y or n.");
        }
    }

    private String formatPercentage(OptionalDouble value) {

        if (value.isEmpty()) {
            return "N/A";
        }

        return String.format(
                Locale.ROOT,
                "%.2f%%",
                value.getAsDouble()
        );
    }

    private String formatAverage(OptionalDouble value) {

        if (value.isEmpty()) {
            return "N/A";
        }

        return String.format(
                Locale.ROOT,
                "%.2f",
                value.getAsDouble()
        );
    }

    private void save() throws IOException {

        fileManager.save(data);

        System.out.println("Academic records saved successfully.");
    }

    private void showError(RuntimeException e) {

        System.out.println("Error: " + e.getMessage());
    }

    private void heading(String title) {

        System.out.println();

        separator(52);

        System.out.println("  " + title);

        separator(52);
    }

    private void separator(int length) {
        System.out.println("-".repeat(length));
    }

    private static class EndOfInput extends RuntimeException {
    }
}
