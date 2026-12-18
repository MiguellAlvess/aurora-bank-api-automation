package br.com.miguelalves.aurora_bank_api_automation.tests;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.lessThan;
import static org.testng.Assert.assertEquals;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Map;

import br.com.miguelalves.aurora_bank_api_automation.config.BaseTest;
import br.com.miguelalves.aurora_bank_api_automation.entity.Customer;
import io.restassured.response.Response;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

public class InstallmentPrepaymentTest extends BaseTest {

    private static final BigDecimal MONTHLY_RATE = new BigDecimal("0.022");
    private static final BigDecimal LOAN_AMOUNT = new BigDecimal("1000.00");
    private static final int INSTALLMENTS = 3;
    private static final int FUTURE_INSTALLMENT = 3;
    private static final LocalDateTime CONTRACT_TIME = LocalDateTime.of(2027, 1, 15, 10, 0);
    private static final LocalDateTime FUTURE_DUE_DATE = LocalDateTime.of(2027, 4, 15, 10, 0);

    @DataProvider
    public Object[][] prepaymentMonths() {
        return new Object[][] {
                { 1 },
                { 2 },
                { 3 }
        };
    }

    @Test(dataProvider = "prepaymentMonths")
    public void shouldCalculatePrepaymentBasedOnMonthsRemaining(int monthsRemaining) {
        PrepaymentContext context = prepareLoan();
        BigDecimal contractedInstallment = calculatePriceInstallment(LOAN_AMOUNT, INSTALLMENTS);
        BigDecimal expectedPayment = calculatePrepayment(contractedInstallment, monthsRemaining);
        accountHelper.deposit(context.authorization(), context.paymentAccountId(), expectedPayment.add(
                new BigDecimal("100.00")));
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.paymentAccountId());
        LocalDateTime paymentTime = FUTURE_DUE_DATE.minusMonths(monthsRemaining);
        clockHelper.setFixedTime(paymentTime);

        given()
                .spec(requestSpec)
                .header("Authorization", context.authorization())
                .body(Map.of("contaId", context.paymentAccountId()))
                .when()
                .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), FUTURE_INSTALLMENT)
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("numero", equalTo(FUTURE_INSTALLMENT))
                .body("valor", comparesEqualTo(contractedInstallment))
                .body("paga", equalTo(true))
                .body("valorPago", comparesEqualTo(expectedPayment))
                .body("valorPago", lessThan(contractedInstallment))
                .body("pagaEm", equalTo(paymentTime.toString()))
                .body("antecipada", equalTo(true))
                .body(matchesJsonSchemaInClasspath("schemas/installment-schema.json"));

        BigDecimal finalBalance = accountHelper.getBalance(context.authorization(), context.paymentAccountId());
        assertEquals(finalBalance.compareTo(initialBalance.subtract(expectedPayment)), 0);
        assertPrepaymentPersisted(context, expectedPayment, paymentTime);
    }

    @DataProvider
    public Object[][] prepaymentTransition() {
        return new Object[][] {
                { LocalDateTime.of(2027, 3, 16, 10, 0), false, 0 },
                { LocalDateTime.of(2027, 3, 15, 10, 0), true, 1 }
        };
    }

    @Test(dataProvider = "prepaymentTransition")
    public void shouldDistinguishNormalPaymentFromPrepayment(LocalDateTime paymentTime,
            boolean expectedPrepayment,
            int monthsRemaining) {
        PrepaymentContext context = prepareLoan();
        BigDecimal contractedInstallment = calculatePriceInstallment(LOAN_AMOUNT, INSTALLMENTS);
        BigDecimal expectedPayment = expectedPrepayment
                ? calculatePrepayment(contractedInstallment, monthsRemaining)
                : contractedInstallment;
        accountHelper.deposit(context.authorization(), context.paymentAccountId(), new BigDecimal("2000.00"));
        clockHelper.setFixedTime(paymentTime);

        given()
                .spec(requestSpec)
                .header("Authorization", context.authorization())
                .body(Map.of("contaId", context.paymentAccountId()))
                .when()
                .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), FUTURE_INSTALLMENT)
                .then()
                .statusCode(200)
                .body("valorPago", comparesEqualTo(expectedPayment))
                .body("antecipada", equalTo(expectedPrepayment))
                .body(matchesJsonSchemaInClasspath("schemas/installment-schema.json"));
    }

    @DataProvider
    public Object[][] prepaymentBalances() {
        return new Object[][] {
                { BigDecimal.ZERO, true },
                { new BigDecimal("-0.01"), false }
        };
    }

    @Test(dataProvider = "prepaymentBalances")
    public void shouldUseDiscountedAmountWhenCheckingPrepaymentBalance(BigDecimal difference,
            boolean expectedSuccess) {
        PrepaymentContext context = prepareLoan();
        BigDecimal contractedInstallment = calculatePriceInstallment(LOAN_AMOUNT, INSTALLMENTS);
        BigDecimal expectedPayment = calculatePrepayment(contractedInstallment, 2);
        BigDecimal availableBalance = expectedPayment.add(difference);
        accountHelper.deposit(context.authorization(), context.paymentAccountId(), availableBalance);
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));

        Response response = given()
                .spec(requestSpec)
                .header("Authorization", context.authorization())
                .body(Map.of("contaId", context.paymentAccountId()))
                .when()
                .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), FUTURE_INSTALLMENT);

        if (!expectedSuccess) {
            response.then()
                    .statusCode(422)
                    .body("mensagem", equalTo("Saldo insuficiente para pagar a parcela"));
            assertEquals(accountHelper.getBalance(context.authorization(), context.paymentAccountId())
                    .compareTo(availableBalance), 0);
            assertInstallmentRemainsOpen(context);
            return;
        }

        response.then()
                .statusCode(200)
                .body("valorPago", comparesEqualTo(expectedPayment))
                .body("antecipada", equalTo(true))
                .body(matchesJsonSchemaInClasspath("schemas/installment-schema.json"));
        assertEquals(accountHelper.getBalance(context.authorization(), context.paymentAccountId())
                .compareTo(BigDecimal.ZERO.setScale(2)), 0);
    }

    @Test
    public void shouldRejectRepeatedPrepayment() {
        PrepaymentContext context = prepareLoan();
        BigDecimal contractedInstallment = calculatePriceInstallment(LOAN_AMOUNT, INSTALLMENTS);
        BigDecimal expectedPayment = calculatePrepayment(contractedInstallment, 2);
        accountHelper.deposit(context.authorization(), context.paymentAccountId(), new BigDecimal("2000.00"));
        LocalDateTime paymentTime = LocalDateTime.of(2027, 2, 15, 10, 0);
        clockHelper.setFixedTime(paymentTime);

        given()
                .spec(requestSpec)
                .header("Authorization", context.authorization())
                .body(Map.of("contaId", context.paymentAccountId()))
                .when()
                .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), FUTURE_INSTALLMENT)
                .then()
                .statusCode(200)
                .body("valorPago", comparesEqualTo(expectedPayment));

        BigDecimal balanceAfterFirstPayment = accountHelper.getBalance(context.authorization(),
                context.paymentAccountId());

        given()
                .spec(requestSpec)
                .header("Authorization", context.authorization())
                .body(Map.of("contaId", context.paymentAccountId()))
                .when()
                .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), FUTURE_INSTALLMENT)
                .then()
                .statusCode(422)
                .body("mensagem", equalTo("Esta parcela já foi paga"));

        assertEquals(accountHelper.getBalance(context.authorization(), context.paymentAccountId())
                .compareTo(balanceAfterFirstPayment), 0);
        assertPrepaymentPersisted(context, expectedPayment, paymentTime);
    }

    private PrepaymentContext prepareLoan() {
        Customer customer = customerHelper.createCustomer(new BigDecimal("100000.00"));
        String authorization = authHelper.authenticate(customer);
        Long loanAccountId = accountHelper.openCheckingAccount(authorization);
        Long paymentAccountId = accountHelper.openSavingsAccount(authorization);
        clockHelper.setFixedTime(CONTRACT_TIME);
        Long loanId = loanHelper.createLoan(authorization, customer, loanAccountId, LOAN_AMOUNT, INSTALLMENTS);
        return new PrepaymentContext(authorization, paymentAccountId, loanId);
    }

    private void assertPrepaymentPersisted(PrepaymentContext context, BigDecimal paidValue,
            LocalDateTime paidAt) {
        given()
                .spec(requestSpec)
                .header("Authorization", context.authorization())
                .when()
                .get("/api/emprestimos/{id}/parcelas", context.loanId())
                .then()
                .statusCode(200)
                .body("find { it.numero == 3 }.paga", equalTo(true))
                .body("find { it.numero == 3 }.valorPago", comparesEqualTo(paidValue))
                .body("find { it.numero == 3 }.pagaEm", equalTo(paidAt.toString()))
                .body("find { it.numero == 3 }.antecipada", equalTo(true))
                .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));
    }

    private void assertInstallmentRemainsOpen(PrepaymentContext context) {
        given()
                .spec(requestSpec)
                .header("Authorization", context.authorization())
                .when()
                .get("/api/emprestimos/{id}/parcelas", context.loanId())
                .then()
                .statusCode(200)
                .body("find { it.numero == 3 }.paga", equalTo(false))
                .body("find { it.numero == 3 }.antecipada", equalTo(false));
    }

    private BigDecimal calculatePriceInstallment(BigDecimal amount, int installments) {
        BigDecimal factor = BigDecimal.ONE.add(MONTHLY_RATE).pow(installments, MathContext.DECIMAL128);
        BigDecimal numerator = amount.multiply(MONTHLY_RATE, MathContext.DECIMAL128)
                .multiply(factor, MathContext.DECIMAL128);
        return numerator.divide(factor.subtract(BigDecimal.ONE), MathContext.DECIMAL128)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculatePrepayment(BigDecimal installmentValue, int monthsRemaining) {
        BigDecimal factor = BigDecimal.ONE.add(MONTHLY_RATE).pow(monthsRemaining, MathContext.DECIMAL128);
        return installmentValue.divide(factor, MathContext.DECIMAL128).setScale(2, RoundingMode.HALF_UP);
    }

    private record PrepaymentContext(String authorization, Long paymentAccountId, Long loanId) {
    }
}
