package com.cacique.parking.exceptions;


public class NoSpotsAvailableException extends ParkingException {
    public NoSpotsAvailableException(String message) {
        super(message);
    }
}
