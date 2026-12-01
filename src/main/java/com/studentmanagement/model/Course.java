package com.studentmanagement.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Course {

    private final String code;
    private final String name;
    private final List<String> subjects;

    public Course(String code, String name, List<String> subjects) {

        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Course code cannot be empty.");
        }

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Course name cannot be empty.");
        }

        if (subjects == null || subjects.isEmpty()) {
            throw new IllegalArgumentException(
                    "A course must contain at least one subject."
            );
        }

        this.code = code.trim().toUpperCase(Locale.ROOT);
        this.name = name.trim();

        List<String> cleanedSubjects = new ArrayList<>();
        Set<String> uniqueSubjects = new HashSet<>();

        for (String subject : subjects) {

            if (subject == null || subject.isBlank()) {
                throw new IllegalArgumentException("Subject cannot be empty.");
            }

            String cleanedSubject = subject.trim();
            String normalized = cleanedSubject.toLowerCase(Locale.ROOT);

            if (!uniqueSubjects.add(normalized)) {
                throw new IllegalArgumentException(
                        "Duplicate subject: " + cleanedSubject
                );
            }

            cleanedSubjects.add(cleanedSubject);
        }

        // Prevent callers from modifying the course's subject list.
        this.subjects = List.copyOf(cleanedSubjects);
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public List<String> getSubjects() {
        return subjects;
    }

    public int getSubjectCount() {
        return subjects.size();
    }

    @Override
    public String toString() {
        return String.format(
                "%-12s %-30s %s",
                code,
                name,
                String.join(", ", subjects)
        );
    }
}