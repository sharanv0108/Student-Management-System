package com.studentmanagement.repository;

import com.studentmanagement.model.Course;

public class CourseRepository
        extends InMemoryRepository<Course, String> {

    public CourseRepository() {
        super("Course");
    }

    @Override
    protected String getId(Course course) {
        return course.getCode();
    }
}
