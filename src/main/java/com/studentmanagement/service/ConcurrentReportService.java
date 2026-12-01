package com.studentmanagement.service;

import com.studentmanagement.model.analytics.AnalyticsRecords.DepartmentPerformance;
import com.studentmanagement.model.analytics.AnalyticsRecords.EnrollmentProgress;
import com.studentmanagement.model.analytics.AnalyticsRecords.GradeDistribution;
import com.studentmanagement.model.analytics.AnalyticsRecords.MeritEntry;
import com.studentmanagement.model.analytics.AnalyticsRecords.SubjectPerformance;
import com.studentmanagement.model.analytics.AnalyticsRecords.TopPerformer;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public class ConcurrentReportService {

    public record ReportBundle(
            EnrollmentProgress enrollmentProgress,
            List<DepartmentPerformance> departmentPerformance,
            List<SubjectPerformance> subjectPerformance,
            List<MeritEntry> meritRanking,
            GradeDistribution gradeDistribution,
            List<TopPerformer> topPerformers
    ) {
    }

    public record ReportOutcome(
            ReportBundle bundle,
            List<String> failures
    ) {
        public boolean isSuccessful() {
            return failures.isEmpty();
        }
    }

    private final AcademicAnalyticsService analyticsService;

    public ConcurrentReportService(AcademicAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    public ReportOutcome generateReports() {
        return generateReports(5);
    }

    public ReportOutcome generateReports(int topPerformerLimit) {

        // Snapshot analytical inputs before concurrent work begins.
        EnrollmentProgress progressSnapshot = analyticsService.getEnrollmentProgress();
        List<DepartmentPerformance> departmentSnapshot =
                List.copyOf(analyticsService.getDepartmentPerformance());
        List<SubjectPerformance> subjectSnapshot =
                List.copyOf(analyticsService.getSubjectPerformance());
        List<MeritEntry> meritSnapshot =
                List.copyOf(analyticsService.getOverallMeritRanking());
        GradeDistribution gradeSnapshot = analyticsService.getGradeDistribution();
        List<TopPerformer> topSnapshot =
                List.copyOf(analyticsService.getTopPerformingStudents(topPerformerLimit));

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {

            CompletableFuture<EnrollmentProgress> progressFuture =
                    supplyAsync(executor, () -> progressSnapshot);

            CompletableFuture<List<DepartmentPerformance>> departmentFuture =
                    supplyAsync(executor, () -> departmentSnapshot);

            CompletableFuture<List<SubjectPerformance>> subjectFuture =
                    supplyAsync(executor, () -> subjectSnapshot);

            CompletableFuture<List<MeritEntry>> meritFuture =
                    supplyAsync(executor, () -> meritSnapshot);

            CompletableFuture<GradeDistribution> gradeFuture =
                    supplyAsync(executor, () -> gradeSnapshot);

            CompletableFuture<List<TopPerformer>> topFuture =
                    supplyAsync(executor, () -> topSnapshot);

            CompletableFuture<Void> all = CompletableFuture.allOf(
                    progressFuture,
                    departmentFuture,
                    subjectFuture,
                    meritFuture,
                    gradeFuture,
                    topFuture
            );

            try {
                all.join();
            } catch (CompletionException e) {
                Throwable cause = e.getCause() == null ? e : e.getCause();
                return new ReportOutcome(
                        null,
                        List.of("Concurrent report generation failed: " + cause.getMessage())
                );
            }

            List<String> failures = List.of();

            ReportBundle bundle = new ReportBundle(
                    progressFuture.join(),
                    departmentFuture.join(),
                    subjectFuture.join(),
                    meritFuture.join(),
                    gradeFuture.join(),
                    topFuture.join()
            );

            Objects.requireNonNull(bundle);
            return new ReportOutcome(bundle, failures);
        }
    }

    private static <T> CompletableFuture<T> supplyAsync(
            ExecutorService executor,
            Supplier<T> supplier
    ) {
        return CompletableFuture.supplyAsync(supplier, executor);
    }
}
