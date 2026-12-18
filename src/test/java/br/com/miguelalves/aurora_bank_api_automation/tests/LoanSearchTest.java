package br.com.miguelalves.aurora_bank_api_automation.tests;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.equalTo;
import static org.testng.Assert.assertEquals;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Map;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import br.com.miguelalves.aurora_bank_api_automation.config.BaseTest;
import br.com.miguelalves.aurora_bank_api_automation.entity.Customer;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

public class LoanSearchTest extends BaseTest {

    private static final BigDecimal HIGH_INCOME = new BigDecimal("100000.00");
    private static final BigDecimal LOAN_AMOUNT = new BigDecimal("1000.00");
    private static final BigDecimal MONTHLY_RATE = new BigDecimal("0.022");
    private static final LocalDateTime CONTRACT_TIME = LocalDateTime.of(2027, 1, 15, 10, 0);

    @Test
    public void shouldReturnActiveLoanDetails() {
        LoanContext context = prepareLoan(3);
        BigDecimal installmentValue = calculatePriceInstallment(LOAN_AMOUNT, 3);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}", context.loanId())
        .then()
            .statusCode(200)
            .body("id", equalTo(context.loanId().intValue()))
            .body("contaId", equalTo(context.accountId().intValue()))
            .body("valor", comparesEqualTo(LOAN_AMOUNT))
            .body("parcelas", equalTo(3))
            .body("taxaMensal", comparesEqualTo(MONTHLY_RATE))
            .body("valorParcela", comparesEqualTo(installmentValue))
            .body("valorTotal", comparesEqualTo(installmentValue.multiply(BigDecimal.valueOf(3))))
            .body("status", equalTo("ATIVO"))
            .body("parcelasPagas", equalTo(0))
            .body("contratadoEm", equalTo(CONTRACT_TIME.toString()))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));
    }

    @Test
    public void shouldReturnPartiallyPaidLoanDetails() {
        LoanContext context = prepareLoan(3);
        accountHelper.deposit(context.authorization(), context.accountId(), new BigDecimal("2000.00"));
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));
        payInstallment(context, 1);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}", context.loanId())
        .then()
            .statusCode(200)
            .body("status", equalTo("ATIVO"))
            .body("parcelasPagas", equalTo(1))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));
    }

    @Test
    public void shouldReturnSettledLoanDetails() {
        LoanContext context = prepareLoan(2);
        accountHelper.deposit(context.authorization(), context.accountId(), new BigDecimal("2000.00"));
        clockHelper.setFixedTime(LocalDateTime.of(2027, 2, 15, 10, 0));
        payInstallment(context, 1);
        clockHelper.setFixedTime(LocalDateTime.of(2027, 3, 15, 10, 0));
        payInstallment(context, 2);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}", context.loanId())
        .then()
            .statusCode(200)
            .body("status", equalTo("QUITADO"))
            .body("parcelasPagas", equalTo(2))
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));
    }

    @Test
    public void shouldReturnNotFoundForNonexistentLoan() {
        LoanContext context = prepareLoan(1);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}", Long.MAX_VALUE)
        .then()
            .statusCode(404)
            .body("mensagem", equalTo("Empréstimo não encontrado"));
    }

    @Test
    public void shouldRejectAccessToAnotherCustomersLoan() {
        LoanContext owner = prepareLoan(1);
        Customer otherCustomer = customerHelper.createCustomer(HIGH_INCOME);
        String otherAuthorization = authHelper.authenticate(otherCustomer);

        given()
            .spec(requestSpec)
            .header("Authorization", otherAuthorization)
        .when()
            .get("/api/emprestimos/{id}", owner.loanId())
        .then()
            .statusCode(403)
            .body("mensagem", equalTo("Este empréstimo pertence a outro cliente"));
    }

    @Test
    public void shouldKeepLoanListAndDetailsConsistent() {
        LoanContext context = prepareLoan(3);
        Response listResponse = given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos");
        Response detailsResponse = given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos/{id}", context.loanId());

        listResponse.then().statusCode(200).body(matchesJsonSchemaInClasspath("schemas/loan-list-schema.json"));
        detailsResponse.then().statusCode(200)
            .body(matchesJsonSchemaInClasspath("schemas/loan-response-schema.json"));

        Map<String, Object> listedLoan = listResponse.jsonPath().getMap("find { it.id == %d }".formatted(
            context.loanId()));
        assertEquals(listedLoan.get("valor"), detailsResponse.jsonPath().get("valor"));
        assertEquals(listedLoan.get("parcelas"), detailsResponse.jsonPath().get("parcelas"));
        assertEquals(listedLoan.get("status"), detailsResponse.jsonPath().get("status"));
        assertEquals(listedLoan.get("parcelasPagas"), detailsResponse.jsonPath().get("parcelasPagas"));
    }

    @DataProvider
    public Object[][] invalidAuthorizations() {
        return new Object[][] {
            {null},
            {"Bearer invalid-token"}
        };
    }

    @Test(dataProvider = "invalidAuthorizations")
    public void shouldRejectUnauthenticatedLoanSearch(String authorization) {
        LoanContext context = prepareLoan(1);
        RequestSpecification request = given().spec(requestSpec);
        if (authorization != null) {
            request.header("Authorization", authorization);
        }

        request
        .when()
            .get("/api/emprestimos/{id}", context.loanId())
        .then()
            .statusCode(401)
            .body("mensagem", equalTo("Autenticação necessária. Informe um token válido"));
    }

    @Test
    public void shouldAllowLoanQueriesOutsideBusinessHours() {
        LoanContext context = prepareLoan(3);
        clockHelper.setFixedTime(LocalDateTime.of(2027, 1, 15, 20, 0));

        given().spec(requestSpec).header("Authorization", context.authorization())
            .get("/api/emprestimos").then().statusCode(200);
        given().spec(requestSpec).header("Authorization", context.authorization())
            .get("/api/emprestimos/{id}", context.loanId()).then().statusCode(200);
        given().spec(requestSpec).header("Authorization", context.authorization())
            .get("/api/emprestimos/{id}/parcelas", context.loanId()).then().statusCode(200);
    }

    private LoanContext prepareLoan(int installments) {
        Customer customer = customerHelper.createCustomer(HIGH_INCOME);
        String authorization = authHelper.authenticate(customer);
        Long accountId = accountHelper.openCheckingAccount(authorization);
        clockHelper.setFixedTime(CONTRACT_TIME);
        Long loanId = loanHelper.createLoan(authorization, customer, accountId, LOAN_AMOUNT, installments);
        return new LoanContext(authorization, accountId, loanId);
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

    private BigDecimal calculatePriceInstallment(BigDecimal amount, int installments) {
        BigDecimal factor = BigDecimal.ONE.add(MONTHLY_RATE).pow(installments, MathContext.DECIMAL128);
        BigDecimal numerator = amount.multiply(MONTHLY_RATE, MathContext.DECIMAL128)
            .multiply(factor, MathContext.DECIMAL128);
        return numerator.divide(factor.subtract(BigDecimal.ONE), MathContext.DECIMAL128)
            .setScale(2, RoundingMode.HALF_UP);
    }

    private record LoanContext(String authorization, Long accountId, Long loanId) {
    }
}
