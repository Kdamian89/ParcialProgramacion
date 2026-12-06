package com.cacique.parking.model;

import com.cacique.parking.exceptions.InvalidLicensePlateException;

import java.util.regex.Pattern;


public final class LicensePlate {
    private final String value;

    private LicensePlate(String value) {
        this.value = value;
    }


    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (Character.isWhitespace(c) || Character.isSpaceChar(c) || c == '-') {
                continue;
            }
            if (c >= 'a' && c <= 'z') {
                c = (char) (c - 'a' + 'A');
            }
            sb.append(c);
        }
        return sb.toString();
    }

    public static LicensePlate of(String text, Pattern pattern, String expectedFormat) throws InvalidLicensePlateException {
        String normalized = normalize(text);
        if (normalized.isEmpty()) {
            throw new InvalidLicensePlateException("Debe escribir la placa.");
        }
        if (!pattern.matcher(normalized).matches()) {
            throw new InvalidLicensePlateException("La placa '" + text.trim() + "' no es válida. Formato esperado: " + expectedFormat + ".");
        }
        return new LicensePlate(normalized);
    }

    public String getValue() { return value; }

    @Override
    public boolean equals(Object o) {
        return o instanceof LicensePlate p && p.value.equals(value);
    }

    @Override
    public int hashCode() { return value.hashCode(); }

    @Override
    public String toString() { return value; }
}
