package br.com.miguelalves.aurora_bank_api_automation.tests;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.testng.Assert.assertEquals;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import br.com.miguelalves.aurora_bank_api_automation.config.BaseTest;
import br.com.miguelalves.aurora_bank_api_automation.entity.Customer;
import br.com.miguelalves.aurora_bank_api_automation.entity.LoanSimulation;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

public class LoanSimulationTest extends BaseTest {

    private static final BigDecimal MONTHLY_RATE = new BigDecimal("0.022");
    private static final MathContext FINANCIAL_PRECISION = MathContext.DECIMAL128;
    private static final LocalDate TEST_DATE = LocalDate.of(2026, 12, 14);

    @Test
    public void shouldApproveLoanSimulation() {
        Customer customer = customerHelper.createCustomer(new BigDecimal("10000.00"));
        String authorization = authHelper.authenticate(customer);
        LoanSimulation simulation = simulation("10000.00", 12);

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(simulation)
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("aprovado", equalTo(true))
            .body("motivoReprovacao", nullValue())
            .body("valor", comparesEqualTo(new BigDecimal("10000.00")))
            .body("parcelas", equalTo(12))
            .body("taxaMensal", comparesEqualTo(MONTHLY_RATE))
            .body("valorParcela", comparesEqualTo(new BigDecimal("957.25")))
            .body("valorTotal", comparesEqualTo(new BigDecimal("11487.00")))
            .body("percentualComprometimento", comparesEqualTo(new BigDecimal("0.20")))
            .body("parcelaMaxima", comparesEqualTo(new BigDecimal("2000.00")))
            .body(matchesJsonSchemaInClasspath("schemas/loan-simulation-schema.json"));
    }

    @Test
    public void shouldRejectSimulationWhenIncomeLimitIsExceeded() {
        Customer customer = customerHelper.createCustomer(new BigDecimal("5000.00"));
        String authorization = authHelper.authenticate(customer);
        LoanSimulation simulation = simulation("10000.00", 12);

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(simulation)
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("aprovado", equalTo(false))
            .body("motivoReprovacao", equalTo("A parcela ultrapassa 20% da sua renda mensal"))
            .body("valor", comparesEqualTo(new BigDecimal("10000.00")))
            .body("parcelas", equalTo(12))
            .body("taxaMensal", comparesEqualTo(MONTHLY_RATE))
            .body("valorParcela", comparesEqualTo(new BigDecimal("957.25")))
            .body("valorTotal", comparesEqualTo(new BigDecimal("11487.00")))
            .body("percentualComprometimento", comparesEqualTo(new BigDecimal("0.20")))
            .body("parcelaMaxima", comparesEqualTo(new BigDecimal("1000.00")))
            .body(matchesJsonSchemaInClasspath("schemas/loan-simulation-schema.json"));
    }

    @DataProvider
    public Object[][] priceTableExamples() {
        return new Object[][] {
            {new BigDecimal("1000.00"), 1},
            {new BigDecimal("10000.00"), 12},
            {new BigDecimal("20000.00"), 24},
            {new BigDecimal("100000.00"), 48}
        };
    }

    @Test(dataProvider = "priceTableExamples")
    public void shouldCalculateInstallmentsUsingPriceTable(BigDecimal amount, int installments) {
        Customer customer = customerHelper.createCustomer(new BigDecimal("1000000.00"));
        String authorization = authHelper.authenticate(customer);
        BigDecimal expectedInstallment = calculatePriceInstallment(amount, installments);
        BigDecimal expectedTotal = expectedInstallment.multiply(BigDecimal.valueOf(installments));

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(LoanSimulation.builder().amount(amount).installments(installments).build())
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("aprovado", equalTo(true))
            .body("valor", comparesEqualTo(amount))
            .body("parcelas", equalTo(installments))
            .body("taxaMensal", comparesEqualTo(MONTHLY_RATE))
            .body("valorParcela", comparesEqualTo(expectedInstallment))
            .body("valorTotal", comparesEqualTo(expectedTotal))
            .body(matchesJsonSchemaInClasspath("schemas/loan-simulation-schema.json"));
    }

    @DataProvider
    public Object[][] validLoanAmounts() {
        return new Object[][] {
            {new BigDecimal("1000.00")},
            {new BigDecimal("1000.01")},
            {new BigDecimal("99999.99")},
            {new BigDecimal("100000.00")}
        };
    }

    @Test(dataProvider = "validLoanAmounts")
    public void shouldAcceptValidLoanAmountBoundaries(BigDecimal amount) {
        Customer customer = customerHelper.createCustomer(new BigDecimal("1000000.00"));
        String authorization = authHelper.authenticate(customer);

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(LoanSimulation.builder().amount(amount).installments(48).build())
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("valor", comparesEqualTo(amount))
            .body(matchesJsonSchemaInClasspath("schemas/loan-simulation-schema.json"));
    }

    @DataProvider
    public Object[][] invalidLoanAmounts() {
        return new Object[][] {
            {new BigDecimal("999.99"), "O valor mínimo do empréstimo é R$ 1.000,00"},
            {new BigDecimal("100000.01"), "O valor máximo do empréstimo é R$ 100.000,00"},
            {BigDecimal.ZERO, "O valor mínimo do empréstimo é R$ 1.000,00"},
            {new BigDecimal("-0.01"), "O valor mínimo do empréstimo é R$ 1.000,00"}
        };
    }

    @Test(dataProvider = "invalidLoanAmounts")
    public void shouldRejectInvalidLoanAmount(BigDecimal amount, String expectedMessage) {
        Customer customer = customerHelper.createCustomer(new BigDecimal("1000000.00"));
        String authorization = authHelper.authenticate(customer);

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(LoanSimulation.builder().amount(amount).installments(12).build())
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(400)
            .contentType(ContentType.JSON)
            .body("mensagem", equalTo("Um ou mais campos são inválidos"))
            .body("campos.find { it.campo == 'valor' }.mensagem", equalTo(expectedMessage));
    }

    @DataProvider
    public Object[][] validInstallmentCounts() {
        return new Object[][] {
            {1},
            {2},
            {47},
            {48}
        };
    }

    @Test(dataProvider = "validInstallmentCounts")
    public void shouldAcceptValidInstallmentBoundaries(int installments) {
        Customer customer = customerHelper.createCustomer(new BigDecimal("1000000.00"));
        String authorization = authHelper.authenticate(customer);

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(simulation("1000.00", installments))
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("parcelas", equalTo(installments))
            .body(matchesJsonSchemaInClasspath("schemas/loan-simulation-schema.json"));
    }

    @DataProvider
    public Object[][] invalidInstallmentCounts() {
        return new Object[][] {
            {0, "O mínimo é 1 parcela"},
            {49, "O máximo é 48 parcelas"}
        };
    }

    @Test(dataProvider = "invalidInstallmentCounts")
    public void shouldRejectInvalidInstallmentCount(int installments, String expectedMessage) {
        Customer customer = customerHelper.createCustomer(new BigDecimal("1000000.00"));
        String authorization = authHelper.authenticate(customer);

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(simulation("1000.00", installments))
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(400)
            .contentType(ContentType.JSON)
            .body("mensagem", equalTo("Um ou mais campos são inválidos"))
            .body("campos.find { it.campo == 'parcelas' }.mensagem", equalTo(expectedMessage));
    }

    @DataProvider
    public Object[][] incomeCommitmentLimits() {
        return new Object[][] {
            {new BigDecimal("5000.00"), new BigDecimal("0.20"), new BigDecimal("1000.00")},
            {new BigDecimal("14999.99"), new BigDecimal("0.20"), new BigDecimal("3000.00")},
            {new BigDecimal("15000.00"), new BigDecimal("0.20"), new BigDecimal("3000.00")},
            {new BigDecimal("15000.01"), new BigDecimal("0.50"), new BigDecimal("7500.01")},
            {new BigDecimal("20000.00"), new BigDecimal("0.50"), new BigDecimal("10000.00")}
        };
    }

    @Test(dataProvider = "incomeCommitmentLimits")
    public void shouldApplyCorrectIncomeCommitmentLimit(BigDecimal income, BigDecimal expectedPercentage,
                                                        BigDecimal expectedMaximumInstallment) {
        Customer customer = customerHelper.createCustomer(income);
        String authorization = authHelper.authenticate(customer);

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(simulation("1000.00", 48))
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("percentualComprometimento", comparesEqualTo(expectedPercentage))
            .body("parcelaMaxima", comparesEqualTo(expectedMaximumInstallment))
            .body(matchesJsonSchemaInClasspath("schemas/loan-simulation-schema.json"));
    }

    @DataProvider
    public Object[][] incomeTierTransition() {
        return new Object[][] {
            {new BigDecimal("15000.00"), false, new BigDecimal("0.20")},
            {new BigDecimal("15000.01"), true, new BigDecimal("0.50")}
        };
    }

    @Test(dataProvider = "incomeTierTransition")
    public void shouldChangeApprovalOnlyAboveHighIncomeThreshold(BigDecimal income, boolean expectedApproval,
                                                                 BigDecimal expectedPercentage) {
        Customer customer = customerHelper.createCustomer(income);
        String authorization = authHelper.authenticate(customer);

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(simulation("60000.00", 24))
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("aprovado", equalTo(expectedApproval))
            .body("percentualComprometimento", comparesEqualTo(expectedPercentage))
            .body(matchesJsonSchemaInClasspath("schemas/loan-simulation-schema.json"));
    }

    @DataProvider
    public Object[][] exactCommitmentLimits() {
        return new Object[][] {
            {new BigDecimal("5110.05"), true, new BigDecimal("1022.01")},
            {new BigDecimal("5110.00"), true, new BigDecimal("1022.00")},
            {new BigDecimal("5109.95"), false, new BigDecimal("1021.99")}
        };
    }

    @Test(dataProvider = "exactCommitmentLimits")
    public void shouldRespectExactCommitmentLimit(BigDecimal income, boolean expectedApproval,
                                                  BigDecimal expectedMaximumInstallment) {
        Customer customer = customerHelper.createCustomer(income);
        String authorization = authHelper.authenticate(customer);

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(simulation("1000.00", 1))
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("aprovado", equalTo(expectedApproval))
            .body("valorParcela", comparesEqualTo(new BigDecimal("1022.00")))
            .body("parcelaMaxima", comparesEqualTo(expectedMaximumInstallment))
            .body(matchesJsonSchemaInClasspath("schemas/loan-simulation-schema.json"));
    }

    @DataProvider
    public Object[][] accumulatedCommitmentScenarios() {
        return new Object[][] {
            {new BigDecimal("5110.00"), false, true},
            {new BigDecimal("10220.00"), true, true},
            {new BigDecimal("10219.95"), true, false}
        };
    }

    @Test(dataProvider = "accumulatedCommitmentScenarios")
    public void shouldConsiderExistingLoansInIncomeCommitment(BigDecimal income, boolean createExistingLoan,
                                                              boolean expectedApproval) {
        Customer customer = customerHelper.createCustomer(income);
        String authorization = authHelper.authenticate(customer);

        if (createExistingLoan) {
            Long accountId = accountHelper.openCheckingAccount(authorization);
            clockHelper.setFixedTime(LocalDateTime.of(TEST_DATE, LocalTime.NOON));
            loanHelper.createLoan(authorization, customer, accountId, new BigDecimal("1000.00"), 1);
        }

        ValidatableResponse response = given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(simulation("1000.00", 1))
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("aprovado", equalTo(expectedApproval))
            .body(matchesJsonSchemaInClasspath("schemas/loan-simulation-schema.json"));

        if (!expectedApproval) {
            response.body("motivoReprovacao", equalTo("A parcela ultrapassa 20% da sua renda mensal"));
        }
    }

    @DataProvider
    public Object[][] invalidRequiredFields() {
        return new Object[][] {
            {"{\"parcelas\":12}", "valor", "O valor é obrigatório", "Um ou mais campos são inválidos"},
            {"{\"valor\":10000}", "parcelas", "A quantidade de parcelas é obrigatória",
                "Um ou mais campos são inválidos"},
            {"{\"valor\":null,\"parcelas\":12}", "valor", "O valor é obrigatório",
                "Um ou mais campos são inválidos"},
            {"{\"valor\":10000,\"parcelas\":null}", "parcelas", "A quantidade de parcelas é obrigatória",
                "Um ou mais campos são inválidos"},
            {"{\"valor\":\"invalid\",\"parcelas\":12}", null, null,
                "O corpo da requisição é inválido ou está mal formatado"},
            {"{\"valor\":10000,\"parcelas\":\"invalid\"}", null, null,
                "O corpo da requisição é inválido ou está mal formatado"},
            {"{\"valor\":10000,\"parcelas\":1.5}", null, null,
                "O corpo da requisição é inválido ou está mal formatado"},
            {"", null, null, "O corpo da requisição é inválido ou está mal formatado"}
        };
    }

    @Test(dataProvider = "invalidRequiredFields")
    public void shouldRejectInvalidRequiredFields(String body, String field, String fieldMessage,
                                                  String responseMessage) {
        Customer customer = customerHelper.createCustomer(new BigDecimal("10000.00"));
        String authorization = authHelper.authenticate(customer);

        ValidatableResponse response = given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(body)
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(400)
            .contentType(ContentType.JSON)
            .body("mensagem", equalTo(responseMessage));

        if (field != null) {
            response.body("campos.find { it.campo == '%s' }.mensagem".formatted(field), equalTo(fieldMessage));
        }
    }

    @DataProvider
    public Object[][] outsideBusinessHours() {
        return new Object[][] {
            {LocalTime.of(7, 59, 59)},
            {LocalTime.of(20, 0)}
        };
    }

    @Test(dataProvider = "outsideBusinessHours")
    public void shouldAllowSimulationOutsideBusinessHours(LocalTime time) {
        Customer customer = customerHelper.createCustomer(new BigDecimal("10000.00"));
        String authorization = authHelper.authenticate(customer);
        clockHelper.setFixedTime(LocalDateTime.of(TEST_DATE, time));

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(simulation("10000.00", 12))
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("aprovado", equalTo(true))
            .body(matchesJsonSchemaInClasspath("schemas/loan-simulation-schema.json"));
    }

    @DataProvider
    public Object[][] simulationIntegrityScenarios() {
        return new Object[][] {
            {new BigDecimal("5110.00"), true},
            {new BigDecimal("5109.95"), false}
        };
    }

    @Test(dataProvider = "simulationIntegrityScenarios")
    public void shouldNotChangeAccountBalanceOrCreateLoan(BigDecimal income, boolean expectedApproval) {
        Customer customer = customerHelper.createCustomer(income);
        String authorization = authHelper.authenticate(customer);
        Long accountId = accountHelper.openCheckingAccount(authorization);
        BigDecimal initialBalance = accountHelper.getBalance(authorization, accountId);

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
        .when()
            .get("/api/emprestimos")
        .then()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("$", empty())
            .body(matchesJsonSchemaInClasspath("schemas/loan-list-schema.json"));

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(simulation("1000.00", 1))
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("aprovado", equalTo(expectedApproval))
            .body(matchesJsonSchemaInClasspath("schemas/loan-simulation-schema.json"));

        given()
            .spec(requestSpec)
            .header("Authorization", authorization)
        .when()
            .get("/api/emprestimos")
        .then()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("$", hasSize(0))
            .body(matchesJsonSchemaInClasspath("schemas/loan-list-schema.json"));

        BigDecimal finalBalance = accountHelper.getBalance(authorization, accountId);
        assertEquals(finalBalance.compareTo(initialBalance), 0, "A simulação não deve alterar o saldo da conta");
    }

    @Test
    public void shouldRejectSimulationWithoutToken() {
        given()
            .spec(requestSpec)
            .body(simulation("10000.00", 12))
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(401)
            .contentType(ContentType.JSON)
            .body("mensagem", equalTo("Autenticação necessária. Informe um token válido"));
    }

    @Test
    public void shouldRejectSimulationWithInvalidToken() {
        given()
            .spec(requestSpec)
            .header("Authorization", "Bearer invalid-token")
            .body(simulation("10000.00", 12))
        .when()
            .post("/api/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(401)
            .contentType(ContentType.JSON)
            .body("mensagem", equalTo("Autenticação necessária. Informe um token válido"));
    }

    private LoanSimulation simulation(String amount, int installments) {
        return LoanSimulation.builder()
            .amount(new BigDecimal(amount))
            .installments(installments)
            .build();
    }

    private BigDecimal calculatePriceInstallment(BigDecimal amount, int installments) {
        BigDecimal factor = BigDecimal.ONE.add(MONTHLY_RATE).pow(installments, FINANCIAL_PRECISION);
        BigDecimal numerator = amount.multiply(MONTHLY_RATE, FINANCIAL_PRECISION)
            .multiply(factor, FINANCIAL_PRECISION);
        BigDecimal denominator = factor.subtract(BigDecimal.ONE);
        return numerator.divide(denominator, FINANCIAL_PRECISION).setScale(2, RoundingMode.HALF_UP);
    }
}
