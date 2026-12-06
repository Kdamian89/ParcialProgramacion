package com.cacique.parking.model;

import com.cacique.parking.exceptions.ElectricAgreementNotAllowedException;
import com.cacique.parking.exceptions.InvalidLicensePlateException;

import java.util.regex.Pattern;

public class Motorcycle extends Vehicle {
    private static final Pattern PLATE_PATTERN = Pattern.compile("^[A-Z]{3}[0-9]{2}[A-Z]$");

    public Motorcycle(String plate, boolean electric) throws InvalidLicensePlateException, ElectricAgreementNotAllowedException {
        super(plate, electric);
    }

    @Override public VehicleType getType() { return VehicleType.MOTORCYCLE; }
    @Override public SpotGroup getSpotGroup() { return SpotGroup.MOTORCYCLES; }
    @Override public long getFractionValue() { return 600; }
    @Override public long getMaxPer24Hours() { return 10_000; }
    @Override protected Pattern platePattern() { return PLATE_PATTERN; }
    @Override protected String plateFormatDescription() { return "tres letras, dos números y una letra (ABC12D)"; }
}
