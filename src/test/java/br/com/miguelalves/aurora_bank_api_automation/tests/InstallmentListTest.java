package br.com.miguelalves.aurora_bank_api_automation.tests;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.testng.Assert.assertEquals;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import br.com.miguelalves.aurora_bank_api_automation.config.BaseTest;
import br.com.miguelalves.aurora_bank_api_automation.entity.Customer;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

public class InstallmentListTest extends BaseTest {

    private static final BigDecimal HIGH_INCOME = new BigDecimal("100000.00");
    private static final BigDecimal LOAN_AMOUNT = new BigDecimal("1000.00");
    private static final BigDecimal MONTHLY_RATE = new BigDecimal("0.022");
    private static final LocalDateTime CONTRACT_TIME = LocalDateTime.of(2027, 1, 15, 10, 0);

    @Test
    public void shouldListLoanInstallments() {
        LoanContext context = prepareLoan(3);
        BigDecimal installmentValue = calculatePriceInstallment(LOAN_AMOUNT, 3);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}/parcelas", context.loanId())
        .then()
            .statusCode(200)
            .body("$", hasSize(3))
            .body("numero", equalTo(List.of(1, 2, 3)))
            .body("vencimento", equalTo(List.of("2027-02-15", "2027-03-15", "2027-04-15")))
            .body("valor[0]", comparesEqualTo(installmentValue))
            .body("valor[1]", comparesEqualTo(installmentValue))
            .body("valor[2]", comparesEqualTo(installmentValue))
            .body("paga", equalTo(List.of(false, false, false)))
            .body("antecipada", equalTo(List.of(false, false, false)))
            .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));
    }

    @Test
    public void shouldFilterPaidAndOpenInstallments() {
        MixedInstallments mixed = prepareMixedInstallments();

        Response all = listInstallments(mixed.context(), null);
        Response paid = listInstallments(mixed.context(), true);
        Response open = listInstallments(mixed.context(), false);

        all.then().statusCode(200).body("numero", equalTo(List.of(1, 2, 3)))
            .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));
        paid.then().statusCode(200).body("numero", equalTo(List.of(1, 2)))
            .body("paga", equalTo(List.of(true, true)))
            .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));
        open.then().statusCode(200).body("numero", equalTo(List.of(3)))
            .body("paga", equalTo(List.of(false)))
            .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));
    }

    @Test
    public void shouldReturnEmptyPaidFilterWhenLoanHasNoPayments() {
        LoanContext context = prepareLoan(3);

        listInstallments(context, true).then()
            .statusCode(200)
            .body("$", empty())
            .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));
    }

    @Test
    public void shouldReturnEmptyOpenFilterWhenLoanIsSettled() {
        LoanContext context = prepareLoan(2);
        accountHelper.deposit(context.authorization(), context.accountId(), new BigDecimal("2000.00"));
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));
        payInstallment(context, 1);
        clockHelper.setFixedTime(LocalDateTime.of(2027, 3, 15, 10, 0));
        payInstallment(context, 2);

        listInstallments(context, false).then()
            .statusCode(200)
            .body("$", empty())
            .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));
    }

    @Test
    public void shouldReturnNotFoundForNonexistentLoanInstallments() {
        LoanContext context = prepareLoan(1);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}/parcelas", Long.MAX_VALUE)
        .then()
            .statusCode(404)
            .body("mensagem", equalTo("Empréstimo não encontrado"));
    }

    @Test
    public void shouldReturnNormalAndPrepaidInstallmentInformation() {
        MixedInstallments mixed = prepareMixedInstallments();

        listInstallments(mixed.context(), true).then()
            .statusCode(200)
            .body("find { it.numero == 1 }.paga", equalTo(true))
            .body("find { it.numero == 1 }.valorPago", comparesEqualTo(mixed.contractedInstallment()))
            .body("find { it.numero == 1 }.pagaEm", equalTo("2027-02-15T10:00:00"))
            .body("find { it.numero == 1 }.antecipada", equalTo(false))
            .body("find { it.numero == 2 }.paga", equalTo(true))
            .body("find { it.numero == 2 }.valorPago", comparesEqualTo(mixed.prepaidValue()))
            .body("find { it.numero == 2 }.pagaEm", equalTo("2027-02-15T10:00:00"))
            .body("find { it.numero == 2 }.antecipada", equalTo(true))
            .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));
    }

    @DataProvider
    public Object[][] currentPaymentDates() {
        return new Object[][] {
            {LocalDateTime.of(2027, 2, 15, 10, 0), 1, 0L, "PAGAMENTO"},
            {LocalDateTime.of(2027, 2, 20, 10, 0), 1, 0L, "PAGAMENTO"},
            {LocalDateTime.of(2027, 2, 15, 10, 0), 3, 2L, "ANTECIPACAO"}
        };
    }

    @Test(dataProvider = "currentPaymentDates")
    public void shouldReturnCurrentInstallmentPaymentAmount(LocalDateTime currentTime, int installmentNumber,
                                                            long monthsRemaining, String paymentType) {
        LoanContext context = prepareLoan(3);
        BigDecimal contractedInstallment = calculatePriceInstallment(LOAN_AMOUNT, 3);
        BigDecimal expectedPayment = monthsRemaining == 0
            ? contractedInstallment
            : calculatePrepayment(contractedInstallment, monthsRemaining);
        clockHelper.setFixedTime(currentTime);

        listInstallments(context, false).then()
            .statusCode(200)
            .body("find { it.numero == %d }.mesesParaVencimento".formatted(installmentNumber),
                equalTo((int) monthsRemaining))
            .body("find { it.numero == %d }.tipoPagamento".formatted(installmentNumber), equalTo(paymentType))
            .body("find { it.numero == %d }.valorParaPagamento".formatted(installmentNumber),
                comparesEqualTo(expectedPayment))
            .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));
    }

    @Test
    public void shouldUpdateOpenInstallmentAmountWhenClockChanges() {
        LoanContext context = prepareLoan(3);
        BigDecimal contractedInstallment = calculatePriceInstallment(LOAN_AMOUNT, 3);
        clockHelper.setFixedTime(LocalDateTime.of(2027, 1, 15, 10, 0));

        listInstallments(context, false).then()
            .statusCode(200)
            .body("find { it.numero == 3 }.mesesParaVencimento", equalTo(3))
            .body("find { it.numero == 3 }.tipoPagamento", equalTo("ANTECIPACAO"))
            .body("find { it.numero == 3 }.valorParaPagamento",
                comparesEqualTo(calculatePrepayment(contractedInstallment, 3)));

        clockHelper.setFixedTime(LocalDateTime.of(2027, 3, 15, 10, 0));
        listInstallments(context, false).then()
            .statusCode(200)
            .body("find { it.numero == 3 }.mesesParaVencimento", equalTo(1))
            .body("find { it.numero == 3 }.tipoPagamento", equalTo("ANTECIPACAO"))
            .body("find { it.numero == 3 }.valorParaPagamento",
                comparesEqualTo(calculatePrepayment(contractedInstallment, 1)));
    }

    @Test
    public void shouldNotChangeFinancialDataWhenQueryingLoans() {
        LoanContext context = prepareLoan(3);
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        Response before = listInstallments(context, null);

        given().spec(requestSpec).header("Authorization", context.authorization())
            .get("/api/emprestimos").then().statusCode(200);
        given().spec(requestSpec).header("Authorization", context.authorization())
            .get("/api/emprestimos/{id}", context.loanId()).then().statusCode(200);
        listInstallments(context, null).then().statusCode(200);

        BigDecimal finalBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        Response after = listInstallments(context, null);
        assertEquals(finalBalance.compareTo(initialBalance), 0);
        assertEquals(after.jsonPath().getList("numero"), before.jsonPath().getList("numero"));
        assertEquals(after.jsonPath().getList("paga"), List.of(false, false, false));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos")
        .then()
            .statusCode(200)
            .body("$", hasSize(1))
            .body("[0].status", equalTo("ATIVO"))
            .body("[0].parcelasPagas", equalTo(0));
    }

    @DataProvider
    public Object[][] installmentFilters() {
        return new Object[][] {
            {null},
            {true},
            {false}
        };
    }

    @Test(dataProvider = "installmentFilters")
    public void shouldRejectAccessToAnotherCustomersInstallments(Boolean paidFilter) {
        LoanContext owner = prepareLoan(3);
        Customer otherCustomer = customerHelper.createCustomer(HIGH_INCOME);
        String otherAuthorization = authHelper.authenticate(otherCustomer);
        RequestSpecification request = given()
            .spec(requestSpec)
            .header("Authorization", otherAuthorization);
        if (paidFilter != null) {
            request.queryParam("pagas", paidFilter);
        }

        request
        .when()
            .get("/api/emprestimos/{id}/parcelas", owner.loanId())
        .then()
            .statusCode(403)
            .body("mensagem", equalTo("Este empréstimo pertence a outro cliente"));
    }

    @DataProvider
    public Object[][] invalidAuthorizations() {
        return new Object[][] {
            {null},
            {"Bearer invalid-token"}
        };
    }

    @Test(dataProvider = "invalidAuthorizations")
    public void shouldRejectUnauthenticatedInstallmentList(String authorization) {
        LoanContext context = prepareLoan(3);
        RequestSpecification request = given().spec(requestSpec);
        if (authorization != null) {
            request.header("Authorization", authorization);
        }

        request
        .when()
            .get("/api/emprestimos/{id}/parcelas", context.loanId())
        .then()
            .statusCode(401)
            .body("mensagem", equalTo("Autenticação necessária. Informe um token válido"));
    }

    private LoanContext prepareLoan(int installments) {
        Customer customer = customerHelper.createCustomer(HIGH_INCOME);
        String authorization = authHelper.authenticate(customer);
        Long accountId = accountHelper.openCheckingAccount(authorization);
        clockHelper.setFixedTime(CONTRACT_TIME);
        Long loanId = loanHelper.createLoan(authorization, customer, accountId, LOAN_AMOUNT, installments);
        return new LoanContext(authorization, accountId, loanId);
    }

    private MixedInstallments prepareMixedInstallments() {
        LoanContext context = prepareLoan(3);
        BigDecimal contractedInstallment = calculatePriceInstallment(LOAN_AMOUNT, 3);
        BigDecimal prepaidValue = calculatePrepayment(contractedInstallment, 1);
        accountHelper.deposit(context.authorization(), context.accountId(), new BigDecimal("2000.00"));
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));
        payInstallment(context, 1);
        payInstallment(context, 2);
        return new MixedInstallments(context, contractedInstallment, prepaidValue);
    }

    private void payInstallment(LoanContext context, int installmentNumber) {
        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", context.accountId()))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), installmentNumber)
        .then()
            .statusCode(200);
    }

    private Response listInstallments(LoanContext context, Boolean paidFilter) {
        RequestSpecification request = given()
            .spec(requestSpec)
            .header("Authorization", context.authorization());
        if (paidFilter != null) {
            request.queryParam("pagas", paidFilter);
        }
        return request.when().get("/api/emprestimos/{id}/parcelas", context.loanId());
    }

    private BigDecimal calculatePriceInstallment(BigDecimal amount, int installments) {
        BigDecimal factor = BigDecimal.ONE.add(MONTHLY_RATE).pow(installments, MathContext.DECIMAL128);
        BigDecimal numerator = amount.multiply(MONTHLY_RATE, MathContext.DECIMAL128)
            .multiply(factor, MathContext.DECIMAL128);
        return numerator.divide(factor.subtract(BigDecimal.ONE), MathContext.DECIMAL128)
            .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculatePrepayment(BigDecimal installmentValue, long monthsRemaining) {
        BigDecimal factor = BigDecimal.ONE.add(MONTHLY_RATE).pow((int) monthsRemaining, MathContext.DECIMAL128);
        return installmentValue.divide(factor, MathContext.DECIMAL128).setScale(2, RoundingMode.HALF_UP);
    }

    private record LoanContext(String authorization, Long accountId, Long loanId) {
    }

    private record MixedInstallments(LoanContext context, BigDecimal contractedInstallment, BigDecimal prepaidValue) {
    }
}
