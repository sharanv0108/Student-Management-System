package com.studentmanagement.service;

import com.studentmanagement.model.AcademicResult;
import com.studentmanagement.model.Course;
import com.studentmanagement.model.Enrollment;
import com.studentmanagement.model.Grade;
import com.studentmanagement.model.Student;
import com.studentmanagement.model.analytics.AnalyticsRecords.AtRiskStudent;
import com.studentmanagement.model.analytics.AnalyticsRecords.DepartmentPerformance;
import com.studentmanagement.model.analytics.AnalyticsRecords.EnrollmentProgress;
import com.studentmanagement.model.analytics.AnalyticsRecords.FilteredAnalytics;
import com.studentmanagement.model.analytics.AnalyticsRecords.GradeDistribution;
import com.studentmanagement.model.analytics.AnalyticsRecords.MeritEntry;
import com.studentmanagement.model.analytics.AnalyticsRecords.SubjectPerformance;
import com.studentmanagement.model.analytics.AnalyticsRecords.TopPerformer;
import com.studentmanagement.util.InputValidator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class AcademicAnalyticsService {

    private static final double AT_RISK_AVERAGE_THRESHOLD = 55.0;

    private final StudentService studentService;
    private final CourseService courseService;
    private final EnrollmentService enrollmentService;
    private final ReportService reportService;

    public AcademicAnalyticsService(
            StudentService studentService,
            CourseService courseService,
            EnrollmentService enrollmentService,
            ReportService reportService
    ) {
        this.studentService = studentService;
        this.courseService = courseService;
        this.enrollmentService = enrollmentService;
        this.reportService = reportService;
    }

    public List<DepartmentPerformance> getDepartmentPerformance() {

        return studentService.getAllStudents().stream()
                .collect(Collectors.groupingBy(Student::getDepartment))
                .entrySet().stream()
                .map(entry -> buildDepartmentPerformance(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(DepartmentPerformance::department))
                .toList();
    }

    public List<SubjectPerformance> getSubjectPerformance() {

        Map<String, List<Integer>> marksBySubject = new LinkedHashMap<>();

        for (Enrollment enrollment : enrollmentService.getAllEnrollments()) {
            enrollment.getMarks().forEach((subject, mark) ->
                    marksBySubject
                            .computeIfAbsent(subject, key -> new ArrayList<>())
                            .add(mark)
            );
        }

        return marksBySubject.entrySet().stream()
                .map(entry -> {
                    List<Integer> marks = List.copyOf(entry.getValue());
                    DoubleSummaryStatistics stats = marks.stream()
                            .mapToDouble(Integer::doubleValue)
                            .summaryStatistics();

                    Map<Boolean, Long> passFail = marks.stream()
                            .collect(Collectors.partitioningBy(
                                    mark -> mark >= 50,
                                    Collectors.counting()
                            ));

                    long passCount = passFail.getOrDefault(true, 0L);
                    long failCount = passFail.getOrDefault(false, 0L);
                    int graded = marks.size();

                    return new SubjectPerformance(
                            entry.getKey(),
                            graded,
                            graded == 0
                                    ? OptionalDouble.empty()
                                    : OptionalDouble.of(stats.getAverage()),
                            graded == 0
                                    ? OptionalDouble.empty()
                                    : OptionalDouble.of(stats.getMax()),
                            graded == 0
                                    ? OptionalDouble.empty()
                                    : OptionalDouble.of(stats.getMin()),
                            passCount,
                            failCount,
                            graded == 0
                                    ? OptionalDouble.empty()
                                    : OptionalDouble.of(passCount * 100.0 / graded),
                            graded == 0
                                    ? OptionalDouble.empty()
                                    : OptionalDouble.of(failCount * 100.0 / graded)
                    );
                })
                .sorted(Comparator.comparing(SubjectPerformance::subject))
                .toList();
    }

    public List<MeritEntry> getOverallMeritRanking() {
        return buildMeritRanking(student -> true);
    }

    public GradeDistribution getGradeDistribution() {

        Map<Grade, Long> counts = new EnumMap<>(Grade.class);

        for (Grade grade : Grade.values()) {
            counts.put(grade, 0L);
        }

        long pending = 0;

        for (Enrollment enrollment : enrollmentService.getAllEnrollments()) {

            AcademicResult result = enrollmentService.resolveAcademicResult(enrollment);

            switch (result) {
                case AcademicResult.Completed completed ->
                        counts.merge(completed.grade(), 1L, Long::sum);
                case AcademicResult.Failed failed ->
                        counts.merge(failed.grade(), 1L, Long::sum);
                case AcademicResult.Pending pendingResult -> pending++;
            }
        }

        long completed = counts.values().stream().mapToLong(Long::longValue).sum();

        return new GradeDistribution(Map.copyOf(counts), completed, pending);
    }

    public List<TopPerformer> getTopPerformingStudents(int limit) {

        if (limit < 1) {
            throw new IllegalArgumentException("Limit must be at least 1.");
        }

        return getOverallMeritRanking().stream()
                .limit(limit)
                .map(entry -> new TopPerformer(
                        entry.studentId(),
                        entry.studentName(),
                        entry.department(),
                        entry.average(),
                        entry.grade()
                ))
                .toList();
    }

    public List<AtRiskStudent> identifyAtRiskStudents() {

        return studentService.getAllStudents().stream()
                .map(this::assessRisk)
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing(AtRiskStudent::studentId))
                .toList();
    }

    public FilteredAnalytics filterByDepartmentAndYear(
            String department,
            int academicYear
    ) {
        String normalizedDepartment =
                InputValidator.normalizeId(department, "Department");

        InputValidator.validateYear(academicYear);

        Predicate<Student> filter = student ->
                student.getDepartment().equals(normalizedDepartment)
                        && student.getYear() == academicYear;

        List<MeritEntry> rankings = buildMeritRanking(filter);

        List<Enrollment> enrollments = enrollmentService.getAllEnrollments().stream()
                .filter(enrollment -> {
                    Student student = studentService.getStudent(enrollment.getStudentId());
                    return filter.test(student);
                })
                .toList();

        long completed = enrollments.stream()
                .filter(enrollmentService::isFullyGraded)
                .count();

        EnrollmentProgress progress = new EnrollmentProgress(
                enrollments.size(),
                (int) completed,
                enrollments.size() - (int) completed,
                enrollments.isEmpty()
                        ? OptionalDouble.empty()
                        : OptionalDouble.of(completed * 100.0 / enrollments.size())
        );

        Map<Grade, Long> gradeCounts = new EnumMap<>(Grade.class);
        for (Grade grade : Grade.values()) {
            gradeCounts.put(grade, 0L);
        }

        long pending = 0;

        for (Enrollment enrollment : enrollments) {
            AcademicResult result = enrollmentService.resolveAcademicResult(enrollment);

            switch (result) {
                case AcademicResult.Completed(
                        String studentId,
                        String courseCode,
                        int recordedSubjects,
                        int totalSubjects,
                        double average,
                        Grade grade
                ) -> gradeCounts.merge(grade, 1L, Long::sum);

                case AcademicResult.Failed failed ->
                        gradeCounts.merge(failed.grade(), 1L, Long::sum);

                case AcademicResult.Pending pendingResult -> pending++;
            }
        }

        long completedResults = gradeCounts.values().stream()
                .mapToLong(Long::longValue)
                .sum();

        return new FilteredAnalytics(
                normalizedDepartment,
                academicYear,
                rankings,
                progress,
                new GradeDistribution(Map.copyOf(gradeCounts), completedResults, pending)
        );
    }

    public EnrollmentProgress getEnrollmentProgress() {

        List<Enrollment> enrollments = enrollmentService.getAllEnrollments();

        Map<Boolean, Long> partitioned = enrollments.stream()
                .collect(Collectors.partitioningBy(
                        enrollmentService::isFullyGraded,
                        Collectors.counting()
                ));

        long completed = partitioned.getOrDefault(true, 0L);
        long pending = partitioned.getOrDefault(false, 0L);

        return new EnrollmentProgress(
                enrollments.size(),
                (int) completed,
                (int) pending,
                enrollments.isEmpty()
                        ? OptionalDouble.empty()
                        : OptionalDouble.of(completed * 100.0 / enrollments.size())
        );
    }

    public List<AcademicResult> getAllAcademicResults() {
        return enrollmentService.getAllEnrollments().stream()
                .map(enrollmentService::resolveAcademicResult)
                .toList();
    }

    private DepartmentPerformance buildDepartmentPerformance(
            String department,
            List<Student> students
    ) {
        List<Student> snapshot = List.copyOf(students);

        List<OptionalDouble> completedAverages = snapshot.stream()
                .map(student -> reportService.getStudentOverallAverage(student.getId()))
                .filter(OptionalDouble::isPresent)
                .toList();

        long pendingStudents = snapshot.stream()
                .filter(student ->
                        reportService.getStudentOverallAverage(student.getId()).isEmpty())
                .count();

        long atRisk = identifyAtRiskStudents().stream()
                .filter(student -> student.department().equals(department))
                .count();

        OptionalDouble average = completedAverages.isEmpty()
                ? OptionalDouble.empty()
                : OptionalDouble.of(
                completedAverages.stream()
                        .mapToDouble(OptionalDouble::getAsDouble)
                        .average()
                        .orElseThrow()
        );

        long passed = snapshot.stream()
                .map(student -> reportService.getStudentOverallAverage(student.getId()))
                .filter(OptionalDouble::isPresent)
                .mapToDouble(OptionalDouble::getAsDouble)
                .filter(value -> value >= 50.0)
                .count();

        OptionalDouble passPercentage = completedAverages.isEmpty()
                ? OptionalDouble.empty()
                : OptionalDouble.of(passed * 100.0 / completedAverages.size());

        return new DepartmentPerformance(
                department,
                snapshot.size(),
                completedAverages.size(),
                (int) pendingStudents,
                (int) atRisk,
                average,
                passPercentage
        );
    }

    private List<MeritEntry> buildMeritRanking(Predicate<Student> studentFilter) {

        record Candidate(
                Student student,
                double average,
                Grade grade
        ) {
        }

        List<Candidate> candidates = studentService.getAllStudents().stream()
                .filter(studentFilter)
                .map(student -> {
                    OptionalDouble average =
                            reportService.getStudentOverallAverage(student.getId());

                    if (average.isEmpty()) {
                        return Optional.<Candidate>empty();
                    }

                    boolean failed = reportService.getStudentReport(student.getId()).stream()
                            .anyMatch(result -> result.grade()
                                    .map(grade -> grade == Grade.F)
                                    .orElse(false));

                    if (failed) {
                        return Optional.<Candidate>empty();
                    }

                    return Optional.of(new Candidate(
                            student,
                            average.getAsDouble(),
                            Grade.fromMarks(average.getAsDouble())
                    ));
                })
                .flatMap(Optional::stream)
                .sorted(
                        Comparator.comparingDouble(Candidate::average).reversed()
                                .thenComparing(candidate -> candidate.student().getId())
                )
                .toList();

        List<MeritEntry> ranking = new ArrayList<>();
        int rank = 0;
        double previousAverage = Double.NaN;

        for (int i = 0; i < candidates.size(); i++) {
            Candidate candidate = candidates.get(i);

            if (Double.compare(candidate.average(), previousAverage) != 0) {
                rank = i + 1;
            }

            ranking.add(new MeritEntry(
                    rank,
                    candidate.student().getId(),
                    candidate.student().getName(),
                    candidate.student().getDepartment(),
                    candidate.student().getYear(),
                    candidate.average(),
                    candidate.grade()
            ));

            previousAverage = candidate.average();
        }

        return List.copyOf(ranking);
    }

    private Optional<AtRiskStudent> assessRisk(Student student) {

        List<ReportService.CourseResult> results =
                reportService.getStudentReport(student.getId());

        if (results.isEmpty()) {
            return Optional.empty();
        }

        boolean hasFailure = results.stream()
                .anyMatch(result -> result.grade()
                        .map(grade -> grade == Grade.F)
                        .orElse(false));

        OptionalDouble overall = reportService.getStudentOverallAverage(student.getId());

        boolean lowAverage = overall.isPresent()
                && overall.getAsDouble() < AT_RISK_AVERAGE_THRESHOLD;

        boolean stalled = results.stream()
                .anyMatch(result -> result.grade().isEmpty()
                        && result.recordedSubjects() > 0);

        if (!hasFailure && !lowAverage && !stalled) {
            return Optional.empty();
        }

        String reason;

        if (hasFailure) {
            reason = "Failed one or more completed courses";
        } else if (lowAverage) {
            reason = String.format(
                    Locale.ROOT,
                    "Overall average below %.0f",
                    AT_RISK_AVERAGE_THRESHOLD
            );
        } else {
            reason = "Incomplete marks with recorded subjects pending";
        }

        return Optional.of(new AtRiskStudent(
                student.getId(),
                student.getName(),
                student.getDepartment(),
                student.getYear(),
                reason,
                overall
        ));
    }

    public String describeResult(AcademicResult result) {

        return switch (result) {
            case AcademicResult.Completed completed ->
                    "Completed pass for " + completed.courseCode()
                            + " with grade " + completed.grade();
            case AcademicResult.Failed failed ->
                    "Completed fail for " + failed.courseCode()
                            + " averaging " + String.format(Locale.ROOT, "%.2f", failed.average());
            case AcademicResult.Pending pending ->
                    "Pending " + pending.courseCode()
                            + " (" + pending.recordedSubjects()
                            + "/" + pending.totalSubjects() + " graded)";
        };
    }

    public List<Course> listCourses() {
        return courseService.getAllCourses();
    }
}
