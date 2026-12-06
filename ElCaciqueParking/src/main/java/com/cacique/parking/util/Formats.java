package com.cacique.parking.util;

import com.cacique.parking.exceptions.InvalidDateException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;


public final class Formats {
    public static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
    public static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
    public static final DateTimeFormatter DATE_TIME_SECONDS =
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss", Locale.ROOT);

    private Formats() { }

    public static String dateTime(LocalDateTime t) {
        return DATE_TIME.format(t);
    }

    public static LocalDateTime parseDateTime(String text) throws InvalidDateException {
        if (text == null || text.isBlank()) {
            throw new InvalidDateException("Debe escribir la fecha y hora (dd/MM/yyyy HH:mm).");
        }
        try {
            return LocalDateTime.parse(text.trim(), DATE_TIME);
        } catch (DateTimeParseException e) {
            throw new InvalidDateException("La fecha y hora '" + text.trim() + "' no es válida. Use el formato dd/MM/yyyy HH:mm.");
        }
    }


    public static String money(long amount) {
        return "$" + String.format(Locale.GERMANY, "%,d", amount);
    }


    public static String kwh(int tenths) {
        return (tenths / 10) + "." + (tenths % 10);
    }

    public static String duration(long minutes) {
        long d = minutes / 1440;
        long h = (minutes % 1440) / 60;
        long m = minutes % 60;
        StringBuilder sb = new StringBuilder();
        if (d > 0) sb.append(d).append(d == 1 ? " día " : " días ");
        sb.append(h).append(" h ").append(m).append(" min (").append(minutes).append(" min en total)");
        return sb.toString();
    }
}
