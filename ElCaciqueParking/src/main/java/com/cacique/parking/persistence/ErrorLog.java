package com.cacique.parking.persistence;

import com.cacique.parking.util.Formats;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;


public class ErrorLog {
    private final Path file;

    public ErrorLog(Path file) {
        this.file = file;
    }

    public void logError(String fileName, int lineNumber, String reason) {
        String line = "[" + Formats.DATE_TIME_SECONDS.format(LocalDateTime.now()) + "] "
                + fileName + " línea " + lineNumber + ": " + reason + System.lineSeparator();
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(file, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            // El log nunca debe tumbar la aplicación.
            System.err.println("No se pudo escribir errores.log: " + e.getMessage());
        }
    }
}
