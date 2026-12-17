package br.com.miguelalves.aurora_bank_api_automation.tests;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Map;

import br.com.miguelalves.aurora_bank_api_automation.config.BaseTest;
import br.com.miguelalves.aurora_bank_api_automation.entity.Customer;
import br.com.miguelalves.aurora_bank_api_automation.entity.LoanSimulation;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

public class InstallmentPaymentTest extends BaseTest {

    private static final BigDecimal MONTHLY_RATE = new BigDecimal("0.022");
    private static final LocalDateTime CONTRACT_TIME = LocalDateTime.of(2027, 1, 15, 10, 0);

    @DataProvider
    public Object[][] normalPaymentDates() {
        return new Object[][] {
            {LocalDateTime.of(2027, 2, 15, 10, 0)},
            {LocalDateTime.of(2027, 2, 20, 10, 0)}
        };
    }

    @Test(dataProvider = "normalPaymentDates")
    public void shouldPayInstallmentOnOrAfterDueDate(LocalDateTime paymentTime) {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 1, new BigDecimal("100000.00"));
        BigDecimal expectedInstallment = calculatePriceInstallment(new BigDecimal("1000.00"), 1);
        accountHelper.deposit(context.authorization(), context.paymentAccountId(), expectedInstallment.add(
            new BigDecimal("100.00")));
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.paymentAccountId());
        clockHelper.setFixedTime(paymentTime);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", context.paymentAccountId()))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), 1)
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("numero", equalTo(1))
            .body("valor", comparesEqualTo(expectedInstallment))
            .body("paga", equalTo(true))
            .body("valorPago", comparesEqualTo(expectedInstallment))
            .body("pagaEm", equalTo(paymentTime.toString()))
            .body("antecipada", equalTo(false))
            .body(matchesJsonSchemaInClasspath("schemas/installment-schema.json"));

        BigDecimal finalBalance = accountHelper.getBalance(context.authorization(), context.paymentAccountId());
        assertEquals(finalBalance.compareTo(initialBalance.subtract(expectedInstallment)), 0);
        assertPaidInstallmentPersisted(context, 1, expectedInstallment, paymentTime, false);
    }

    @DataProvider
    public Object[][] paymentBalances() {
        return new Object[][] {
            {new BigDecimal("0.01"), true},
            {BigDecimal.ZERO, true},
            {new BigDecimal("-0.01"), false}
        };
    }

    @Test(dataProvider = "paymentBalances")
    public void shouldRespectAvailableBalanceWhenPayingInstallment(BigDecimal difference,
                                                                   boolean expectedSuccess) {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 1, new BigDecimal("100000.00"));
        BigDecimal expectedInstallment = calculatePriceInstallment(new BigDecimal("1000.00"), 1);
        BigDecimal availableBalance = expectedInstallment.add(difference);
        accountHelper.deposit(context.authorization(), context.paymentAccountId(), availableBalance);
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));

        Response response = given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", context.paymentAccountId()))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), 1);

        if (expectedSuccess) {
            response.then()
                .statusCode(200)
                .body("valorPago", comparesEqualTo(expectedInstallment))
                .body(matchesJsonSchemaInClasspath("schemas/installment-schema.json"));
            assertEquals(accountHelper.getBalance(context.authorization(), context.paymentAccountId())
                .compareTo(availableBalance.subtract(expectedInstallment)), 0);
        } else {
            response.then()
                .statusCode(422)
                .body("mensagem", equalTo("Saldo insuficiente para pagar a parcela"));
            assertEquals(accountHelper.getBalance(context.authorization(), context.paymentAccountId())
                .compareTo(availableBalance), 0);
            assertInstallmentRemainsOpen(context, 1);
        }
    }

    @Test
    public void shouldRejectAlreadyPaidInstallment() {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 1, new BigDecimal("100000.00"));
        BigDecimal expectedInstallment = calculatePriceInstallment(new BigDecimal("1000.00"), 1);
        accountHelper.deposit(context.authorization(), context.paymentAccountId(), new BigDecimal("3000.00"));
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));

        Response firstPayment = given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", context.paymentAccountId()))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), 1)
        .then()
            .statusCode(200)
            .extract()
            .response();

        BigDecimal balanceAfterFirstPayment = accountHelper.getBalance(context.authorization(),
            context.paymentAccountId());
        BigDecimal firstPaidValue = firstPayment.jsonPath().get("valorPago");
        String firstPaymentDate = firstPayment.path("pagaEm");

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", context.paymentAccountId()))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), 1)
        .then()
            .log().ifValidationFails()
            .statusCode(422)
            .body("mensagem", equalTo("Esta parcela já foi paga"));

        assertEquals(firstPaidValue.compareTo(expectedInstallment), 0);
        assertEquals(accountHelper.getBalance(context.authorization(), context.paymentAccountId())
            .compareTo(balanceAfterFirstPayment), 0);
        assertPaidInstallmentPersisted(context, 1, firstPaidValue, LocalDateTime.parse(firstPaymentDate), false);
    }

    @Test
    public void shouldPayInstallmentUsingLoanDestinationAccount() {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 1, new BigDecimal("100000.00"));
        BigDecimal expectedInstallment = calculatePriceInstallment(new BigDecimal("1000.00"), 1);
        accountHelper.deposit(context.authorization(), context.loanAccountId(), new BigDecimal("100.00"));
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.loanAccountId());
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", context.loanAccountId()))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), 1)
        .then()
            .statusCode(200)
            .body("valorPago", comparesEqualTo(expectedInstallment))
            .body(matchesJsonSchemaInClasspath("schemas/installment-schema.json"));

        BigDecimal finalBalance = accountHelper.getBalance(context.authorization(), context.loanAccountId());
        assertEquals(finalBalance.compareTo(initialBalance.subtract(expectedInstallment)), 0);
    }

    @Test
    public void shouldRejectPaymentUsingNonexistentAccount() {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 1, new BigDecimal("100000.00"));
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", Long.MAX_VALUE))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), 1)
        .then()
            .statusCode(404)
            .body("mensagem", equalTo("Conta não encontrada"));

        assertInstallmentRemainsOpen(context, 1);
    }

    @Test
    public void shouldRejectPaymentUsingAnotherCustomersAccount() {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 1, new BigDecimal("100000.00"));
        Customer anotherCustomer = customerHelper.createCustomer(new BigDecimal("100000.00"));
        String anotherAuthorization = authHelper.authenticate(anotherCustomer);
        Long anotherAccountId = accountHelper.openCheckingAccount(anotherAuthorization);
        accountHelper.deposit(anotherAuthorization, anotherAccountId, new BigDecimal("2000.00"));
        BigDecimal initialBalance = accountHelper.getBalance(anotherAuthorization, anotherAccountId);
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", anotherAccountId))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), 1)
        .then()
            .statusCode(403)
            .body("mensagem", equalTo("Esta conta pertence a outro cliente"));

        assertEquals(accountHelper.getBalance(anotherAuthorization, anotherAccountId).compareTo(initialBalance), 0);
        assertInstallmentRemainsOpen(context, 1);
    }

    @DataProvider
    public Object[][] invalidInstallmentNumbers() {
        return new Object[][] {
            {0},
            {4}
        };
    }

    @Test(dataProvider = "invalidInstallmentNumbers")
    public void shouldRejectPaymentForNonexistentInstallment(int installmentNumber) {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 3, new BigDecimal("100000.00"));
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", context.paymentAccountId()))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), installmentNumber)
        .then()
            .statusCode(404)
            .body("mensagem", equalTo("Parcela não encontrada"));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}/parcelas", context.loanId())
        .then()
            .statusCode(200)
            .body("findAll { it.paga }.size()", equalTo(0));
    }

    @Test
    public void shouldRejectPaymentForNonexistentLoan() {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 1, new BigDecimal("100000.00"));
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", context.paymentAccountId()))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", Long.MAX_VALUE, 1)
        .then()
            .statusCode(404)
            .body("mensagem", equalTo("Empréstimo não encontrado"));

        assertInstallmentRemainsOpen(context, 1);
    }

    @Test
    public void shouldRejectPaymentForAnotherCustomersLoan() {
        PaymentContext ownerContext = prepareLoan(new BigDecimal("1000.00"), 1, new BigDecimal("100000.00"));
        Customer customer = customerHelper.createCustomer(new BigDecimal("100000.00"));
        String authorization = authHelper.authenticate(customer);
        Long accountId = accountHelper.openCheckingAccount(authorization);
        accountHelper.deposit(authorization, accountId, new BigDecimal("2000.00"));
        BigDecimal initialBalance = accountHelper.getBalance(authorization, accountId);
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(Map.of("contaId", accountId))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", ownerContext.loanId(), 1)
        .then()
            .statusCode(403)
            .body("mensagem", equalTo("Este empréstimo pertence a outro cliente"));

        assertEquals(accountHelper.getBalance(authorization, accountId).compareTo(initialBalance), 0);
        assertInstallmentRemainsOpen(ownerContext, 1);
    }

    @DataProvider
    public Object[][] invalidAuthorizations() {
        return new Object[][] {
            {null},
            {"Bearer invalid-token"}
        };
    }

    @Test(dataProvider = "invalidAuthorizations")
    public void shouldRejectUnauthenticatedPayment(String authorization) {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 1, new BigDecimal("100000.00"));
        accountHelper.deposit(context.authorization(), context.paymentAccountId(), new BigDecimal("2000.00"));
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));
        RequestSpecification paymentRequest = given()
            .spec(requestSpec)
            .body(Map.of("contaId", context.paymentAccountId()));
        if (authorization != null) {
            paymentRequest.header("Authorization", authorization);
        }

        paymentRequest
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), 1)
        .then()
            .statusCode(401)
            .body("mensagem", equalTo("Autenticação necessária. Informe um token válido"));

        assertInstallmentRemainsOpen(context, 1);
    }

    @Test
    public void shouldAllowPaymentOutsideBusinessHours() {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 1, new BigDecimal("100000.00"));
        BigDecimal expectedInstallment = calculatePriceInstallment(new BigDecimal("1000.00"), 1);
        accountHelper.deposit(context.authorization(), context.paymentAccountId(), new BigDecimal("2000.00"));
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 20, 0));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", context.paymentAccountId()))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), 1)
        .then()
            .statusCode(200)
            .body("valorPago", comparesEqualTo(expectedInstallment))
            .body("antecipada", equalTo(false))
            .body(matchesJsonSchemaInClasspath("schemas/installment-schema.json"));
    }

    @Test
    public void shouldSettleLoanAfterLastInstallmentPayment() {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 2, new BigDecimal("100000.00"));
        BigDecimal expectedInstallment = calculatePriceInstallment(new BigDecimal("1000.00"), 2);
        accountHelper.deposit(context.authorization(), context.paymentAccountId(), new BigDecimal("3000.00"));
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.paymentAccountId());

        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));
        payInstallment(context, 1);
        assertLoanStatus(context, "ATIVO", 1);

        clockHelper.setFixedTime(LocalDateTime.of(2027, 3, 15, 10, 0));
        payInstallment(context, 2);
        assertLoanStatus(context, "QUITADO", 2);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}/parcelas", context.loanId())
        .then()
            .statusCode(200)
            .body("$", hasSize(2))
            .body("findAll { it.paga }.size()", equalTo(2))
            .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));

        BigDecimal expectedFinalBalance = initialBalance.subtract(expectedInstallment.multiply(
            BigDecimal.valueOf(2)));
        assertEquals(accountHelper.getBalance(context.authorization(), context.paymentAccountId())
            .compareTo(expectedFinalBalance), 0);
    }

    @Test
    public void shouldReleaseIncomeCommitmentAfterLoanSettlement() {
        PaymentContext context = prepareLoan(new BigDecimal("1000.00"), 1, new BigDecimal("10219.95"));
        accountHelper.deposit(context.authorization(), context.paymentAccountId(), new BigDecimal("3000.00"));
        LoanSimulation simulation = LoanSimulation.builder()
            .amount(new BigDecimal("1000.00"))
            .installments(1)
            .build();

        boolean approvedBeforeSettlement = given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(simulation)
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .statusCode(200)
            .extract()
            .path("aprovado");

        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));
        payInstallment(context, 1);
        assertLoanStatus(context, "QUITADO", 1);

        boolean approvedAfterSettlement = given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(simulation)
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .statusCode(200)
            .extract()
            .path("aprovado");

        assertFalse(approvedBeforeSettlement, "O empréstimo ativo deve comprometer a renda");
        assertTrue(approvedAfterSettlement, "A quitação deve liberar o comprometimento da renda");
    }

    private PaymentContext prepareLoan(BigDecimal amount, int installments, BigDecimal income) {
        Customer customer = customerHelper.createCustomer(income);
        String authorization = authHelper.authenticate(customer);
        Long loanAccountId = accountHelper.openCheckingAccount(authorization);
        Long paymentAccountId = accountHelper.openSavingsAccount(authorization);
        clockHelper.setFixedTime(CONTRACT_TIME);
        Long loanId = loanHelper.createLoan(authorization, customer, loanAccountId, amount, installments);
        return new PaymentContext(authorization, loanAccountId, paymentAccountId, loanId);
    }

    private void payInstallment(PaymentContext context, int installmentNumber) {
        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(Map.of("contaId", context.paymentAccountId()))
        .when()
            .post("/api/emprestimos/{id}/parcelas/{numero}/pagamento", context.loanId(), installmentNumber)
        .then()
            .statusCode(200)
            .body(matchesJsonSchemaInClasspath("schemas/installment-schema.json"));
    }

    private void assertPaidInstallmentPersisted(PaymentContext context, int installmentNumber,
                                                BigDecimal paidValue, LocalDateTime paidAt,
                                                boolean anticipated) {
        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}/parcelas", context.loanId())
        .then()
            .statusCode(200)
            .body("find { it.numero == %d }.paga".formatted(installmentNumber), equalTo(true))
            .body("find { it.numero == %d }.valorPago".formatted(installmentNumber), comparesEqualTo(paidValue))
            .body("find { it.numero == %d }.pagaEm".formatted(installmentNumber), equalTo(paidAt.toString()))
            .body("find { it.numero == %d }.antecipada".formatted(installmentNumber), equalTo(anticipated))
            .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));
    }

    private void assertInstallmentRemainsOpen(PaymentContext context, int installmentNumber) {
        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}/parcelas", context.loanId())
        .then()
            .statusCode(200)
            .body("find { it.numero == %d }.paga".formatted(installmentNumber), equalTo(false))
            .body("find { it.numero == %d }.antecipada".formatted(installmentNumber), equalTo(false));
    }

    private void assertLoanStatus(PaymentContext context, String status, int paidInstallments) {
        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}", context.loanId())
        .then()
            .statusCode(200)
            .body("status", equalTo(status))
            .body("parcelasPagas", equalTo(paidInstallments))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));
    }

    private BigDecimal calculatePriceInstallment(BigDecimal amount, int installments) {
        BigDecimal factor = BigDecimal.ONE.add(MONTHLY_RATE).pow(installments, MathContext.DECIMAL128);
        BigDecimal numerator = amount.multiply(MONTHLY_RATE, MathContext.DECIMAL128)
            .multiply(factor, MathContext.DECIMAL128);
        return numerator.divide(factor.subtract(BigDecimal.ONE), MathContext.DECIMAL128)
            .setScale(2, RoundingMode.HALF_UP);
    }

    private record PaymentContext(String authorization, Long loanAccountId, Long paymentAccountId, Long loanId) {
    }
}
