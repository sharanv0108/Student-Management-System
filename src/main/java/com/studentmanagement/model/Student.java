package com.studentmanagement.model;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public class Student extends Person implements Comparable<Student> {

    private final String id;
    private final String department;
    private final int year;
    private final Optional<LocalDate> admissionDate;

    public Student(
            String id,
            String name,
            String email,
            String department,
            int year
    ) {
        this(id, name, email, department, year, Optional.empty());
    }

    public Student(
            String id,
            String name,
            String email,
            String department,
            int year,
            LocalDate admissionDate
    ) {
        this(
                id,
                name,
                email,
                department,
                year,
                Optional.ofNullable(admissionDate)
        );
    }

    public Student(
            String id,
            String name,
            String email,
            String department,
            int year,
            Optional<LocalDate> admissionDate
    ) {
        super(name, email);

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Student ID cannot be empty.");
        }

        if (department == null || department.isBlank()) {
            throw new IllegalArgumentException("Department cannot be empty.");
        }

        if (year < 1 || year > 4) {
            throw new IllegalArgumentException("Year must be between 1 and 4.");
        }

        Optional<LocalDate> normalizedAdmission = admissionDate == null
                ? Optional.empty()
                : admissionDate;

        if (normalizedAdmission.isPresent()
                && normalizedAdmission.orElseThrow().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Admission date cannot be in the future."
            );
        }

        this.id = id.trim().toUpperCase(Locale.ROOT);
        this.department = department.trim().toUpperCase(Locale.ROOT);
        this.year = year;
        this.admissionDate = normalizedAdmission;
    }

    public String getId() {
        return id;
    }

    public String getDepartment() {
        return department;
    }

    public int getYear() {
        return year;
    }

    public Optional<LocalDate> getAdmissionDate() {
        return admissionDate;
    }

    public boolean hasAdmissionDate() {
        return admissionDate.isPresent();
    }

    @Override
    public String getRole() {
        return "Student";
    }

    @Override
    public int compareTo(Student other) {
        return id.compareTo(other.id);
    }

    @Override
    public boolean equals(Object object) {

        if (this == object) {
            return true;
        }

        if (!(object instanceof Student other)) {
            return false;
        }

        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format(
                "%-12s %-25s %-30s %-10s %d",
                id,
                getName(),
                getEmail(),
                department,
                year
        );
    }
}
