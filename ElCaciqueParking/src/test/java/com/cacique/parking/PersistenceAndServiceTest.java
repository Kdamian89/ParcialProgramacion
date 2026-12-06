package com.cacique.parking;

import com.cacique.parking.exceptions.*;
import com.cacique.parking.model.*;
import com.cacique.parking.persistence.*;
import com.cacique.parking.service.ParkingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PersistenceAndServiceTest {
    @TempDir Path dir;

    private ParkingService openService() throws Exception {
        return new ParkingService(new CsvTicketRepository(dir), new ClosingFileRepository(dir));
    }

    private static LocalDateTime f(int h, int m) { return LocalDateTime.of(2026, 12, 5, h, m); }

    @Test void entryExitAndReopen() throws Exception {
        ParkingService s = openService();
        s.registerEntry(VehicleType.MOTORCYCLE, "xyz-12d", true, f(23, 0));
        assertEquals(24, s.freeSpots(SpotGroup.MOTORCYCLES));
        assertThrows(DuplicateVehicleException.class, () -> s.registerEntry(VehicleType.MOTORCYCLE, "XYZ 12D", false, f(23, 5)));

        ParkingService reopened = openService();
        assertEquals(1, reopened.vehiclesInside().size());
        assertTrue(reopened.vehiclesInside().get(0).getVehicle().isElectric());

        reopened.registerExit("XYZ12D", f(23, 30), "0,5");
        assertEquals(25, reopened.freeSpots(SpotGroup.MOTORCYCLES));
        assertThrows(VehicleNotFoundException.class, () -> reopened.registerExit("XYZ12D", f(23, 40), ""));
    }

    @Test void sequenceNeverRepeats() throws Exception {
        ParkingService s = openService();
        Ticket a = s.registerEntry(VehicleType.CAR, "AAA111", false, f(8, 0));
        s.voidTicket("AAA111", f(8, 1));
        Ticket b = s.registerEntry(VehicleType.CAR, "BBB222", false, f(8, 2));
        assertEquals("T-0001", a.getId());
        assertEquals("T-0002", b.getId());
        // aunque se borre tickets.csv, el consecutivo sigue
        Files.delete(dir.resolve("tickets.csv"));
        assertEquals("T-0003", openService().registerEntry(VehicleType.CAR, "CCC333", false, f(8, 3)).getId());
    }

    @Test void damagedLinesAreDiscardedWithRealLineNumber() throws Exception {
        Files.writeString(dir.resolve("tickets.csv"), String.join("\n",
                "# comentario antes del encabezado",
                "",
                TicketCsv.HEADER,
                "T-0001;ABC123;CARRO;N;04/12/2026 07:30;04/12/2026 09:10;0.0;8400;CERRADO",
                "esto no es una línea",
                "# otro comentario",
                "T-0007;XYZ12D;MOTO;S;04/12/2026 23:00;-;-;-;ACTIVO",
                "T-0009;ABC123;CAMIONETA;S;04/12/2026 08:00;-;-;-;ACTIVO"));
        ParkingService s = openService();
        assertEquals(1, s.vehiclesInside().size());
        List<String> log = Files.readAllLines(dir.resolve("errores.log"));
        assertEquals(2, log.size());
        assertTrue(log.get(0).contains("tickets.csv línea 5:"));
        assertTrue(log.get(1).contains("tickets.csv línea 8:"));
        // el ID 9 estaba en una línea dañada: tampoco se reutiliza
        assertEquals("T-0010", s.registerEntry(VehicleType.CAR, "QQQ111", false, f(8, 0)).getId());
    }

    @Test void wrongHeaderRenamesFile() throws Exception {
        Files.writeString(dir.resolve("tickets.csv"), "ID;PLACA\nT-0005;ABC123\n");
        ParkingService s = openService();
        assertFalse(s.getLoadWarnings().isEmpty());
        try (var st = Files.list(dir)) {
            assertTrue(st.anyMatch(p -> p.getFileName().toString().matches("tickets_invalido_\\d{14}\\.csv")));
        }
        assertEquals("T-0006", s.registerEntry(VehicleType.CAR, "ABC123", false, f(8, 0)).getId());
    }

    @Test void closingCountsByExitDayExcludingVoided() throws Exception {
        ParkingService s = openService();
        s.registerEntry(VehicleType.CAR, "ABC123", true, f(10, 0));
        s.registerExit("ABC123", f(12, 15), "12.5");
        s.registerEntry(VehicleType.MOTORCYCLE, "XYZ12D", false, f(8, 0));
        s.voidTicket("XYZ12D", f(8, 5));
        s.registerEntry(VehicleType.PICKUP, "JKL456", false, f(7, 30));
        s.registerExit("JKL456", f(9, 10), "");
        Path p = s.generateClosing(LocalDate.of(2026, 12, 5));
        assertEquals(List.of("CIERRE;05/12/2026", "CARRO;1;16650", "CAMIONETA;1;10500", "MOTO;0;0",
                "ENERGIA;12.5;11250", "TOTAL;2;27150"), Files.readAllLines(p));
        assertEquals("cierre_2026-12-05.txt", p.getFileName().toString());
        // día sin movimientos: archivo con ceros
        List<String> empty = Files.readAllLines(s.generateClosing(LocalDate.of(2026, 12, 6)));
        assertEquals("TOTAL;0;0", empty.get(empty.size() - 1));
    }

    @Test void energyValidations() throws Exception {
        ParkingService s = openService();
        s.registerEntry(VehicleType.CAR, "AAA111", false, f(8, 0));
        s.registerEntry(VehicleType.CAR, "BBB222", true, f(8, 0));
        assertThrows(InvalidEnergyException.class, () -> s.calculateExit("AAA111", f(9, 0), "5"));
        assertThrows(InvalidEnergyException.class, () -> s.calculateExit("BBB222", f(9, 0), "80.1"));
        assertThrows(InvalidEnergyException.class, () -> s.calculateExit("BBB222", f(9, 0), "1.25"));
        assertThrows(InvalidEnergyException.class, () -> s.calculateExit("BBB222", f(9, 0), "-3"));
        assertDoesNotThrow(() -> s.calculateExit("BBB222", f(9, 0), "80"));
        assertThrows(InvalidDateException.class, () -> s.calculateExit("BBB222", f(7, 0), ""));
    }

    @Test void spotsFull() throws Exception {
        ParkingService s = openService();
        for (int i = 0; i < 40; i++) {
            s.registerEntry(i % 2 == 0 ? VehicleType.CAR : VehicleType.PICKUP, String.format("AAA%03d", i), false, f(8, 0));
        }
        assertThrows(NoSpotsAvailableException.class, () -> s.registerEntry(VehicleType.CAR, "ZZZ999", false, f(8, 0)));
        assertDoesNotThrow(() -> s.registerEntry(VehicleType.MOTORCYCLE, "ZZZ99Z", false, f(8, 0)));
    }
}
