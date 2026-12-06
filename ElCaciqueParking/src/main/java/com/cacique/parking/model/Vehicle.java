package com.cacique.parking.model;

import com.cacique.parking.exceptions.ElectricAgreementNotAllowedException;
import com.cacique.parking.exceptions.InvalidLicensePlateException;
import com.cacique.parking.exceptions.ParkingException;

import java.util.regex.Pattern;


public abstract class Vehicle {
    private final LicensePlate plate;
    private final boolean electric;

    protected Vehicle(String plateText, boolean electric) throws InvalidLicensePlateException, ElectricAgreementNotAllowedException {
        this.plate = LicensePlate.of(plateText, platePattern(), plateFormatDescription());
        if (electric && !allowsElectricAgreement()) {
            throw new ElectricAgreementNotAllowedException("El convenio eléctrico solo aplica a carros y motos.");
        }
        this.electric = electric;
    }

    public abstract VehicleType getType();

    public abstract SpotGroup getSpotGroup();


    public abstract long getFractionValue();


    public abstract long getMaxPer24Hours();

    protected abstract Pattern platePattern();

    protected abstract String plateFormatDescription();

    public boolean allowsElectricAgreement() {
        return true;
    }

    public LicensePlate getPlate() { return plate; }

    public boolean isElectric() { return electric; }


    public static Vehicle create(VehicleType type, String plate, boolean electric) throws ParkingException {
        if (type == null) {
            throw new ParkingException("Debe elegir el tipo de vehículo.");
        }
        return switch (type) {
            case CAR -> new Car(plate, electric);
            case PICKUP -> new Pickup(plate, electric);
            case MOTORCYCLE -> new Motorcycle(plate, electric);
        };
    }
}
