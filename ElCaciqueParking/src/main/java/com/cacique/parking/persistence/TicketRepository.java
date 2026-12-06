package com.cacique.parking.persistence;

import com.cacique.parking.exceptions.FileAccessException;
import com.cacique.parking.model.Ticket;

import java.util.Collection;


public interface TicketRepository {
    LoadResult load() throws FileAccessException;

    void save(Collection<Ticket> tickets) throws FileAccessException;


    long readSequence();

    void saveSequence(long number) throws FileAccessException;
}
