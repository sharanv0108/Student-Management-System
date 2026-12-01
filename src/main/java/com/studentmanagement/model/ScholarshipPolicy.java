package com.studentmanagement.model;

import java.math.BigDecimal;

/**
 * Deterministic scholarship rules based on completed academic performance.
 *
 * Eligibility requires:
 * - at least one enrollment
 * - every enrollment fully graded
 * - no failing course grades
 * - subject-weighted overall average at or above the minimum threshold
 *
 * Eligible students receive a fixed percentage discount on remaining assigned fees.
 */
public final class ScholarshipPolicy {

    public static final BigDecimal MINIMUM_OVERALL_AVERAGE =
            new BigDecimal("80.00");

    public static final BigDecimal DISCOUNT_PERCENT =
            new BigDecimal("25.00");

    public static final int MINIMUM_COMPLETED_COURSES = 1;

    private ScholarshipPolicy() {
    }
}
