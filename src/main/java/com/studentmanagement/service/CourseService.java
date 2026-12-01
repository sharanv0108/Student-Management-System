package com.studentmanagement.service;

import com.studentmanagement.exception.RecordNotFoundException;
import com.studentmanagement.exception.ValidationException;
import com.studentmanagement.model.Course;
import com.studentmanagement.repository.CourseRepository;
import com.studentmanagement.repository.EnrollmentRepository;
import com.studentmanagement.util.InputValidator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

public class CourseService {

    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;

    public CourseService(
            CourseRepository courseRepository,
            EnrollmentRepository enrollmentRepository
    ) {
        this.courseRepository = courseRepository;
        this.enrollmentRepository = enrollmentRepository;
    }

    public Course addCourse(
            String code,
            String name,
            List<String> subjects
    ) {
        Course course = createCourse(code, name, subjects);

        courseRepository.add(course);

        return course;
    }

    public Course getCourse(String code) {

        String normalizedCode =
                InputValidator.normalizeId(code, "Course code");

        return courseRepository.findById(normalizedCode)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Course not found: " + normalizedCode
                ));
    }

    public Course updateCourse(
            String code,
            String name,
            List<String> subjects
    ) {
        Course existing = getCourse(code);

        Course updated = createCourse(
                existing.getCode(),
                name,
                subjects
        );

        boolean hasEnrollments = !enrollmentRepository
                .findByCourseCode(existing.getCode()).isEmpty();

        if (hasEnrollments
                && !existing.getSubjects().equals(updated.getSubjects())) {

            throw new ValidationException(
                    "Cannot change subjects while students are enrolled."
            );
        }

        courseRepository.update(updated);

        return updated;
    }

    public void deleteCourse(String code) {

        Course course = getCourse(code);

        if (!enrollmentRepository
                .findByCourseCode(course.getCode()).isEmpty()) {

            throw new ValidationException(
                    "Remove course enrollments before deleting the course."
            );
        }

        courseRepository.deleteById(course.getCode());
    }

    public List<Course> getAllCourses() {

        return courseRepository.findAll().stream()
                .sorted(Comparator.comparing(Course::getCode))
                .toList();
    }

    public List<Course> searchCourses(String keyword) {

        String query = InputValidator
                .requireText(keyword, "Search keyword")
                .toLowerCase(Locale.ROOT);

        Predicate<Course> matches = course ->
                course.getCode().toLowerCase(Locale.ROOT).contains(query)
                        || course.getName().toLowerCase(Locale.ROOT).contains(query)
                        || course.getSubjects().stream()
                        .anyMatch(subject ->
                                subject.toLowerCase(Locale.ROOT).contains(query));

        return getAllCourses().stream()
                .filter(matches)
                .toList();
    }

    public int getCourseCount() {
        return courseRepository.count();
    }

    private Course createCourse(
            String code,
            String name,
            List<String> subjects
    ) {
        if (subjects == null || subjects.isEmpty()) {
            throw new ValidationException(
                    "A course must contain at least one subject."
            );
        }

        List<String> cleanedSubjects = new ArrayList<>();

        for (String subject : subjects) {
            cleanedSubjects.add(
                    InputValidator.requireText(subject, "Subject")
            );
        }

        return new Course(
                InputValidator.normalizeId(code, "Course code"),
                InputValidator.requireText(name, "Course name"),
                cleanedSubjects
        );
    }
}
