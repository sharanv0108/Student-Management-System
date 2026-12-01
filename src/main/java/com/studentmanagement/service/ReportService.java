package com.studentmanagement.service;

import com.studentmanagement.model.Course;
import com.studentmanagement.model.Enrollment;
import com.studentmanagement.model.Grade;
import com.studentmanagement.model.Student;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Collectors;

public class ReportService {

    private final StudentService studentService;
    private final CourseService courseService;
    private final EnrollmentService enrollmentService;

    public ReportService(
            StudentService studentService,
            CourseService courseService,
            EnrollmentService enrollmentService
    ) {
        this.studentService = studentService;
        this.courseService = courseService;
        this.enrollmentService = enrollmentService;
    }

    public record DashboardSummary(
            int students,
            int courses,
            int enrollments,
            int completedEnrollments,
            int pendingEnrollments
    ) {
    }

    public record CourseResult(
            String studentId,
            String studentName,
            String courseCode,
            String courseName,
            int recordedSubjects,
            int totalSubjects,
            int totalMarks,
            OptionalDouble average,
            Optional<Grade> grade
    ) {
    }

    public record CourseStatistics(
            String courseCode,
            String courseName,
            int enrolledStudents,
            int completedStudents,
            int pendingStudents,
            int passedStudents,
            int failedStudents,
            OptionalDouble averageMarks,
            OptionalDouble highestAverage,
            OptionalDouble passPercentage
    ) {
    }

    public record RankedStudent(
            int rank,
            String studentId,
            String studentName,
            double average,
            Grade grade
    ) {
    }

    public DashboardSummary getDashboardSummary() {

        Map<Boolean, Long> partitioned = enrollmentService.getAllEnrollments()
                .stream()
                .collect(Collectors.partitioningBy(
                        enrollmentService::isFullyGraded,
                        Collectors.counting()
                ));

        int completed = partitioned.getOrDefault(true, 0L).intValue();
        int totalEnrollments = enrollmentService.getEnrollmentCount();

        return new DashboardSummary(
                studentService.getStudentCount(),
                courseService.getCourseCount(),
                totalEnrollments,
                completed,
                totalEnrollments - completed
        );
    }

    public List<CourseResult> getStudentReport(String studentId) {

        Student student = studentService.getStudent(studentId);

        return enrollmentService.getStudentEnrollments(student.getId())
                .stream()
                .map(this::buildCourseResult)
                .sorted(Comparator.comparing(CourseResult::courseCode))
                .toList();
    }

    public OptionalDouble getStudentOverallAverage(String studentId) {

        List<Enrollment> enrollments =
                enrollmentService.getStudentEnrollments(studentId);

        if (enrollments.isEmpty()) {
            return OptionalDouble.empty();
        }

        boolean incomplete = enrollments.stream()
                .anyMatch(enrollment -> !enrollmentService.isFullyGraded(enrollment));

        if (incomplete) {
            return OptionalDouble.empty();
        }

        long totalMarks = enrollments.stream()
                .mapToLong(Enrollment::getTotalMarks)
                .sum();

        long subjectCount = enrollments.stream()
                .mapToLong(Enrollment::getRecordedSubjectCount)
                .sum();

        return OptionalDouble.of((double) totalMarks / subjectCount);
    }

    public List<CourseResult> getCourseReport(String courseCode) {

        return enrollmentService.getCourseEnrollments(courseCode)
                .stream()
                .map(this::buildCourseResult)
                .sorted(Comparator.comparing(CourseResult::studentId))
                .toList();
    }

    public List<CourseResult> listAllCourseResults() {
        return enrollmentService.getAllEnrollments().stream()
                .map(this::buildCourseResult)
                .sorted(
                        Comparator.comparing(CourseResult::studentId)
                                .thenComparing(CourseResult::courseCode)
                )
                .toList();
    }

    public CourseStatistics getCourseStatistics(String courseCode) {

        Course course = courseService.getCourse(courseCode);
        List<CourseResult> results = getCourseReport(course.getCode());

        List<CourseResult> completedResults = results.stream()
                .filter(result -> result.grade().isPresent())
                .toList();

        int completed = completedResults.size();

        double totalAverage = completedResults.stream()
                .mapToDouble(result -> result.average().orElseThrow())
                .sum();

        OptionalDouble highestAverage = completedResults.stream()
                .mapToDouble(result -> result.average().orElseThrow())
                .max();

        long failed = completedResults.stream()
                .filter(result -> result.grade().orElseThrow() == Grade.F)
                .count();

        int passed = completed - (int) failed;

        return new CourseStatistics(
                course.getCode(),
                course.getName(),
                results.size(),
                completed,
                results.size() - completed,
                passed,
                (int) failed,
                completed == 0
                        ? OptionalDouble.empty()
                        : OptionalDouble.of(totalAverage / completed),
                highestAverage.isEmpty()
                        ? OptionalDouble.empty()
                        : highestAverage,
                completed == 0
                        ? OptionalDouble.empty()
                        : OptionalDouble.of(passed * 100.0 / completed)
        );
    }

    public List<RankedStudent> getCourseRanking(String courseCode) {

        List<CourseResult> completedResults = getCourseReport(courseCode).stream()
                .filter(result -> result.grade().isPresent())
                .filter(result -> result.grade().orElseThrow() != Grade.F)
                .sorted(
                        Comparator.comparingDouble(
                                        (CourseResult result) -> result.average().orElseThrow()
                                ).reversed()
                                .thenComparing(CourseResult::studentId)
                )
                .toList();

        return buildRanking(completedResults);
    }

    public Map<String, Integer> getDepartmentStatistics() {

        return studentService.getAllStudents().stream()
                .collect(Collectors.groupingBy(
                        Student::getDepartment,
                        Collectors.collectingAndThen(Collectors.counting(), Long::intValue)
                ))
                .entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (left, right) -> left,
                        java.util.TreeMap::new
                ));
    }

    private List<RankedStudent> buildRanking(List<CourseResult> completedResults) {

        java.util.ArrayList<RankedStudent> ranking = new java.util.ArrayList<>();

        int rank = 0;
        double previousAverage = -1;

        for (int i = 0; i < completedResults.size(); i++) {

            CourseResult result = completedResults.get(i);
            double average = result.average().orElseThrow();

            if (Double.compare(average, previousAverage) != 0) {
                rank = i + 1;
            }

            ranking.add(new RankedStudent(
                    rank,
                    result.studentId(),
                    result.studentName(),
                    average,
                    result.grade().orElseThrow()
            ));

            previousAverage = average;
        }

        return List.copyOf(ranking);
    }

    private CourseResult buildCourseResult(Enrollment enrollment) {

        Student student = studentService.getStudent(
                enrollment.getStudentId()
        );

        Course course = courseService.getCourse(
                enrollment.getCourseCode()
        );

        return new CourseResult(
                student.getId(),
                student.getName(),
                course.getCode(),
                course.getName(),
                enrollment.getRecordedSubjectCount(),
                course.getSubjectCount(),
                enrollment.getTotalMarks(),
                enrollment.getAverageMarks(),
                enrollmentService.getFinalGrade(
                        student.getId(),
                        course.getCode()
                )
        );
    }
}
