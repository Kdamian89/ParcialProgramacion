package com.cacique.parking.service;

import com.cacique.parking.model.Bill;
import com.cacique.parking.model.Ticket;
import com.cacique.parking.model.Vehicle;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;


public class FeeCalculator {
    public static final int FREE_MINUTES = 10;
    public static final int FRACTION_MINUTES = 15;
    public static final int BLOCK_MINUTES = 24 * 60;
    public static final int NIGHT_SURCHARGE_PERCENT = 20;
    public static final int ELECTRIC_DISCOUNT_PERCENT = 50;
    public static final long KWH_PRICE = 900;
    public static final long ROUNDING_MULTIPLE = 50;


    public static boolean isNight(LocalDateTime fractionStart) {
        int h = fractionStart.getHour();
        return h >= 22 || h < 6;
    }

    public static long energyAmount(int kwhTenths) {
        return kwhTenths * (KWH_PRICE / 10);
    }

    public static long roundUp(long amount) {
        return ((amount + ROUNDING_MULTIPLE - 1) / ROUNDING_MULTIPLE) * ROUNDING_MULTIPLE;
    }

    public Bill calculate(Ticket ticket, LocalDateTime exitTime, int kwhTenths) {
        Vehicle v = ticket.getVehicle();
        LocalDateTime entryTime = ticket.getEntryTime();
        long minutes = ChronoUnit.MINUTES.between(entryTime, exitTime);

        int fractions = 0;
        int nightCount = 0;
        long grossParking = 0;


        if (minutes > FREE_MINUTES) {
            fractions = (int) ((minutes + FRACTION_MINUTES - 1) / FRACTION_MINUTES);
            long[] perBlock = new long[(int) (((long) (fractions - 1) * FRACTION_MINUTES) / BLOCK_MINUTES) + 1];
            for (int i = 0; i < fractions; i++) {
                long offset = (long) i * FRACTION_MINUTES;
                LocalDateTime fractionStart = entryTime.plusMinutes(offset);
                long amount = v.getFractionValue();
                if (isNight(fractionStart)) {
                    nightCount++;
                    amount = amount * (100 + NIGHT_SURCHARGE_PERCENT) / 100;
                }
                perBlock[(int) (offset / BLOCK_MINUTES)] += amount;
            }
            // El máximo aplica por cada 24 horas contadas desde la hora de entrada.
            for (long sum : perBlock) {
                grossParking += Math.min(sum, v.getMaxPer24Hours());
            }
        }

        long discount = v.isElectric() ? grossParking * ELECTRIC_DISCOUNT_PERCENT / 100 : 0;
        long netParking = grossParking - discount;
        long energy = energyAmount(kwhTenths);
        long subtotal = netParking + energy;
        long total = roundUp(subtotal); // único redondeo, al final

        return new Bill(ticket.getId(), v.getPlate().getValue(), v.getType(), v.isElectric(),
                entryTime, exitTime, minutes, fractions, nightCount,
                grossParking, discount, netParking, kwhTenths, energy, subtotal, total);
    }
}
