package com.studentmanagement.model;

public enum Grade {

    A_PLUS("A+", "Outstanding"),
    A("A", "Excellent"),
    B("B", "Very Good"),
    C("C", "Good"),
    D("D", "Pass"),
    F("F", "Fail");

    private final String symbol;
    private final String description;

    Grade(String symbol, String description) {
        this.symbol = symbol;
        this.description = description;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getDescription() {
        return description;
    }

    public static Grade fromMarks(double marks) {

        if (!Double.isFinite(marks) || marks < 0 || marks > 100) {
            throw new IllegalArgumentException(
                    "Marks must be between 0 and 100."
            );
        }

        if (marks >= 90) {
            return A_PLUS;
        }

        if (marks >= 80) {
            return A;
        }

        if (marks >= 70) {
            return B;
        }

        if (marks >= 60) {
            return C;
        }

        if (marks >= 50) {
            return D;
        }

        return F;
    }

    @Override
    public String toString() {
        return symbol;
    }
}