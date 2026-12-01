package com.studentmanagement.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

public class Enrollment {

    private final String studentId;
    private final String courseCode;
    private final Map<String, Integer> marks;

    public Enrollment(String studentId, String courseCode) {

        if (studentId == null || studentId.isBlank()) {
            throw new IllegalArgumentException("Student ID cannot be empty.");
        }

        if (courseCode == null || courseCode.isBlank()) {
            throw new IllegalArgumentException("Course code cannot be empty.");
        }

        this.studentId = studentId.trim().toUpperCase(Locale.ROOT);
        this.courseCode = courseCode.trim().toUpperCase(Locale.ROOT);
        this.marks = new LinkedHashMap<>();
    }

    public String getStudentId() {
        return studentId;
    }

    public String getCourseCode() {
        return courseCode;
    }

    public Map<String, Integer> getMarks() {
        return Collections.unmodifiableMap(
                new LinkedHashMap<>(marks)
        );
    }

    public void recordMark(String subject, int mark) {

        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Subject cannot be empty.");
        }

        if (mark < 0 || mark > 100) {
            throw new IllegalArgumentException(
                    "Marks must be between 0 and 100."
            );
        }

        marks.put(subject.trim(), mark);
    }

    public void removeMark(String subject) {
        marks.remove(subject);
    }

    public boolean hasMarks() {
        return !marks.isEmpty();
    }

    public int getRecordedSubjectCount() {
        return marks.size();
    }

    public int getTotalMarks() {
        return marks.values().stream()
                .mapToInt(Integer::intValue)
                .sum();
    }

    public OptionalDouble getAverageMarks() {

        // An ungraded enrollment has no average, rather than zero.
        if (marks.isEmpty()) {
            return OptionalDouble.empty();
        }

        return OptionalDouble.of(
                (double) getTotalMarks() / marks.size()
        );
    }

    public boolean hasFailedSubject() {
        return marks.values().stream().anyMatch(mark -> mark < 50);
    }

    @Override
    public String toString() {
        return String.format(
                "%-12s %-12s %d subject(s) graded",
                studentId,
                courseCode,
                marks.size()
        );
    }
}