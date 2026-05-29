package com.quantumtrade.backtest.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class BacktestRun {

    public enum Status { PENDING, RUNNING, COMPLETED, FAILED }

    private final String id;
    private final String name;
    private final List<String> factorIds;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final Status status;
    private final LocalDateTime createdAt;
    private final LocalDateTime completedAt;
    private final String errorMessage;

    public BacktestRun(String id, String name, List<String> factorIds,
                       LocalDate startDate, LocalDate endDate,
                       Status status, LocalDateTime createdAt,
                       LocalDateTime completedAt, String errorMessage) {
        this.id = id;
        this.name = name;
        this.factorIds = List.copyOf(factorIds);
        this.startDate = startDate;
        this.endDate = endDate;
        this.status = status;
        this.createdAt = createdAt;
        this.completedAt = completedAt;
        this.errorMessage = errorMessage;
    }

    public static BacktestRun create(String name, List<String> factorIds,
                                      LocalDate startDate, LocalDate endDate) {
        return new BacktestRun(UUID.randomUUID().toString(), name, factorIds,
                startDate, endDate, Status.PENDING, LocalDateTime.now(), null, null);
    }

    public BacktestRun withStatus(Status status) {
        return new BacktestRun(id, name, factorIds, startDate, endDate,
                status, createdAt,
                status == Status.COMPLETED || status == Status.FAILED ? LocalDateTime.now() : completedAt,
                errorMessage);
    }

    public BacktestRun withError(String error) {
        return new BacktestRun(id, name, factorIds, startDate, endDate,
                Status.FAILED, createdAt, LocalDateTime.now(), error);
    }

    public String id() { return id; }
    public String name() { return name; }
    public List<String> factorIds() { return factorIds; }
    public LocalDate startDate() { return startDate; }
    public LocalDate endDate() { return endDate; }
    public Status status() { return status; }
    public LocalDateTime createdAt() { return createdAt; }
    public LocalDateTime completedAt() { return completedAt; }
    public String errorMessage() { return errorMessage; }
}
