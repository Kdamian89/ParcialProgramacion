package com.cacique.parking.model;

import java.time.LocalDateTime;


public final class Ticket {
    private final String id;
    private final Vehicle vehicle;
    private final LocalDateTime entryTime;
    private final LocalDateTime exitTime;
    private final int kwhTenths;
    private final long amount;
    private final TicketStatus status;

    private Ticket(String id, Vehicle vehicle, LocalDateTime entryTime, LocalDateTime exitTime,
                   int kwhTenths, long amount, TicketStatus status) {
        this.id = id;
        this.vehicle = vehicle;
        this.entryTime = entryTime;
        this.exitTime = exitTime;
        this.kwhTenths = kwhTenths;
        this.amount = amount;
        this.status = status;
    }

    public static Ticket newTicket(String id, Vehicle vehicle, LocalDateTime entryTime) {
        return new Ticket(id, vehicle, entryTime, null, 0, 0, TicketStatus.ACTIVE);
    }

    /** Reconstruye un ticket ya validado (lo usa el lector de archivos). */
    public static Ticket rebuild(String id, Vehicle vehicle, LocalDateTime entryTime, LocalDateTime exitTime,
                                     int kwhTenths, long amount, TicketStatus status) {
        return new Ticket(id, vehicle, entryTime, exitTime, kwhTenths, amount, status);
    }

    public Ticket close(LocalDateTime exitTime, int kwhTenths, long amount) {
        return new Ticket(id, vehicle, entryTime, exitTime, kwhTenths, amount, TicketStatus.CLOSED);
    }

    public Ticket voidTicket(LocalDateTime voidMoment) {
        return new Ticket(id, vehicle, entryTime, voidMoment, 0, 0, TicketStatus.VOIDED);
    }

    public String getId() { return id; }
    public Vehicle getVehicle() { return vehicle; }
    public LocalDateTime getEntryTime() { return entryTime; }
    /** Hora de salida (CERRADO) o de anulación (ANULADO); null si sigue ACTIVO. */
    public LocalDateTime getExitTime() { return exitTime; }
    public int getKwhTenths() { return kwhTenths; }
    public long getAmount() { return amount; }
    public TicketStatus getStatus() { return status; }
    public boolean isActive() { return status == TicketStatus.ACTIVE; }
}
