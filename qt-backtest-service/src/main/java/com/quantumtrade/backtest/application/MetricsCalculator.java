package com.quantumtrade.backtest.application;

import com.quantumtrade.backtest.domain.EquityPoint;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 从权益曲线计算回测评估指标。
 */
public final class MetricsCalculator {

    private static final MathContext MC = new MathContext(10, RoundingMode.HALF_UP);
    private static final BigDecimal TRADING_DAYS_PER_YEAR = BigDecimal.valueOf(252);

    private MetricsCalculator() {}

    public record Metrics(
            BigDecimal totalReturn,
            BigDecimal annualReturn,
            BigDecimal sharpeRatio,
            BigDecimal maxDrawdown,
            BigDecimal winRate,
            BigDecimal profitLossRatio,
            BigDecimal icPearson
    ) {}

    /**
     * 从权益曲线计算所有指标。
     */
    public static Metrics calculate(List<EquityPoint> equityCurve, List<Double> factorValues,
                                     List<Double> forwardReturns) {
        if (equityCurve.isEmpty()) {
            return new Metrics(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        BigDecimal initial = equityCurve.get(0).equity();
        BigDecimal last = equityCurve.get(equityCurve.size() - 1).equity();
        BigDecimal totalReturn = last.subtract(initial)
                .divide(initial, MC).setScale(6, RoundingMode.HALF_UP);

        int days = equityCurve.size() - 1;
        BigDecimal annualReturn = days > 0
                ? BigDecimal.valueOf(Math.pow(1 + totalReturn.doubleValue(), 252.0 / days) - 1)
                .setScale(6, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal sharpe = calculateSharpe(equityCurve);
        BigDecimal maxDd = calculateMaxDrawdown(equityCurve);
        BigDecimal winRate = calculateWinRate(equityCurve);
        BigDecimal plRatio = calculateProfitLossRatio(equityCurve);
        BigDecimal ic = calculateIC(factorValues, forwardReturns);

        return new Metrics(totalReturn, annualReturn, sharpe, maxDd, winRate, plRatio, ic);
    }

    private static BigDecimal calculateSharpe(List<EquityPoint> curve) {
        if (curve.size() < 2) return BigDecimal.ZERO;
        List<Double> returns = new ArrayList<>();
        for (int i = 1; i < curve.size(); i++) {
            EquityPoint prev = curve.get(i - 1);
            EquityPoint curr = curve.get(i);
            if (prev.equity().signum() != 0) {
                BigDecimal r = curr.equity().subtract(prev.equity())
                        .divide(prev.equity(), MC);
                returns.add(r.doubleValue());
            }
        }
        if (returns.isEmpty()) return BigDecimal.ZERO;
        double mean = returns.stream().mapToDouble(d -> d).average().orElse(0);
        double variance = returns.stream().mapToDouble(d -> Math.pow(d - mean, 2)).average().orElse(0);
        double std = Math.sqrt(variance);
        if (std == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf(mean / std * Math.sqrt(252)).setScale(4, RoundingMode.HALF_UP);
    }

    private static BigDecimal calculateMaxDrawdown(List<EquityPoint> curve) {
        BigDecimal peak = curve.get(0).equity();
        BigDecimal maxDd = BigDecimal.ZERO;
        for (EquityPoint p : curve) {
            if (p.equity().compareTo(peak) > 0) peak = p.equity();
            BigDecimal dd = peak.subtract(p.equity()).divide(peak, MC);
            if (dd.compareTo(maxDd) > 0) maxDd = dd;
        }
        return maxDd.setScale(6, RoundingMode.HALF_UP);
    }

    private static BigDecimal calculateWinRate(List<EquityPoint> curve) {
        int wins = 0, total = 0;
        for (int i = 1; i < curve.size(); i++) {
            total++;
            if (curve.get(i).equity().compareTo(curve.get(i - 1).equity()) > 0) wins++;
        }
        return total == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(wins).divide(BigDecimal.valueOf(total), MC)
                .setScale(4, RoundingMode.HALF_UP);
    }

    private static BigDecimal calculateProfitLossRatio(List<EquityPoint> curve) {
        double totalGain = 0, totalLoss = 0;
        int gainCount = 0, lossCount = 0;
        for (int i = 1; i < curve.size(); i++) {
            BigDecimal change = curve.get(i).equity().subtract(curve.get(i - 1).equity());
            if (change.signum() > 0) { totalGain += change.doubleValue(); gainCount++; }
            else if (change.signum() < 0) { totalLoss += Math.abs(change.doubleValue()); lossCount++; }
        }
        if (lossCount == 0 || totalLoss == 0) return BigDecimal.ZERO;
        double avgGain = gainCount > 0 ? totalGain / gainCount : 0;
        double avgLoss = totalLoss / lossCount;
        return BigDecimal.valueOf(avgGain / avgLoss).setScale(4, RoundingMode.HALF_UP);
    }

    private static BigDecimal calculateIC(List<Double> factorValues, List<Double> forwardReturns) {
        if (factorValues.isEmpty() || forwardReturns.isEmpty()
                || factorValues.size() != forwardReturns.size()) {
            return BigDecimal.ZERO;
        }
        int n = factorValues.size();
        double meanF = factorValues.stream().mapToDouble(d -> d).average().orElse(0);
        double meanR = forwardReturns.stream().mapToDouble(d -> d).average().orElse(0);
        double cov = 0, varF = 0, varR = 0;
        for (int i = 0; i < n; i++) {
            double df = factorValues.get(i) - meanF;
            double dr = forwardReturns.get(i) - meanR;
            cov += df * dr;
            varF += df * df;
            varR += dr * dr;
        }
        if (varF == 0 || varR == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf(cov / Math.sqrt(varF * varR)).setScale(6, RoundingMode.HALF_UP);
    }
}
