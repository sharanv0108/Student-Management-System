package com.studentmanagement.repository;

import com.studentmanagement.model.Student;

public class StudentRepository
        extends InMemoryRepository<Student, String> {

    public StudentRepository() {
        super("Student");
    }

    @Override
    protected String getId(Student student) {
        return student.getId();
    }
}
