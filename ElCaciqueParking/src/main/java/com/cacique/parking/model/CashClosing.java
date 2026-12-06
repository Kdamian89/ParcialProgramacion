package com.cacique.parking.model;

import java.time.LocalDate;
import java.util.Map;


public record CashClosing(
        LocalDate date,
        Map<VehicleType, Summary> byType,
        int totalKwhTenths,
        long energyAmount,
        int totalQuantity,
        long totalAmount) {

    public record Summary(int quantity, long amount) { }
}
