package com.cacique.parking.service;

import com.cacique.parking.exceptions.*;
import com.cacique.parking.model.*;
import com.cacique.parking.persistence.ClosingRepository;
import com.cacique.parking.persistence.TicketRepository;
import com.cacique.parking.persistence.LoadResult;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;


public class ParkingService {
    private static final Pattern KWH_FORMAT = Pattern.compile("^[0-9]+([.,][0-9])?$");
    private static final int MAX_KWH_TENTHS = 800;

    private final TicketRepository ticketRepository;
    private final ClosingRepository closingRepository;
    private final FeeCalculator calculator = new FeeCalculator();

    private Map<String, Ticket> tickets = new LinkedHashMap<>();
    private long lastSequence;
    private final List<String> loadWarnings;

    public ParkingService(TicketRepository ticketRepository, ClosingRepository closingRepository) throws FileAccessException {
        this.ticketRepository = ticketRepository;
        this.closingRepository = closingRepository;
        LoadResult loadResult = ticketRepository.load();
        for (Ticket t : loadResult.tickets()) {
            tickets.put(t.getId(), t);
        }
        long saved = ticketRepository.readSequence();
        this.lastSequence = Math.max(saved, loadResult.highestSequence());
        if (lastSequence > saved) {
            ticketRepository.saveSequence(lastSequence);
        }
        this.loadWarnings = loadResult.warnings();
    }

    public List<String> getLoadWarnings() {
        return loadWarnings;
    }



    public List<Ticket> vehiclesInside() {
        List<Ticket> result = new ArrayList<>();
        for (Ticket t : tickets.values()) {
            if (t.isActive()) result.add(t);
        }
        result.sort(Comparator.comparing(Ticket::getEntryTime).thenComparing(Ticket::getId));
        return result;
    }

    public int occupiedSpots(SpotGroup group) {
        int n = 0;
        for (Ticket t : tickets.values()) {
            if (t.isActive() && t.getVehicle().getSpotGroup() == group) n++;
        }
        return n;
    }

    public int freeSpots(SpotGroup group) {
        return group.getCapacity() - occupiedSpots(group);
    }


    public Optional<Ticket> findActive(String plateText) {
        String normalized = LicensePlate.normalize(plateText);
        for (Ticket t : tickets.values()) {
            if (t.isActive() && t.getVehicle().getPlate().getValue().equals(normalized)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }



    public Ticket registerEntry(VehicleType type, String plateText, boolean electric, LocalDateTime entryTime)
            throws ParkingException {
        if (entryTime == null) {
            throw new InvalidDateException("Debe indicar la fecha y hora de entrada.");
        }
        // Una camioneta eléctrica se cobra como camioneta normal: no recibe convenio.
        boolean agreement = electric && type != VehicleType.PICKUP;
        Vehicle vehicle = Vehicle.create(type, plateText, agreement);

        if (findActive(vehicle.getPlate().getValue()).isPresent()) {
            throw new DuplicateVehicleException("El vehículo " + vehicle.getPlate() + " ya está adentro del parqueadero.");
        }
        SpotGroup group = vehicle.getSpotGroup();
        if (freeSpots(group) <= 0) {
            throw new NoSpotsAvailableException("No quedan puestos libres para " + group.getDisplayName() + " (" + group.getCapacity() + " en total).");
        }

        // El consecutivo se guarda ANTES que el ticket: aunque algo falle después, el número no se reutiliza.
        long number = lastSequence + 1;
        ticketRepository.saveSequence(number);
        lastSequence = number;

        Ticket newTicket = Ticket.newTicket(String.format("T-%04d", number), vehicle, entryTime);
        Map<String, Ticket> copy = new LinkedHashMap<>(tickets);
        copy.put(newTicket.getId(), newTicket);
        persist(copy);
        return newTicket;
    }




    public Bill calculateExit(String plateText, LocalDateTime exitTime, String kwhText) throws ParkingException {
        Ticket t = activeTicketOrFail(plateText);
        if (exitTime == null) {
            throw new InvalidDateException("Debe indicar la fecha y hora de salida.");
        }
        if (exitTime.isBefore(t.getEntryTime())) {
            throw new InvalidDateException("La salida (" + com.cacique.parking.util.Formats.dateTime(exitTime)
                    + ") no puede ser anterior a la entrada (" + com.cacique.parking.util.Formats.dateTime(t.getEntryTime()) + ").");
        }
        int tenths = parseKwh(kwhText, t.getVehicle().isElectric());
        return calculator.calculate(t, exitTime, tenths);
    }

    public Bill registerExit(String plateText, LocalDateTime exitTime, String kwhText) throws ParkingException {
        Bill cuenta = calculateExit(plateText, exitTime, kwhText);
        Ticket closed = tickets.get(cuenta.receipt()).close(exitTime, cuenta.kwhTenths(), cuenta.total());
        Map<String, Ticket> copy = new LinkedHashMap<>(tickets);
        copy.put(closed.getId(), closed);
        persist(copy);
        return cuenta;
    }



    public Ticket voidTicket(String plateText, LocalDateTime moment) throws ParkingException {
        Ticket t = activeTicketOrFail(plateText);
        if (moment == null) {
            throw new InvalidDateException("Debe indicar la fecha y hora de la anulación.");
        }
        if (moment.isBefore(t.getEntryTime())) {
            throw new InvalidDateException("La anulación no puede ser anterior a la entrada.");
        }
        Ticket voided = t.voidTicket(moment);
        Map<String, Ticket> copy = new LinkedHashMap<>(tickets);
        copy.put(voided.getId(), voided);
        persist(copy);
        return voided;
    }



    public CashClosing calculateClosing(LocalDate date) {
        EnumMap<VehicleType, int[]> quantities = new EnumMap<>(VehicleType.class);
        EnumMap<VehicleType, long[]> amounts = new EnumMap<>(VehicleType.class);
        for (VehicleType vehicleType : VehicleType.values()) {
            quantities.put(vehicleType, new int[1]);
            amounts.put(vehicleType, new long[1]);
        }
        int totalKwh = 0;
        int totalQuantity = 0;
        long totalAmount = 0;
        for (Ticket t : tickets.values()) {
            if (t.getStatus() != TicketStatus.CLOSED || !t.getExitTime().toLocalDate().equals(date)) {
                continue; // cuenta por día de salida; los anulados no cuentan
            }
            VehicleType vehicleType = t.getVehicle().getType();
            quantities.get(vehicleType)[0]++;
            amounts.get(vehicleType)[0] += t.getAmount();
            totalKwh += t.getKwhTenths();
            totalQuantity++;
            totalAmount += t.getAmount();
        }
        Map<VehicleType, CashClosing.Summary> summary = new EnumMap<>(VehicleType.class);
        for (VehicleType vehicleType : VehicleType.values()) {
            summary.put(vehicleType, new CashClosing.Summary(quantities.get(vehicleType)[0], amounts.get(vehicleType)[0]));
        }
        return new CashClosing(date, summary, totalKwh, FeeCalculator.energyAmount(totalKwh), totalQuantity, totalAmount);
    }

    public Path generateClosing(LocalDate date) throws ParkingException {
        if (date == null) {
            throw new InvalidDateException("Debe elegir el día del cierre de caja.");
        }
        return closingRepository.save(calculateClosing(date));
    }



    private Ticket activeTicketOrFail(String plateText) throws ParkingException {
        String normalized = LicensePlate.normalize(plateText);
        if (normalized.isEmpty()) {
            throw new InvalidLicensePlateException("Debe escribir la placa.");
        }
        return findActive(normalized).orElseThrow(() ->
                new VehicleNotFoundException("El vehículo con placa " + normalized + " no está adentro del parqueadero."));
    }


    int parseKwh(String text, boolean electric) throws InvalidEnergyException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            return 0;
        }
        if (!KWH_FORMAT.matcher(t).matches()) {
            throw new InvalidEnergyException("Los kWh '" + t + "' no son válidos. Escriba un número positivo con un decimal como máximo (ej. 12.5 o 12,5).");
        }
        String[] parts = t.replace(',', '.').split("\\.");
        int tenths = Integer.parseInt(parts[0].length() > 6 ? "999999" : parts[0]) * 10
                + (parts.length > 1 ? Integer.parseInt(parts[1]) : 0);
        if (tenths > MAX_KWH_TENTHS) {
            throw new InvalidEnergyException("Nadie puede cargar más de 80 kWh.");
        }
        if (tenths > 0 && !electric) {
            throw new InvalidEnergyException("Un vehículo que no es eléctrico no puede tener kWh.");
        }
        return tenths;
    }

    private void persist(Map<String, Ticket> newState) throws FileAccessException {
        ticketRepository.save(newState.values());
        this.tickets = newState; // solo se adopta el cambio si el archivo quedó escrito
    }
}
