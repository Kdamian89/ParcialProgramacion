package com.cacique.parking;

import com.cacique.parking.model.*;
import com.cacique.parking.service.FeeCalculator;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FeeCalculatorTest {
    private final FeeCalculator calculator = new FeeCalculator();

    private long total(VehicleType type, boolean electric, String plate, LocalDateTime in, LocalDateTime out, int tenths) throws Exception {
        Ticket t = Ticket.newTicket("T-0001", Vehicle.create(type, plate, electric), in);
        return calculator.calculate(t, out, tenths).total();
    }

    private static LocalDateTime f(int d, int h, int m) {
        return LocalDateTime.of(2026, 12, d, h, m);
    }

    @Test void tenMinutesAreFree() throws Exception {
        assertEquals(0, total(VehicleType.CAR, false, "ABC123", f(5, 7, 0), f(5, 7, 10), 0));
    }

    @Test void carNormalDay() throws Exception {
        assertEquals(8_400, total(VehicleType.CAR, false, "ABC123", f(5, 7, 30), f(5, 9, 10), 0));
    }

    @Test void motorcycleCrossesIntoNight() throws Exception {
        assertEquals(1_350, total(VehicleType.MOTORCYCLE, false, "XYZ12D", f(5, 21, 50), f(5, 22, 20), 0));
    }

    @Test void electricCarWithEnergy() throws Exception {
        assertEquals(16_650, total(VehicleType.CAR, true, "ABC123", f(5, 10, 0), f(5, 12, 15), 125));
    }

    @Test void exceedingTenMinutesChargesAll() throws Exception {
        assertEquals(1_200, total(VehicleType.CAR, false, "ABC123", f(5, 7, 0), f(5, 7, 11), 0));
    }

    @Test void dailyMaximumAndSecondBlock() throws Exception {
        // 24 h exactas = 96 fracciones; el tope diario de un carro es 25.000 (no 96 * 1.200)
        long oneDay = total(VehicleType.CAR, false, "ABC123", f(5, 8, 0), f(6, 8, 0), 0);
        assertEquals(25_000, oneDay);
        // 48 h: dos bloques topados
        assertEquals(50_000, total(VehicleType.CAR, false, "ABC123", f(5, 8, 0), f(7, 8, 0), 0));
    }

    @Test void pickupPaysTwentyFivePercentMore() throws Exception {
        assertEquals(10_500, total(VehicleType.PICKUP, false, "ABC123", f(5, 7, 30), f(5, 9, 10), 0));
    }

    @Test void energyHasNoDiscount() throws Exception {
        // moto eléctrica 1 h: 4 fracciones * 600 = 2.400 -> 1.200 con descuento; 10.0 kWh = 9.000
        assertEquals(10_200, total(VehicleType.MOTORCYCLE, true, "XYZ12D", f(5, 10, 0), f(5, 11, 0), 100));
    }
}
