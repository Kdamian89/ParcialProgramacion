package com.cacique.parking.model;

import com.cacique.parking.exceptions.ElectricAgreementNotAllowedException;
import com.cacique.parking.exceptions.InvalidLicensePlateException;


public class Pickup extends Car {

    public Pickup(String plate, boolean electric) throws InvalidLicensePlateException, ElectricAgreementNotAllowedException {
        super(plate, electric);
    }

    @Override public VehicleType getType() { return VehicleType.PICKUP; }
    @Override public long getFractionValue() { return super.getFractionValue() * 125 / 100; }
    @Override public long getMaxPer24Hours() { return 30_000; }
    @Override public boolean allowsElectricAgreement() { return false; }
}
