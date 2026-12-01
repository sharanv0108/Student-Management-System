package com.studentmanagement.service;

import com.studentmanagement.model.FeeAccount;
import com.studentmanagement.model.Grade;
import com.studentmanagement.model.analytics.AnalyticsRecords.DepartmentFeeSummary;
import com.studentmanagement.model.analytics.AnalyticsRecords.DepartmentPerformance;
import com.studentmanagement.model.analytics.AnalyticsRecords.MeritEntry;
import com.studentmanagement.model.analytics.AnalyticsRecords.SubjectPerformance;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.stream.Collectors;

public class ReportExportService {

    private static final DateTimeFormatter FILE_TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final Path reportsDirectory;
    private final ReportService reportService;
    private final AcademicAnalyticsService analyticsService;
    private final FeeService feeService;

    public ReportExportService(
            Path reportsDirectory,
            ReportService reportService,
            AcademicAnalyticsService analyticsService,
            FeeService feeService
    ) {
        this.reportsDirectory = reportsDirectory.toAbsolutePath().normalize();
        this.reportService = reportService;
        this.analyticsService = analyticsService;
        this.feeService = feeService;
    }

    public Path getReportsDirectory() {
        return reportsDirectory;
    }

    public Path exportStudentPerformanceCsv() throws IOException {

        Path file = createReportFile("student-performance", "csv");

        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {

            writeCsvRow(
                    writer,
                    "student_id",
                    "student_name",
                    "course_code",
                    "course_name",
                    "recorded_subjects",
                    "total_subjects",
                    "average",
                    "grade"
            );

            for (ReportService.CourseResult result : reportService.listAllCourseResults()) {
                writeCsvRow(
                        writer,
                        result.studentId(),
                        result.studentName(),
                        result.courseCode(),
                        result.courseName(),
                        Integer.toString(result.recordedSubjects()),
                        Integer.toString(result.totalSubjects()),
                        formatOptional(result.average()),
                        result.grade().map(Grade::getSymbol).orElse("Pending")
                );
            }
        }

        return file;
    }

    public Path exportDepartmentAnalyticsCsv() throws IOException {

        Path file = createReportFile("department-analytics", "csv");

        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {

            writeCsvRow(
                    writer,
                    "department",
                    "student_count",
                    "completed_students",
                    "pending_students",
                    "at_risk_students",
                    "average_marks",
                    "pass_percentage"
            );

            for (DepartmentPerformance performance :
                    analyticsService.getDepartmentPerformance()) {

                writeCsvRow(
                        writer,
                        performance.department(),
                        Integer.toString(performance.studentCount()),
                        Integer.toString(performance.completedStudents()),
                        Integer.toString(performance.pendingStudents()),
                        Integer.toString(performance.atRiskStudents()),
                        formatOptional(performance.averageMarks()),
                        formatOptional(performance.passPercentage())
                );
            }
        }

        return file;
    }

    public Path exportSubjectPerformanceCsv() throws IOException {

        Path file = createReportFile("subject-performance", "csv");

        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {

            writeCsvRow(
                    writer,
                    "subject",
                    "graded_count",
                    "average",
                    "highest",
                    "lowest",
                    "pass_count",
                    "fail_count",
                    "pass_percentage",
                    "fail_percentage"
            );

            for (SubjectPerformance performance :
                    analyticsService.getSubjectPerformance()) {

                writeCsvRow(
                        writer,
                        performance.subject(),
                        Integer.toString(performance.gradedCount()),
                        formatOptional(performance.average()),
                        formatOptional(performance.highest()),
                        formatOptional(performance.lowest()),
                        Long.toString(performance.passCount()),
                        Long.toString(performance.failCount()),
                        formatOptional(performance.passPercentage()),
                        formatOptional(performance.failPercentage())
                );
            }
        }

        return file;
    }

    public Path exportMeritRankingCsv() throws IOException {

        Path file = createReportFile("merit-ranking", "csv");

        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {

            writeCsvRow(
                    writer,
                    "rank",
                    "student_id",
                    "student_name",
                    "department",
                    "year",
                    "average",
                    "grade"
            );

            for (MeritEntry entry : analyticsService.getOverallMeritRanking()) {
                writeCsvRow(
                        writer,
                        Integer.toString(entry.rank()),
                        entry.studentId(),
                        entry.studentName(),
                        entry.department(),
                        Integer.toString(entry.year()),
                        String.format(Locale.ROOT, "%.2f", entry.average()),
                        entry.grade().getSymbol()
                );
            }
        }

        return file;
    }

    public Path exportFeeSummaryCsv() throws IOException {

        Path file = createReportFile("fee-summary", "csv");

        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {

            writeCsvRow(
                    writer,
                    "student_id",
                    "total_assigned",
                    "amount_paid",
                    "outstanding",
                    "status"
            );

            for (FeeAccount account : feeService.getAllAccounts()) {
                writeCsvRow(
                        writer,
                        account.getStudentId(),
                        account.getTotalAssigned().toPlainString(),
                        account.getAmountPaid().toPlainString(),
                        account.getOutstandingBalance().toPlainString(),
                        feeStatus(account)
                );
            }

            writer.newLine();
            writeCsvRow(
                    writer,
                    "department",
                    "students",
                    "assigned",
                    "paid",
                    "outstanding"
            );

            for (DepartmentFeeSummary summary : feeService.getDepartmentFeeSummaries()) {
                writeCsvRow(
                        writer,
                        summary.department(),
                        Integer.toString(summary.studentCount()),
                        summary.totalAssigned().toPlainString(),
                        summary.totalPaid().toPlainString(),
                        summary.totalOutstanding().toPlainString()
                );
            }
        }

        return file;
    }

    public Path exportConsolidatedSummary() throws IOException {

        Path file = createReportFile("academic-summary", "txt");

        var progress = analyticsService.getEnrollmentProgress();
        var grades = analyticsService.getGradeDistribution();

        List<String> topLines = analyticsService.getTopPerformingStudents(5).stream()
                .map(top -> top.studentId() + " - " + top.studentName()
                        + " (" + String.format(Locale.ROOT, "%.2f", top.average()) + ")")
                .toList();

        List<String> riskLines = analyticsService.identifyAtRiskStudents().stream()
                .map(risk -> risk.studentId() + " - " + risk.reason())
                .toList();

        String body = """
                CONSOLIDATED ACADEMIC SUMMARY
                Generated: %s

                Enrollment Progress
                -------------------
                Total enrollments : %d
                Completed         : %d
                Pending           : %d
                Completion rate   : %s

                Grade Distribution
                ------------------
                %s

                Top Performers
                --------------
                %s

                At-Risk Students
                ----------------
                %s
                """.formatted(
                LocalDateTime.now(),
                progress.total(),
                progress.completed(),
                progress.pending(),
                formatOptional(progress.completionPercentage()),
                grades.counts().entrySet().stream()
                        .map(entry -> entry.getKey().getSymbol() + ": " + entry.getValue())
                        .collect(Collectors.joining(System.lineSeparator())),
                topLines.isEmpty() ? "None" : String.join(System.lineSeparator(), topLines),
                riskLines.isEmpty() ? "None" : String.join(System.lineSeparator(), riskLines)
        );

        Files.writeString(file, body, StandardCharsets.UTF_8);
        return file;
    }

    private Path createReportFile(String prefix, String extension) throws IOException {
        Files.createDirectories(reportsDirectory);
        String fileName = prefix + "-" + FILE_TIMESTAMP.format(LocalDateTime.now())
                + "." + extension;
        return reportsDirectory.resolve(fileName);
    }

    private static void writeCsvRow(BufferedWriter writer, String... fields)
            throws IOException {

        StringBuilder line = new StringBuilder();

        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(escapeCsv(fields[i]));
        }

        writer.write(line.toString());
        writer.newLine();
    }

    private static String escapeCsv(String value) {

        if (value == null) {
            return "";
        }

        if (value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }

        return value;
    }

    private static String formatOptional(OptionalDouble value) {
        return value.isEmpty()
                ? ""
                : String.format(Locale.ROOT, "%.2f", value.getAsDouble());
    }

    private static String feeStatus(FeeAccount account) {
        if (account.isFullyPaid()) {
            return "FULLY_PAID";
        }
        if (account.isPartiallyPaid()) {
            return "PARTIALLY_PAID";
        }
        if (account.isUnpaid()) {
            return "UNPAID";
        }
        return "NONE";
    }
}
