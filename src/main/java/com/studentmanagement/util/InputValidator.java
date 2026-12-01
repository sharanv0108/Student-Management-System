package com.studentmanagement.util;

import com.studentmanagement.exception.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.regex.Pattern;

public final class InputValidator {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private static final DateTimeFormatter ISO_DATE =
            DateTimeFormatter.ISO_LOCAL_DATE
                    .withResolverStyle(ResolverStyle.STRICT);

    private InputValidator() {
    }

    public static String requireText(String value, String fieldName) {

        if (value == null || value.isBlank()) {
            throw new ValidationException(
                    fieldName + " cannot be empty."
            );
        }

        if (value.contains("\n") || value.contains("\r")) {
            throw new ValidationException(
                    fieldName + " must be a single line."
            );
        }

        return value.trim();
    }

    public static String normalizeId(String value, String fieldName) {

        return requireText(value, fieldName)
                .toUpperCase(Locale.ROOT);
    }

    public static String validateEmail(String email) {

        String cleanedEmail = requireText(email, "Email");

        if (!EMAIL_PATTERN.matcher(cleanedEmail).matches()) {
            throw new ValidationException("Invalid email address.");
        }

        return cleanedEmail;
    }

    public static int validateYear(int year) {

        if (year < 1 || year > 4) {
            throw new ValidationException(
                    "Academic year must be between 1 and 4."
            );
        }

        return year;
    }

    public static int validateMark(int mark) {

        if (mark < 0 || mark > 100) {
            throw new ValidationException(
                    "Marks must be between 0 and 100."
            );
        }

        return mark;
    }

    public static LocalDate validateAdmissionDate(
            LocalDate admissionDate,
            LocalDate referenceDate
    ) {

        if (admissionDate == null) {
            throw new ValidationException("Admission date cannot be empty.");
        }

        if (admissionDate.isAfter(referenceDate)) {
            throw new ValidationException(
                    "Admission date cannot be in the future."
            );
        }

        if (admissionDate.isBefore(LocalDate.of(1970, 1, 1))) {
            throw new ValidationException(
                    "Admission date is unrealistically early."
            );
        }

        return admissionDate;
    }

    public static LocalDate parseAdmissionDate(String value) {

        String cleaned = requireText(value, "Admission date");

        try {
            return LocalDate.parse(cleaned, ISO_DATE);
        } catch (DateTimeParseException e) {
            throw new ValidationException(
                    "Admission date must use ISO format YYYY-MM-DD."
            );
        }
    }

    public static BigDecimal parseMoney(String value, String fieldName) {

        String cleaned = requireText(value, fieldName);

        try {
            return new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            throw new ValidationException(
                    fieldName + " must be a valid decimal amount."
            );
        }
    }
}
