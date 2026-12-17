package br.com.miguelalves.aurora_bank_api_automation.tests;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.testng.Assert.assertEquals;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import br.com.miguelalves.aurora_bank_api_automation.config.BaseTest;
import br.com.miguelalves.aurora_bank_api_automation.entity.Customer;
import br.com.miguelalves.aurora_bank_api_automation.entity.LoanRequest;
import br.com.miguelalves.aurora_bank_api_automation.entity.LoanSimulation;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

public class LoanRequestTest extends BaseTest {

    private static final BigDecimal MONTHLY_RATE = new BigDecimal("0.022");
    private static final LocalDateTime BUSINESS_TIME = LocalDateTime.of(2026, 12, 15, 12, 0);
    private static final String OUTSIDE_BUSINESS_HOURS_MESSAGE =
        "Empréstimo só pode ser solicitado entre 8h e 19h. Por favor, tente novamente dentro desse horário";
    private static final String INVALID_CREDENTIALS_MESSAGE = "E-mail ou senha não conferem com o cadastro";

    @Test
    public void shouldContractLoanWithValidDataAndCreditSelectedAccount() {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        BigDecimal amount = new BigDecimal("10000.00");
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos")
        .then()
            .statusCode(200)
            .body("$", hasSize(0))
            .body(matchesJsonSchemaInClasspath("schemas/loan-list-schema.json"));

        Long loanId = given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(validRequest(context, amount, 12, null))
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(201)
            .contentType(ContentType.JSON)
            .body("id", notNullValue())
            .body("contaId", equalTo(context.accountId().intValue()))
            .body("valor", comparesEqualTo(amount))
            .body("parcelas", equalTo(12))
            .body("status", equalTo("ATIVO"))
            .body("parcelasPagas", equalTo(0))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"))
            .extract()
            .jsonPath()
            .getLong("id");

        BigDecimal finalBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        assertEquals(finalBalance.compareTo(initialBalance.add(amount)), 0,
            "O valor contratado deve ser creditado integralmente na conta escolhida");

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos")
        .then()
            .statusCode(200)
            .body("$", hasSize(1))
            .body("[0].id", equalTo(loanId.intValue()))
            .body(matchesJsonSchemaInClasspath("schemas/loan-list-schema.json"));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}", loanId)
        .then()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("id", equalTo(loanId.intValue()))
            .body("contaId", equalTo(context.accountId().intValue()))
            .body("valor", comparesEqualTo(amount))
            .body("status", equalTo("ATIVO"))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));
    }

    @Test
    public void shouldContractLoanAboveTwentyThousandWithReason() {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        BigDecimal amount = new BigDecimal("25000.00");
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(validRequest(context, amount, 48, "Reforma da residência"))
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(201)
            .contentType(ContentType.JSON)
            .body("valor", comparesEqualTo(amount))
            .body("motivo", equalTo("Reforma da residência"))
            .body("status", equalTo("ATIVO"))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));
    }

    @Test
    public void shouldAcceptLoanOfExactlyTwentyThousandWithoutReason() {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(validRequest(context, new BigDecimal("20000.00"), 48, null))
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(201)
            .contentType(ContentType.JSON)
            .body("valor", comparesEqualTo(new BigDecimal("20000.00")))
            .body("motivo", equalTo(null))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));
    }

    @Test
    public void shouldAcceptLoanImmediatelyAboveThresholdWithReason() {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(validRequest(context, new BigDecimal("20000.01"), 48, "Aquisição de equipamentos"))
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(201)
            .contentType(ContentType.JSON)
            .body("valor", comparesEqualTo(new BigDecimal("20000.01")))
            .body("motivo", equalTo("Aquisição de equipamentos"))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));
    }

    @DataProvider
    public Object[][] missingReasons() {
        return new Object[][] {
            {null},
            {""}
        };
    }

    @Test(dataProvider = "missingReasons")
    public void shouldRequireReasonForLoansAboveTwentyThousand(String reason) {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(validRequest(context, new BigDecimal("20000.01"), 48, reason))
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(422)
            .contentType(ContentType.JSON)
            .body("mensagem", not(blankOrNullString()));

        assertNoLoanOrBalanceChange(context, initialBalance);
    }

    @DataProvider
    public Object[][] invalidCredentials() {
        return new Object[][] {
            {"email.incorreto@example.com", "Aurora@123"},
            {null, "senha-incorreta"}
        };
    }

    @Test(dataProvider = "invalidCredentials")
    public void shouldRejectLoanWithIncorrectCredentials(String email, String password) {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        String requestEmail = email == null ? context.customer().getEmail() : email;
        LoanRequest request = validRequest(context, new BigDecimal("10000.00"), 12, null);
        request.setEmail(requestEmail);
        request.setPassword(password);
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(request)
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(422)
            .contentType(ContentType.JSON)
            .body("mensagem", equalTo(INVALID_CREDENTIALS_MESSAGE));

        assertNoLoanOrBalanceChange(context, initialBalance);
    }

    @Test
    public void shouldRejectLoanWithAnotherCustomersEmail() {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        Customer anotherCustomer = customerHelper.createCustomer(new BigDecimal("100000.00"));
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        LoanRequest request = validRequest(context, new BigDecimal("10000.00"), 12, null);
        request.setEmail(anotherCustomer.getEmail());
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(request)
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(422)
            .body("mensagem", equalTo(INVALID_CREDENTIALS_MESSAGE));

        assertNoLoanOrBalanceChange(context, initialBalance);
    }

    @Test
    public void shouldRejectLoanWhenEmailIsMissing() {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        Map<String, Object> request = requestAsMap(context, new BigDecimal("10000.00"), 12);
        request.remove("email");
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(request)
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(400)
            .body("campos.find { it.campo == 'email' }.mensagem", equalTo("O e-mail é obrigatório"));

        assertNoLoanOrBalanceChange(context, initialBalance);
    }

    @Test
    public void shouldRejectLoanWhenPasswordIsMissing() {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        Map<String, Object> request = requestAsMap(context, new BigDecimal("10000.00"), 12);
        request.remove("senha");
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(request)
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(422)
            .body("mensagem", not(blankOrNullString()));

        assertNoLoanOrBalanceChange(context, initialBalance);
    }

    @Test
    public void shouldContractLoanToOwnSavingsAccount() {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), true);
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(validRequest(context, new BigDecimal("10000.00"), 12, null))
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(201)
            .body("contaId", equalTo(context.accountId().intValue()))
            .body("status", equalTo("ATIVO"))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));
    }

    @Test
    public void shouldRejectLoanForNonexistentAccount() {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        LoanRequest request = validRequest(context, new BigDecimal("10000.00"), 12, null);
        request.setAccountId(Long.MAX_VALUE);
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(request)
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(404)
            .body("mensagem", equalTo("Conta não encontrada"));

        assertNoLoanOrBalanceChange(context, initialBalance);
    }

    @Test
    public void shouldRejectLoanForAnotherCustomersAccount() {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        LoanContext anotherContext = prepareContext(new BigDecimal("100000.00"), false);
        BigDecimal initialBalance = accountHelper.getBalance(anotherContext.authorization(), anotherContext.accountId());
        LoanRequest request = validRequest(context, new BigDecimal("10000.00"), 12, null);
        request.setAccountId(anotherContext.accountId());
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(request)
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(403)
            .body("mensagem", equalTo("Esta conta pertence a outro cliente"));

        BigDecimal finalBalance = accountHelper.getBalance(anotherContext.authorization(), anotherContext.accountId());
        assertEquals(finalBalance.compareTo(initialBalance), 0,
            "A conta de outro cliente não deve receber crédito");
        assertLoanListIsEmpty(context.authorization());
    }

    @Test
    public void shouldRejectLoanWhenCreditPolicyIsNotSatisfied() {
        LoanContext context = prepareContext(new BigDecimal("5000.00"), false);
        BigDecimal amount = new BigDecimal("10000.00");
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        clockHelper.setFixedTime(BUSINESS_TIME);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(LoanSimulation.builder().amount(amount).installments(1).build())
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .statusCode(200)
            .body("aprovado", equalTo(false));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(validRequest(context, amount, 1, null))
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(422)
            .body("mensagem", equalTo("A parcela ultrapassa 20% da sua renda mensal"));

        assertNoLoanOrBalanceChange(context, initialBalance);
    }

    @Test
    public void shouldGenerateMonthlyInstallmentsAfterContract() {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        BigDecimal amount = new BigDecimal("10000.00");
        int installments = 3;
        BigDecimal expectedInstallment = calculatePriceInstallment(amount, installments);
        LocalDateTime contractTime = LocalDateTime.of(2027, 1, 31, 12, 0);
        clockHelper.setFixedTime(contractTime);

        Long loanId = given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(validRequest(context, amount, installments, null))
        .when()
            .post("/api/emprestimos")
        .then()
            .statusCode(201)
            .body("contratadoEm", equalTo(contractTime.toString()))
            .body("valorParcela", comparesEqualTo(expectedInstallment))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"))
            .extract()
            .jsonPath()
            .getLong("id");

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}", loanId)
        .then()
            .statusCode(200)
            .body("parcelas", equalTo(installments))
            .body("valorParcela", comparesEqualTo(expectedInstallment))
            .body("status", equalTo("ATIVO"))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}/parcelas", loanId)
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("$", hasSize(installments))
            .body("numero", equalTo(List.of(1, 2, 3)))
            .body("vencimento", equalTo(List.of("2027-02-28", "2027-03-31", "2027-04-30")))
            .body("valor", contains(expectedInstallment, expectedInstallment, expectedInstallment))
            .body("paga", equalTo(List.of(false, false, false)))
            .body("antecipada", equalTo(List.of(false, false, false)))
            .body(matchesJsonSchemaInClasspath("schemas/loan-installments-schema.json"));
    }

    @DataProvider
    public Object[][] loanRequestHours() {
        return new Object[][] {
            {LocalTime.of(7, 59, 59), false},
            {LocalTime.of(8, 0), true},
            {LocalTime.of(18, 59, 59), true},
            {LocalTime.of(19, 0), false}
        };
    }

    @Test(dataProvider = "loanRequestHours")
    public void shouldRespectBusinessHoursWhenContractingLoan(LocalTime time, boolean expectedPermission) {
        LoanContext context = prepareContext(new BigDecimal("100000.00"), false);
        BigDecimal amount = new BigDecimal("10000.00");
        BigDecimal initialBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        clockHelper.setFixedTime(LocalDateTime.of(2026, 12, 15, time.getHour(), time.getMinute(), time.getSecond()));

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/horario")
        .then()
            .statusCode(200)
            .body("permitido", equalTo(expectedPermission));

        ValidatableResponse response = given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
            .body(validRequest(context, amount, 12, null))
        .when()
            .post("/api/emprestimos")
        .then()
            .log().ifValidationFails();

        if (expectedPermission) {
            response.statusCode(201)
                .body("status", equalTo("ATIVO"))
                .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));
            BigDecimal finalBalance = accountHelper.getBalance(context.authorization(), context.accountId());
            assertEquals(finalBalance.compareTo(initialBalance.add(amount)), 0);
            assertLoanListHasSize(context.authorization(), 1);
        } else {
            response.statusCode(422).body("mensagem", equalTo(OUTSIDE_BUSINESS_HOURS_MESSAGE));
            assertNoLoanOrBalanceChange(context, initialBalance);
        }
    }

    private LoanContext prepareContext(BigDecimal income, boolean savingsAccount) {
        Customer customer = customerHelper.createCustomer(income);
        String authorization = authHelper.authenticate(customer);
        Long accountId = savingsAccount
            ? accountHelper.openSavingsAccount(authorization)
            : accountHelper.openCheckingAccount(authorization);
        return new LoanContext(customer, authorization, accountId);
    }

    private LoanRequest validRequest(LoanContext context, BigDecimal amount, int installments, String reason) {
        return LoanRequest.builder()
            .accountId(context.accountId())
            .amount(amount)
            .installments(installments)
            .email(context.customer().getEmail())
            .password(context.customer().getPassword())
            .reason(reason)
            .build();
    }

    private Map<String, Object> requestAsMap(LoanContext context, BigDecimal amount, int installments) {
        Map<String, Object> request = new HashMap<>();
        request.put("contaId", context.accountId());
        request.put("valor", amount);
        request.put("parcelas", installments);
        request.put("email", context.customer().getEmail());
        request.put("senha", context.customer().getPassword());
        return request;
    }

    private void assertNoLoanOrBalanceChange(LoanContext context, BigDecimal initialBalance) {
        BigDecimal finalBalance = accountHelper.getBalance(context.authorization(), context.accountId());
        assertEquals(finalBalance.compareTo(initialBalance), 0,
            "Uma contratação recusada não deve alterar o saldo");
        assertLoanListIsEmpty(context.authorization());
    }

    private void assertLoanListIsEmpty(String authorization) {
        assertLoanListHasSize(authorization, 0);
    }

    private void assertLoanListHasSize(String authorization, int size) {
        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
        .when()
            .get("/api/emprestimos")
        .then()
            .statusCode(200)
            .body("$", hasSize(size))
            .body(matchesJsonSchemaInClasspath("schemas/loan-list-schema.json"));
    }

    private BigDecimal calculatePriceInstallment(BigDecimal amount, int installments) {
        BigDecimal factor = BigDecimal.ONE.add(MONTHLY_RATE).pow(installments, MathContext.DECIMAL128);
        BigDecimal numerator = amount.multiply(MONTHLY_RATE, MathContext.DECIMAL128)
            .multiply(factor, MathContext.DECIMAL128);
        return numerator.divide(factor.subtract(BigDecimal.ONE), MathContext.DECIMAL128)
            .setScale(2, RoundingMode.HALF_UP);
    }

    private record LoanContext(Customer customer, String authorization, Long accountId) {
    }
}
