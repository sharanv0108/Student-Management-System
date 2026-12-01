package com.studentmanagement.repository;

import com.studentmanagement.model.Enrollment;

import java.util.List;
import java.util.Locale;

public class EnrollmentRepository
        extends InMemoryRepository<Enrollment, EnrollmentRepository.Key> {

    public EnrollmentRepository() {
        super("Enrollment");
    }

    public record Key(String studentId, String courseCode) {

        public Key {
            studentId = normalize(studentId);
            courseCode = normalize(courseCode);
        }

        private static String normalize(String value) {

            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(
                        "Enrollment identifiers cannot be empty."
                );
            }

            return value.trim().toUpperCase(Locale.ROOT);
        }
    }

    @Override
    protected Key getId(Enrollment enrollment) {
        return new Key(
                enrollment.getStudentId(),
                enrollment.getCourseCode()
        );
    }

    public List<Enrollment> findByStudentId(String studentId) {

        String normalizedId = studentId.trim().toUpperCase(Locale.ROOT);

        return findAll().stream()
                .filter(enrollment -> enrollment.getStudentId().equals(normalizedId))
                .toList();
    }

    public List<Enrollment> findByCourseCode(String courseCode) {

        String normalizedCode = courseCode.trim().toUpperCase(Locale.ROOT);

        return findAll().stream()
                .filter(enrollment -> enrollment.getCourseCode().equals(normalizedCode))
                .toList();
    }
}
