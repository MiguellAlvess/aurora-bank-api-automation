package br.com.miguelalves.aurora_bank_api_automation.helpers;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

public final class FinancialCalculationHelper {

    public static final BigDecimal MONTHLY_RATE = new BigDecimal("0.022");

    private static final MathContext FINANCIAL_PRECISION = MathContext.DECIMAL128;

    private FinancialCalculationHelper() {
    }

    public static BigDecimal calculatePriceInstallment(BigDecimal amount, int installments) {
        BigDecimal factor = BigDecimal.ONE.add(MONTHLY_RATE).pow(installments, FINANCIAL_PRECISION);
        BigDecimal numerator = amount.multiply(MONTHLY_RATE, FINANCIAL_PRECISION)
            .multiply(factor, FINANCIAL_PRECISION);
        return numerator.divide(factor.subtract(BigDecimal.ONE), FINANCIAL_PRECISION)
            .setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal calculatePrepayment(BigDecimal installmentValue, long monthsRemaining) {
        BigDecimal factor = BigDecimal.ONE.add(MONTHLY_RATE)
            .pow(Math.toIntExact(monthsRemaining), FINANCIAL_PRECISION);
        return installmentValue.divide(factor, FINANCIAL_PRECISION).setScale(2, RoundingMode.HALF_UP);
    }
}
