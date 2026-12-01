package com.studentmanagement.model.analytics;

import com.studentmanagement.model.Grade;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

public final class AnalyticsRecords {

    private AnalyticsRecords() {
    }

    public record DepartmentPerformance(
            String department,
            int studentCount,
            int completedStudents,
            int pendingStudents,
            int atRiskStudents,
            OptionalDouble averageMarks,
            OptionalDouble passPercentage
    ) {
    }

    public record SubjectPerformance(
            String subject,
            int gradedCount,
            OptionalDouble average,
            OptionalDouble highest,
            OptionalDouble lowest,
            long passCount,
            long failCount,
            OptionalDouble passPercentage,
            OptionalDouble failPercentage
    ) {
    }

    public record MeritEntry(
            int rank,
            String studentId,
            String studentName,
            String department,
            int year,
            double average,
            Grade grade
    ) {
    }

    public record GradeDistribution(
            Map<Grade, Long> counts,
            long completedResults,
            long pendingResults
    ) {
    }

    public record TopPerformer(
            String studentId,
            String studentName,
            String department,
            double average,
            Grade grade
    ) {
    }

    public record AtRiskStudent(
            String studentId,
            String studentName,
            String department,
            int year,
            String reason,
            OptionalDouble average
    ) {
    }

    public record EnrollmentProgress(
            int total,
            int completed,
            int pending,
            OptionalDouble completionPercentage
    ) {
    }

    public record FilteredAnalytics(
            String department,
            int academicYear,
            List<MeritEntry> rankings,
            EnrollmentProgress enrollmentProgress,
            GradeDistribution gradeDistribution
    ) {
    }

    public record DepartmentFeeSummary(
            String department,
            int studentCount,
            BigDecimal totalAssigned,
            BigDecimal totalPaid,
            BigDecimal totalOutstanding,
            long fullyPaidCount,
            long partiallyPaidCount
    ) {
    }

    public record AdmissionStatistics(
            int knownAdmissionDates,
            int unknownAdmissionDates,
            Map<Integer, Long> admissionsByYear
    ) {
    }

    public record TenureInfo(
            String studentId,
            String formattedAdmissionDate,
            String tenureDescription,
            long completedDays,
            boolean admissionKnown
    ) {
    }
}
