package com.studentmanagement.model;

import java.util.OptionalDouble;

/**
 * Sealed hierarchy for a student's academic outcome in a course.
 * Pending marks are never treated as zero.
 */
public sealed interface AcademicResult
        permits AcademicResult.Completed,
                AcademicResult.Failed,
                AcademicResult.Pending {

    String studentId();

    String courseCode();

    int recordedSubjects();

    int totalSubjects();

    record Completed(
            String studentId,
            String courseCode,
            int recordedSubjects,
            int totalSubjects,
            double average,
            Grade grade
    ) implements AcademicResult {

        public Completed {
            if (recordedSubjects != totalSubjects) {
                throw new IllegalArgumentException(
                        "Completed results require every subject to be graded."
                );
            }
            if (grade == Grade.F) {
                throw new IllegalArgumentException(
                        "Use Failed for failing completed results."
                );
            }
        }
    }

    record Failed(
            String studentId,
            String courseCode,
            int recordedSubjects,
            int totalSubjects,
            double average
    ) implements AcademicResult {

        public Failed {
            if (recordedSubjects != totalSubjects) {
                throw new IllegalArgumentException(
                        "Failed results require every subject to be graded."
                );
            }
        }

        public Grade grade() {
            return Grade.F;
        }
    }

    record Pending(
            String studentId,
            String courseCode,
            int recordedSubjects,
            int totalSubjects,
            OptionalDouble recordedAverage
    ) implements AcademicResult {

        public Pending {
            if (recordedSubjects >= totalSubjects) {
                throw new IllegalArgumentException(
                        "Pending results must have incomplete subject marks."
                );
            }
            recordedAverage = recordedAverage == null
                    ? OptionalDouble.empty()
                    : recordedAverage;
        }
    }
}
