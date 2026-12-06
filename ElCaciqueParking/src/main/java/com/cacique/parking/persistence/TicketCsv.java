package com.cacique.parking.persistence;

import com.cacique.parking.exceptions.InvalidDateException;
import com.cacique.parking.exceptions.InvalidLineException;
import com.cacique.parking.exceptions.ParkingException;
import com.cacique.parking.model.TicketStatus;
import com.cacique.parking.model.Ticket;
import com.cacique.parking.model.VehicleType;
import com.cacique.parking.model.Vehicle;
import com.cacique.parking.util.Formats;

import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


public final class TicketCsv {
    public static final String HEADER = "ID;PLACA;TIPO;ELECTRICO;INGRESO;SALIDA;KWH;VALOR;ESTADO";
    private static final Pattern ID_PATTERN = Pattern.compile("^T-([0-9]{4,15})$");
    private static final Pattern KWH_PATTERN = Pattern.compile("^[0-9]{1,3}\\.[0-9]$");
    private static final Pattern INTEGER_PATTERN = Pattern.compile("^[0-9]{1,15}$");
    private static final Pattern LEADING_ID_PATTERN = Pattern.compile("^\\s*T-([0-9]{1,15})\\s*;");

    private TicketCsv() { }


    public static long extractReceiptNumber(String line) {
        Matcher m = LEADING_ID_PATTERN.matcher(line);
        return m.find() ? Long.parseLong(m.group(1)) : -1;
    }

    public static String serialize(Ticket t) {
        Vehicle v = t.getVehicle();
        String exitTime;
        String kwh;
        String amount;
        switch (t.getStatus()) {
            case ACTIVE -> { exitTime = "-"; kwh = "-"; amount = "-"; }
            case VOIDED -> { exitTime = Formats.dateTime(t.getExitTime()); kwh = "0.0"; amount = "0"; }
            default -> { exitTime = Formats.dateTime(t.getExitTime()); kwh = Formats.kwh(t.getKwhTenths()); amount = Long.toString(t.getAmount()); }
        }
        return String.join(";", t.getId(), v.getPlate().getValue(), v.getType().fileLabel(), v.isElectric() ? "S" : "N",
                Formats.dateTime(t.getEntryTime()), exitTime, kwh, amount, t.getStatus().fileLabel());
    }

    public static Ticket parseLine(String line) throws InvalidLineException {
        String[] c = line.split(";", -1);
        if (c.length != 9) {
            throw new InvalidLineException("se esperaban 9 campos y hay " + c.length);
        }
        for (int i = 0; i < c.length; i++) c[i] = c[i].trim();

        if (!ID_PATTERN.matcher(c[0]).matches()) {
            throw new InvalidLineException("ID inválido '" + c[0] + "' (se esperaba T-0001)");
        }
        VehicleType type;
        try {
            type = VehicleType.fromFileLabel(c[2]);
        } catch (IllegalArgumentException e) {
            throw new InvalidLineException("TIPO inválido '" + c[2] + "'");
        }
        boolean electric;
        if (c[3].equals("S")) electric = true;
        else if (c[3].equals("N")) electric = false;
        else throw new InvalidLineException("ELECTRICO inválido '" + c[3] + "' (debe ser S o N)");

        TicketStatus status;
        try {
            status = TicketStatus.fromFileLabel(c[8]);
        } catch (IllegalArgumentException e) {
            throw new InvalidLineException("ESTADO inválido '" + c[8] + "'");
        }

        Vehicle vehicle;
        try {
            vehicle = Vehicle.create(type, c[1], electric);
        } catch (ParkingException e) {
            throw new InvalidLineException(e.getMessage());
        }

        LocalDateTime entryTime = date(c[4], "INGRESO");

        switch (status) {
            case ACTIVE -> {
                if (!c[5].equals("-") || !c[6].equals("-") || !c[7].equals("-")) {
                    throw new InvalidLineException("un registro ACTIVO debe tener '-' en SALIDA, KWH y VALOR");
                }
                return Ticket.rebuild(c[0], vehicle, entryTime, null, 0, 0, TicketStatus.ACTIVE);
            }
            case VOIDED -> {
                LocalDateTime moment = date(c[5], "SALIDA");
                if (moment.isBefore(entryTime)) {
                    throw new InvalidLineException("la anulación es anterior al ingreso");
                }
                if (!c[6].equals("0.0") || !c[7].equals("0")) {
                    throw new InvalidLineException("un registro ANULADO debe tener KWH 0.0 y VALOR 0");
                }
                return Ticket.rebuild(c[0], vehicle, entryTime, moment, 0, 0, TicketStatus.VOIDED);
            }
            default -> {
                LocalDateTime exitTime = date(c[5], "SALIDA");
                if (exitTime.isBefore(entryTime)) {
                    throw new InvalidLineException("la salida es anterior al ingreso");
                }
                if (!KWH_PATTERN.matcher(c[6]).matches()) {
                    throw new InvalidLineException("KWH inválido '" + c[6] + "' (un decimal con punto, ej. 12.5)");
                }
                int tenths = Integer.parseInt(c[6].replace(".", ""));
                if (tenths > 800) {
                    throw new InvalidLineException("KWH mayor a 80");
                }
                if (tenths > 0 && !electric) {
                    throw new InvalidLineException("un vehículo no eléctrico no puede tener kWh");
                }
                if (!INTEGER_PATTERN.matcher(c[7]).matches()) {
                    throw new InvalidLineException("VALOR inválido '" + c[7] + "'");
                }
                return Ticket.rebuild(c[0], vehicle, entryTime, exitTime, tenths, Long.parseLong(c[7]), TicketStatus.CLOSED);
            }
        }
    }

    private static LocalDateTime date(String text, String field) throws InvalidLineException {
        try {
            return Formats.parseDateTime(text);
        } catch (InvalidDateException e) {
            throw new InvalidLineException("fecha inválida en " + field + ": '" + text + "'");
        }
    }
}
