package com.studentmanagement.repository;

import com.studentmanagement.model.FeeAccount;

public class FeeRepository
        extends InMemoryRepository<FeeAccount, String> {

    public FeeRepository() {
        super("Fee account");
    }

    @Override
    protected String getId(FeeAccount account) {
        return account.getStudentId();
    }
}
