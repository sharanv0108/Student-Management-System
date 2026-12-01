package com.studentmanagement.model;

import java.util.OptionalDouble;

/**
 * Custom functional interface for scholarship and academic evaluations.
 */
@FunctionalInterface
public interface AcademicEvaluator {

    boolean evaluate(
            String studentId,
            OptionalDouble overallAverage,
            boolean allCoursesCompleted,
            boolean hasFailingCourse,
            int completedCourseCount
    );
}
