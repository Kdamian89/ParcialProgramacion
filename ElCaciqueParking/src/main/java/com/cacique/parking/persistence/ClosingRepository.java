package com.cacique.parking.persistence;

import com.cacique.parking.exceptions.FileAccessException;
import com.cacique.parking.model.CashClosing;

import java.nio.file.Path;

public interface ClosingRepository {
    Path save(CashClosing closing) throws FileAccessException;
}
