package com.cacique.parking;

import com.cacique.parking.exceptions.ElectricAgreementNotAllowedException;
import com.cacique.parking.exceptions.InvalidLicensePlateException;
import com.cacique.parking.model.VehicleType;
import com.cacique.parking.model.Vehicle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VehicleTest {
    @Test void differentlyWrittenPlatesAreTheSame() throws Exception {
        assertEquals(Vehicle.create(VehicleType.CAR, "abc-123", false).getPlate(),
                     Vehicle.create(VehicleType.CAR, " ABC 123 ", false).getPlate());
    }

    @Test void plateFormatsByType() throws Exception {
        assertDoesNotThrow(() -> Vehicle.create(VehicleType.MOTORCYCLE, "abc12d", false));
        assertThrows(InvalidLicensePlateException.class, () -> Vehicle.create(VehicleType.MOTORCYCLE, "ABC123", false));
        assertThrows(InvalidLicensePlateException.class, () -> Vehicle.create(VehicleType.CAR, "ABC12D", false));
        assertThrows(InvalidLicensePlateException.class, () -> Vehicle.create(VehicleType.CAR, "ÑBC123", false));
        assertThrows(InvalidLicensePlateException.class, () -> Vehicle.create(VehicleType.CAR, "ñbc123", false));
    }

    @Test void pickupHasNoElectricAgreement() {
        assertThrows(ElectricAgreementNotAllowedException.class, () -> Vehicle.create(VehicleType.PICKUP, "ABC123", true));
    }
}
