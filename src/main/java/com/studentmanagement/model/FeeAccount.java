package com.studentmanagement.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Objects;

public final class FeeAccount {

    public static final int MONEY_SCALE = 2;
    public static final RoundingMode MONEY_ROUNDING = RoundingMode.HALF_UP;

    private final String studentId;
    private BigDecimal totalAssigned;
    private BigDecimal amountPaid;

    public FeeAccount(String studentId) {
        this(studentId, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public FeeAccount(
            String studentId,
            BigDecimal totalAssigned,
            BigDecimal amountPaid
    ) {
        if (studentId == null || studentId.isBlank()) {
            throw new IllegalArgumentException("Student ID cannot be empty.");
        }

        this.studentId = studentId.trim().toUpperCase(Locale.ROOT);
        this.totalAssigned = normalizeMoney(totalAssigned, "Total assigned fees");
        this.amountPaid = normalizeMoney(amountPaid, "Amount paid");

        if (this.amountPaid.compareTo(this.totalAssigned) > 0) {
            throw new IllegalArgumentException(
                    "Amount paid cannot exceed total assigned fees."
            );
        }
    }

    public String getStudentId() {
        return studentId;
    }

    public BigDecimal getTotalAssigned() {
        return totalAssigned;
    }

    public BigDecimal getAmountPaid() {
        return amountPaid;
    }

    public BigDecimal getOutstandingBalance() {
        return totalAssigned.subtract(amountPaid).setScale(MONEY_SCALE, MONEY_ROUNDING);
    }

    public boolean isFullyPaid() {
        return totalAssigned.compareTo(BigDecimal.ZERO) > 0
                && getOutstandingBalance().compareTo(BigDecimal.ZERO) == 0;
    }

    public boolean isPartiallyPaid() {
        return amountPaid.compareTo(BigDecimal.ZERO) > 0
                && getOutstandingBalance().compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isUnpaid() {
        return amountPaid.compareTo(BigDecimal.ZERO) == 0
                && totalAssigned.compareTo(BigDecimal.ZERO) > 0;
    }

    public void assignFees(BigDecimal amount) {
        BigDecimal normalized = normalizeMoney(amount, "Assigned fees");

        if (normalized.compareTo(amountPaid) < 0) {
            throw new IllegalArgumentException(
                    "Assigned fees cannot be less than amount already paid."
            );
        }

        this.totalAssigned = normalized;
    }

    public void recordPayment(BigDecimal payment) {
        BigDecimal normalized = normalizeMoney(payment, "Payment");

        if (normalized.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment must be greater than zero.");
        }

        BigDecimal updated = amountPaid.add(normalized)
                .setScale(MONEY_SCALE, MONEY_ROUNDING);

        if (updated.compareTo(totalAssigned) > 0) {
            throw new IllegalArgumentException(
                    "Payment exceeds outstanding balance."
            );
        }

        this.amountPaid = updated;
    }

    public void applyScholarshipDiscount(BigDecimal discountPercent) {
        BigDecimal percent = normalizePercent(discountPercent);

        if (percent.compareTo(BigDecimal.ZERO) < 0
                || percent.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException(
                    "Discount percent must be between 0 and 100."
            );
        }

        BigDecimal multiplier = BigDecimal.ONE.subtract(
                percent.divide(new BigDecimal("100"), 8, MONEY_ROUNDING)
        );

        BigDecimal discounted = totalAssigned.multiply(multiplier)
                .setScale(MONEY_SCALE, MONEY_ROUNDING);

        if (discounted.compareTo(amountPaid) < 0) {
            throw new IllegalArgumentException(
                    "Scholarship discount would reduce fees below amount paid."
            );
        }

        this.totalAssigned = discounted;
    }

    public FeeAccount copy() {
        return new FeeAccount(studentId, totalAssigned, amountPaid);
    }

    public static BigDecimal normalizeMoney(BigDecimal amount, String fieldName) {

        if (amount == null) {
            throw new IllegalArgumentException(fieldName + " cannot be null.");
        }

        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    fieldName + " cannot be negative."
            );
        }

        return amount.setScale(MONEY_SCALE, MONEY_ROUNDING);
    }

    private static BigDecimal normalizePercent(BigDecimal percent) {

        if (percent == null) {
            throw new IllegalArgumentException("Discount percent cannot be null.");
        }

        return percent.setScale(MONEY_SCALE, MONEY_ROUNDING);
    }

    @Override
    public boolean equals(Object object) {

        if (this == object) {
            return true;
        }

        if (!(object instanceof FeeAccount other)) {
            return false;
        }

        return studentId.equals(other.studentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(studentId);
    }

    @Override
    public String toString() {
        return String.format(
                "%-12s assigned=%s paid=%s outstanding=%s",
                studentId,
                totalAssigned,
                amountPaid,
                getOutstandingBalance()
        );
    }
}
