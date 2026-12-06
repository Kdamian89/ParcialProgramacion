package com.cacique.parking.model;

import com.cacique.parking.exceptions.ElectricAgreementNotAllowedException;
import com.cacique.parking.exceptions.InvalidLicensePlateException;

import java.util.regex.Pattern;

public class Car extends Vehicle {
    private static final Pattern PLATE_PATTERN = Pattern.compile("^[A-Z]{3}[0-9]{3}$");

    public Car(String plate, boolean electric) throws InvalidLicensePlateException, ElectricAgreementNotAllowedException {
        super(plate, electric);
    }

    @Override public VehicleType getType() { return VehicleType.CAR; }
    @Override public SpotGroup getSpotGroup() { return SpotGroup.CARS; }
    @Override public long getFractionValue() { return 1_200; }
    @Override public long getMaxPer24Hours() { return 25_000; }
    @Override protected Pattern platePattern() { return PLATE_PATTERN; }
    @Override protected String plateFormatDescription() { return "tres letras y tres números (ABC123)"; }
}
