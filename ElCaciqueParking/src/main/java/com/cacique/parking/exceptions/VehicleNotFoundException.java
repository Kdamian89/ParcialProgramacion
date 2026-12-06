package com.cacique.parking.exceptions;


public class VehicleNotFoundException extends ParkingException {
    public VehicleNotFoundException(String message) {
        super(message);
    }
}
