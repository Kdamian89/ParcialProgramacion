package com.cacique.parking.persistence;

import com.cacique.parking.model.Ticket;

import java.util.List;


public record LoadResult(List<Ticket> tickets, List<String> warnings, long highestSequence) { }
