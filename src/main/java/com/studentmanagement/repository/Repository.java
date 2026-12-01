package com.studentmanagement.repository;

import java.util.List;
import java.util.Optional;

public interface Repository<T, ID> {

    void add(T entity);

    void update(T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    void deleteById(ID id);

    boolean existsById(ID id);

    int count();
}
