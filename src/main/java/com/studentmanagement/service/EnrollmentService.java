package com.studentmanagement.service;

import com.studentmanagement.exception.RecordNotFoundException;
import com.studentmanagement.exception.ValidationException;
import com.studentmanagement.model.AcademicResult;
import com.studentmanagement.model.Course;
import com.studentmanagement.model.Enrollment;
import com.studentmanagement.model.Grade;
import com.studentmanagement.model.Student;
import com.studentmanagement.repository.EnrollmentRepository;
import com.studentmanagement.util.InputValidator;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

public class EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final StudentService studentService;
    private final CourseService courseService;

    public EnrollmentService(
            EnrollmentRepository enrollmentRepository,
            StudentService studentService,
            CourseService courseService
    ) {
        this.enrollmentRepository = enrollmentRepository;
        this.studentService = studentService;
        this.courseService = courseService;
    }

    public Enrollment enrollStudent(
            String studentId,
            String courseCode
    ) {
        Student student = studentService.getStudent(studentId);
        Course course = courseService.getCourse(courseCode);

        Enrollment enrollment = new Enrollment(
                student.getId(),
                course.getCode()
        );

        enrollmentRepository.add(enrollment);

        return enrollment;
    }

    public Enrollment getEnrollment(
            String studentId,
            String courseCode
    ) {
        EnrollmentRepository.Key key =
                new EnrollmentRepository.Key(
                        studentId,
                        courseCode
                );

        return enrollmentRepository.findById(key)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Enrollment not found for student "
                                + key.studentId()
                                + " in course "
                                + key.courseCode()
                ));
    }

    public void removeEnrollment(
            String studentId,
            String courseCode
    ) {
        Enrollment enrollment = getEnrollment(
                studentId,
                courseCode
        );

        enrollmentRepository.deleteById(
                new EnrollmentRepository.Key(
                        enrollment.getStudentId(),
                        enrollment.getCourseCode()
                )
        );
    }

    public void recordMark(
            String studentId,
            String courseCode,
            String subject,
            int mark
    ) {
        Enrollment enrollment = getEnrollment(
                studentId,
                courseCode
        );

        Course course = courseService.getCourse(
                enrollment.getCourseCode()
        );

        String validSubject = resolveSubject(course, subject);

        InputValidator.validateMark(mark);

        enrollment.recordMark(validSubject, mark);

        enrollmentRepository.update(enrollment);
    }

    public void removeMark(
            String studentId,
            String courseCode,
            String subject
    ) {
        Enrollment enrollment = getEnrollment(
                studentId,
                courseCode
        );

        Course course = courseService.getCourse(
                enrollment.getCourseCode()
        );

        String validSubject = resolveSubject(course, subject);

        if (!enrollment.getMarks().containsKey(validSubject)) {
            throw new RecordNotFoundException(
                    "No mark recorded for " + validSubject
            );
        }

        enrollment.removeMark(validSubject);

        enrollmentRepository.update(enrollment);
    }

    public boolean isFullyGraded(Enrollment enrollment) {

        Course course = courseService.getCourse(
                enrollment.getCourseCode()
        );

        return enrollment.getMarks().keySet()
                .containsAll(course.getSubjects());
    }

    public Optional<Grade> getFinalGrade(
            String studentId,
            String courseCode
    ) {
        Enrollment enrollment = getEnrollment(
                studentId,
                courseCode
        );

        return switch (resolveAcademicResult(enrollment)) {
            case AcademicResult.Completed completed -> Optional.of(completed.grade());
            case AcademicResult.Failed failed -> Optional.of(failed.grade());
            case AcademicResult.Pending pending -> Optional.empty();
        };
    }

    public AcademicResult resolveAcademicResult(Enrollment enrollment) {

        Course course = courseService.getCourse(enrollment.getCourseCode());
        int recorded = enrollment.getRecordedSubjectCount();
        int total = course.getSubjectCount();

        if (!isFullyGraded(enrollment)) {
            return new AcademicResult.Pending(
                    enrollment.getStudentId(),
                    enrollment.getCourseCode(),
                    recorded,
                    total,
                    enrollment.getAverageMarks()
            );
        }

        double average = enrollment.getAverageMarks().orElseThrow();

        if (enrollment.hasFailedSubject()) {
            return new AcademicResult.Failed(
                    enrollment.getStudentId(),
                    enrollment.getCourseCode(),
                    recorded,
                    total,
                    average
            );
        }

        return new AcademicResult.Completed(
                enrollment.getStudentId(),
                enrollment.getCourseCode(),
                recorded,
                total,
                average,
                Grade.fromMarks(average)
        );
    }

    public List<Enrollment> getStudentEnrollments(String studentId) {

        Student student = studentService.getStudent(studentId);

        return enrollmentRepository.findByStudentId(
                student.getId()
        );
    }

    public List<Enrollment> getCourseEnrollments(String courseCode) {

        Course course = courseService.getCourse(courseCode);

        return enrollmentRepository.findByCourseCode(
                course.getCode()
        );
    }

    public List<Enrollment> getAllEnrollments() {
        return enrollmentRepository.findAll();
    }

    public int getEnrollmentCount() {
        return enrollmentRepository.count();
    }

    private String resolveSubject(Course course, String subject) {

        String requestedSubject = InputValidator.requireText(
                subject,
                "Subject"
        );

        return course.getSubjects().stream()
                .filter(courseSubject ->
                        courseSubject.equalsIgnoreCase(requestedSubject))
                .findFirst()
                .orElseThrow(() -> new ValidationException(
                        "Subject does not belong to course "
                                + course.getCode() + ": " + requestedSubject
                ));
    }
}
