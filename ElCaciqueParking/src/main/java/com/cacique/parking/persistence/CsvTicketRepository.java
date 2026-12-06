package com.cacique.parking.persistence;

import com.cacique.parking.exceptions.FileAccessException;
import com.cacique.parking.exceptions.InvalidLineException;
import com.cacique.parking.model.SpotGroup;
import com.cacique.parking.model.Ticket;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;


public class CsvTicketRepository implements TicketRepository {
    private final Path folder;
    private final Path file;
    private final Path sequenceFile;
    private final ErrorLog log;

    public CsvTicketRepository(Path folder) {
        this.folder = folder;
        this.file = folder.resolve("tickets.csv");
        this.sequenceFile = folder.resolve("consecutivo.txt");
        this.log = new ErrorLog(folder.resolve("errores.log"));
    }

    @Override
    public LoadResult load() throws FileAccessException {
        List<String> warnings = new ArrayList<>();
        List<Ticket> tickets = new ArrayList<>();
        long highest = 0;
        try {
            Files.createDirectories(folder);
            if (!Files.exists(file)) {
                writeFile(List.of());
                return new LoadResult(tickets, warnings, 0);
            }
            String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            if (text.startsWith("\uFEFF")) text = text.substring(1);
            String[] lines = text.split("\r\n|\n|\r", -1);

            // 1) Encabezado: primera línea que no sea vacía ni comentario.
            boolean headerSeen = false;
            for (int i = 0; i < lines.length; i++) {
                String l = lines[i];
                if (isBlankOrComment(l)) continue;
                long n = TicketCsv.extractReceiptNumber(l);
                if (n > highest) highest = n;
                if (!headerSeen) {
                    if (!l.equals(TicketCsv.HEADER)) {
                        // Archivo inválido: se conserva renombrado y se empieza uno nuevo.
                        highest = Math.max(highest, highestReceipt(lines));
                        Path target = renameInvalid();
                        writeFile(List.of());
                        warnings.add("El archivo tickets.csv tenía un encabezado distinto al requerido. "
                                + "Se guardó como " + target.getFileName() + " y se empezó un archivo nuevo.");
                        return new LoadResult(new ArrayList<>(), warnings, highest);
                    }
                    headerSeen = true;
                    continue;
                }
                // 2) Líneas de datos
                int lineNumber = i + 1;
                try {
                    Ticket t = TicketCsv.parseLine(l);
                    validateAgainstLoaded(t, tickets);
                    tickets.add(t);
                } catch (InvalidLineException e) {
                    log.logError("tickets.csv", lineNumber, e.getMessage());
                    warnings.add("Línea " + lineNumber + " descartada: " + e.getMessage());
                }
            }
            if (!warnings.isEmpty()) {
                warnings.add(0, "Se descartaron " + warnings.size() + " línea(s) dañada(s) de tickets.csv (ver datos/errores.log).");
            }
            return new LoadResult(tickets, warnings, highest);
        } catch (IOException e) {
            throw new FileAccessException("No se pudo leer " + file + ": " + e.getMessage(), e);
        }
    }

    @Override
    public void save(Collection<Ticket> tickets) throws FileAccessException {
        try {
            Files.createDirectories(folder);
            List<String> lines = new ArrayList<>();
            for (Ticket t : tickets) lines.add(TicketCsv.serialize(t));
            writeFile(lines);
        } catch (IOException e) {
            throw new FileAccessException("No se pudo guardar " + file + ": " + e.getMessage(), e);
        }
    }

    @Override
    public long readSequence() {
        try {
            if (Files.exists(sequenceFile)) {
                return Long.parseLong(Files.readString(sequenceFile, StandardCharsets.UTF_8).trim());
            }
        } catch (IOException | NumberFormatException e) {
            // Si el archivo está dañado se recupera con el mayor ID visto en tickets.csv.
        }
        return 0;
    }

    @Override
    public void saveSequence(long number) throws FileAccessException {
        try {
            Files.createDirectories(folder);
            writeAtomically(sequenceFile, Long.toString(number));
        } catch (IOException e) {
            throw new FileAccessException("No se pudo guardar el consecutivo de recibos: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------ internos

    private static boolean isBlankOrComment(String l) {
        String s = l.strip();
        return s.isEmpty() || s.startsWith("#");
    }

    private static long highestReceipt(String[] lines) {
        long highest = 0;
        for (String l : lines) highest = Math.max(highest, TicketCsv.extractReceiptNumber(l));
        return highest;
    }

    private void validateAgainstLoaded(Ticket newTicket, List<Ticket> loaded) throws InvalidLineException {
        int occupiedInGroup = 0;
        for (Ticket t : loaded) {
            if (t.getId().equals(newTicket.getId())) {
                throw new InvalidLineException("ID duplicado " + newTicket.getId());
            }
            if (newTicket.isActive() && t.isActive()) {
                if (t.getVehicle().getPlate().equals(newTicket.getVehicle().getPlate())) {
                    throw new InvalidLineException("la placa " + newTicket.getVehicle().getPlate() + " ya figura adentro");
                }
                if (t.getVehicle().getSpotGroup() == newTicket.getVehicle().getSpotGroup()) occupiedInGroup++;
            }
        }
        SpotGroup g = newTicket.getVehicle().getSpotGroup();
        if (newTicket.isActive() && occupiedInGroup >= g.getCapacity()) {
            throw new InvalidLineException("supera los " + g.getCapacity() + " puestos de " + g.getDisplayName());
        }
    }

    private Path renameInvalid() throws IOException {
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmss", Locale.ROOT).format(LocalDateTime.now());
        Path target = folder.resolve("tickets_invalido_" + timestamp + ".csv");
        int suffix = 1;
        while (Files.exists(target)) {
            target = folder.resolve("tickets_invalido_" + timestamp + "_" + suffix++ + ".csv");
        }
        return Files.move(file, target);
    }

    private void writeFile(List<String> dataLines) throws IOException {
        StringBuilder sb = new StringBuilder(TicketCsv.HEADER).append(System.lineSeparator());
        for (String l : dataLines) sb.append(l).append(System.lineSeparator());
        writeAtomically(file, sb.toString());
    }


    private void writeAtomically(Path target, String content) throws IOException {
        Path tempFile = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(tempFile, content, StandardCharsets.UTF_8);
        try {
            Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
