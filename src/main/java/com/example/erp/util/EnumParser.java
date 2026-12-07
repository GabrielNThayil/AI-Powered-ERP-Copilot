package com.example.erp.util;

import com.example.erp.exception.AppException;

import java.util.Arrays;

/**
 * Turns user-supplied strings (query params, request bodies) into enum values,
 * with a clear 400 error instead of an IllegalArgumentException when the value is unknown.
 */
public final class EnumParser {

    private EnumParser() {
    }

    public static <E extends Enum<E>> E parse(Class<E> type, String value, String field) {
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new AppException("Invalid " + field + ": '" + value + "'. Allowed values: "
                    + Arrays.toString(type.getEnumConstants()));
        }
    }
}
