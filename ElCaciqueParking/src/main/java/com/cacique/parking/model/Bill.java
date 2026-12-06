package com.cacique.parking.model;

import com.cacique.parking.util.Formats;

import java.time.LocalDateTime;


public record Bill(
        String receipt,
        String plate,
        VehicleType type,
        boolean electric,
        LocalDateTime entryTime,
        LocalDateTime exitTime,
        long minutes,
        int fractions,
        int nightFractions,
        long grossParking,
        long discount,
        long netParking,
        int kwhTenths,
        long energyAmount,
        long subtotal,
        long total) {

    public String detail() {
        StringBuilder sb = new StringBuilder();
        sb.append("Recibo: ").append(receipt).append('\n');
        sb.append("Vehículo: ").append(type.label()).append(electric ? " eléctrico" : "").append(" - ").append(plate).append('\n');
        sb.append("Ingreso: ").append(Formats.dateTime(entryTime)).append('\n');
        sb.append("Salida: ").append(Formats.dateTime(exitTime)).append('\n');
        sb.append("Tiempo: ").append(Formats.duration(minutes)).append('\n');
        if (fractions == 0) {
            sb.append("Fracciones: 0 (dentro de los primeros 10 minutos gratis)\n");
        } else {
            sb.append("Fracciones cobradas: ").append(fractions)
              .append(" (").append(nightFractions).append(" nocturnas)\n");
        }
        sb.append("Parqueo: ").append(Formats.money(grossParking)).append('\n');
        sb.append("Descuento eléctrico: ").append(Formats.money(discount)).append('\n');
        sb.append("Energía (").append(Formats.kwh(kwhTenths)).append(" kWh): ").append(Formats.money(energyAmount)).append('\n');
        sb.append("Subtotal: ").append(Formats.money(subtotal)).append('\n');
        sb.append("TOTAL A PAGAR (redondeado a $50): ").append(Formats.money(total));
        return sb.toString();
    }
}
