package com.quantumtrade.backtest.web.dto;

import com.quantumtrade.backtest.domain.BacktestRun;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class BacktestResponse {

    private String id;
    private String name;
    private List<String> factorIds;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private String createdAt;
    private String completedAt;
    private String errorMessage;

    // 指标（回测完成后才有值）
    private BigDecimal totalReturn;
    private BigDecimal annualReturn;
    private BigDecimal sharpeRatio;
    private BigDecimal maxDrawdown;
    private BigDecimal winRate;
    private BigDecimal profitLossRatio;
    private BigDecimal icPearson;
    private int positionCount;
    private int tradingDays;

    public static BacktestResponse from(BacktestRun run) {
        BacktestResponse r = new BacktestResponse();
        r.id = run.id();
        r.name = run.name();
        r.factorIds = run.factorIds();
        r.startDate = run.startDate();
        r.endDate = run.endDate();
        r.status = run.status().name();
        r.createdAt = run.createdAt() != null ? run.createdAt().toString() : null;
        r.completedAt = run.completedAt() != null ? run.completedAt().toString() : null;
        r.errorMessage = run.errorMessage();
        return r;
    }

    // getters / setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public List<String> getFactorIds() { return factorIds; }
    public void setFactorIds(List<String> factorIds) { this.factorIds = factorIds; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public BigDecimal getTotalReturn() { return totalReturn; }
    public void setTotalReturn(BigDecimal totalReturn) { this.totalReturn = totalReturn; }
    public BigDecimal getAnnualReturn() { return annualReturn; }
    public void setAnnualReturn(BigDecimal annualReturn) { this.annualReturn = annualReturn; }
    public BigDecimal getSharpeRatio() { return sharpeRatio; }
    public void setSharpeRatio(BigDecimal sharpeRatio) { this.sharpeRatio = sharpeRatio; }
    public BigDecimal getMaxDrawdown() { return maxDrawdown; }
    public void setMaxDrawdown(BigDecimal maxDrawdown) { this.maxDrawdown = maxDrawdown; }
    public BigDecimal getWinRate() { return winRate; }
    public void setWinRate(BigDecimal winRate) { this.winRate = winRate; }
    public BigDecimal getProfitLossRatio() { return profitLossRatio; }
    public void setProfitLossRatio(BigDecimal profitLossRatio) { this.profitLossRatio = profitLossRatio; }
    public BigDecimal getIcPearson() { return icPearson; }
    public void setIcPearson(BigDecimal icPearson) { this.icPearson = icPearson; }
    public int getPositionCount() { return positionCount; }
    public void setPositionCount(int positionCount) { this.positionCount = positionCount; }
    public int getTradingDays() { return tradingDays; }
    public void setTradingDays(int tradingDays) { this.tradingDays = tradingDays; }
}
