package com.studentmanagement.repository;

import com.studentmanagement.exception.DuplicateRecordException;
import com.studentmanagement.exception.RecordNotFoundException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public abstract class InMemoryRepository<T, ID>
        implements Repository<T, ID> {

    private final Map<ID, T> records = new LinkedHashMap<>();

    private final String entityName;

    protected InMemoryRepository(String entityName) {
        this.entityName = entityName;
    }

    protected abstract ID getId(T entity);

    @Override
    public void add(T entity) {

        Objects.requireNonNull(entity, "Entity cannot be null.");

        ID id = getId(entity);

        if (records.containsKey(id)) {
            throw new DuplicateRecordException(
                    entityName + " already exists: " + id
            );
        }

        records.put(id, entity);
    }

    @Override
    public void update(T entity) {

        Objects.requireNonNull(entity, "Entity cannot be null.");

        ID id = getId(entity);

        if (!records.containsKey(id)) {
            throw new RecordNotFoundException(
                    entityName + " not found: " + id
            );
        }

        records.put(id, entity);
    }

    @Override
    public Optional<T> findById(ID id) {
        return Optional.ofNullable(records.get(id));
    }

    @Override
    public List<T> findAll() {
        // Return a separate list to protect the repository structure.
        return new ArrayList<>(records.values());
    }

    @Override
    public void deleteById(ID id) {

        if (!records.containsKey(id)) {
            throw new RecordNotFoundException(
                    entityName + " not found: " + id
            );
        }

        records.remove(id);
    }

    @Override
    public boolean existsById(ID id) {
        return records.containsKey(id);
    }

    @Override
    public int count() {
        return records.size();
    }
}
