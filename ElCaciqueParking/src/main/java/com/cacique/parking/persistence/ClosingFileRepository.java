package com.cacique.parking.persistence;

import com.cacique.parking.exceptions.FileAccessException;
import com.cacique.parking.model.CashClosing;
import com.cacique.parking.model.VehicleType;
import com.cacique.parking.util.Formats;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;


public class ClosingFileRepository implements ClosingRepository {
    private final Path folder;

    public ClosingFileRepository(Path folder) {
        this.folder = folder;
    }

    @Override
    public Path save(CashClosing c) throws FileAccessException {
        List<String> lines = new ArrayList<>();
        lines.add("CIERRE;" + Formats.DATE.format(c.date()));
        for (VehicleType vehicleType : VehicleType.values()) {
            CashClosing.Summary r = c.byType().get(vehicleType);
            lines.add(vehicleType.fileLabel() + ";" + r.quantity() + ";" + r.amount());
        }
        lines.add("ENERGIA;" + Formats.kwh(c.totalKwhTenths()) + ";" + c.energyAmount());
        lines.add("TOTAL;" + c.totalQuantity() + ";" + c.totalAmount());
        try {
            Files.createDirectories(folder);
            Path target = folder.resolve("cierre_" + c.date() + ".txt"); // LocalDate.toString = AAAA-MM-DD
            Files.write(target, lines, StandardCharsets.UTF_8);
            return target;
        } catch (IOException e) {
            throw new FileAccessException("No se pudo escribir el cierre de caja: " + e.getMessage(), e);
        }
    }
}
