package br.com.miguelalves.aurora_bank_api_automation.tests;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import br.com.miguelalves.aurora_bank_api_automation.config.BaseTest;
import br.com.miguelalves.aurora_bank_api_automation.entity.Customer;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

public class LoanListTest extends BaseTest {

    private static final BigDecimal HIGH_INCOME = new BigDecimal("100000.00");
    private static final BigDecimal LOAN_AMOUNT = new BigDecimal("1000.00");
    private static final int INSTALLMENTS = 12;

    @Test
    public void shouldReturnEmptyLoanListForCustomerWithoutLoans() {
        CustomerContext context = prepareCustomer();

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos")
        .then()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("$", empty())
            .body(matchesJsonSchemaInClasspath("schemas/loan-list-schema.json"));
    }

    @Test
    public void shouldListPreparedCustomerLoan() {
        CustomerContext context = prepareCustomer();
        clockHelper.setFixedTime(LocalDateTime.of(2027, 1, 10, 10, 0));
        Long loanId = createLoan(context, LOAN_AMOUNT, INSTALLMENTS);

        given()
            .spec(requestSpec)
            .header("Authorization", context.authorization())
        .when()
            .get("/api/emprestimos")
        .then()
            .statusCode(200)
            .body("$", hasSize(1))
            .body("[0].id", equalTo(loanId.intValue()))
            .body("[0].contaId", equalTo(context.accountId().intValue()))
            .body("[0].valor", comparesEqualTo(LOAN_AMOUNT))
            .body("[0].parcelas", equalTo(INSTALLMENTS))
            .body("[0].status", equalTo("ATIVO"))
            .body("[0].parcelasPagas", equalTo(0))
            .body("[0].contratadoEm", equalTo("2027-01-10T10:00:00"))
            .body(matchesJsonSchemaInClasspath("schemas/loan-list-schema.json"));
    }

    @Test
    public void shouldListAllCustomerLoans() {
        CustomerContext context = prepareCustomer();
        Long firstLoanId = createLoanAt(context, new BigDecimal("1000.00"), LocalDateTime.of(2027, 1, 10, 10, 0));
        Long secondLoanId = createLoanAt(context, new BigDecimal("1200.00"), LocalDateTime.of(2027, 1, 15, 10, 0));
        Long thirdLoanId = createLoanAt(context, new BigDecimal("1400.00"), LocalDateTime.of(2027, 1, 20, 10, 0));

        Response response = listLoans(context.authorization());
        response.then()
            .statusCode(200)
            .body("$", hasSize(3))
            .body(matchesJsonSchemaInClasspath("schemas/loan-list-schema.json"));

        response.then().body("id", containsInAnyOrder(firstLoanId.intValue(), secondLoanId.intValue(),
            thirdLoanId.intValue()));
    }

    @Test
    public void shouldListLoansFromNewestToOldest() {
        CustomerContext context = prepareCustomer();
        Long middleLoanId = createLoanAt(context, LOAN_AMOUNT, LocalDateTime.of(2027, 2, 15, 10, 0));
        Long newestLoanId = createLoanAt(context, LOAN_AMOUNT, LocalDateTime.of(2027, 2, 20, 10, 0));
        Long oldestLoanId = createLoanAt(context, LOAN_AMOUNT, LocalDateTime.of(2027, 2, 10, 10, 0));

        Response response = listLoans(context.authorization());
        List<Long> returnedIds = response.then()
            .statusCode(200)
            .extract()
            .jsonPath()
            .getList("id", Long.class);

        assertEquals(returnedIds, List.of(newestLoanId, middleLoanId, oldestLoanId));
    }

    @Test
    public void shouldOnlyListAuthenticatedCustomerLoans() {
        CustomerContext firstCustomer = prepareCustomer();
        CustomerContext secondCustomer = prepareCustomer();
        clockHelper.setFixedTime(LocalDateTime.of(2027, 3, 10, 10, 0));
        Long firstLoanId = createLoan(firstCustomer, LOAN_AMOUNT, INSTALLMENTS);
        Long secondLoanId = createLoan(secondCustomer, LOAN_AMOUNT, INSTALLMENTS);

        List<Long> firstCustomerIds = listLoans(firstCustomer.authorization()).then()
            .statusCode(200)
            .extract()
            .jsonPath()
            .getList("id", Long.class);
        List<Long> secondCustomerIds = listLoans(secondCustomer.authorization()).then()
            .statusCode(200)
            .extract()
            .jsonPath()
            .getList("id", Long.class);

        assertEquals(firstCustomerIds, List.of(firstLoanId));
        assertFalse(firstCustomerIds.contains(secondLoanId));
        assertEquals(secondCustomerIds, List.of(secondLoanId));
        assertFalse(secondCustomerIds.contains(firstLoanId));
    }

    @DataProvider
    public Object[][] invalidAuthorizations() {
        return new Object[][] {
            {null},
            {"Bearer invalid-token"}
        };
    }

    @Test(dataProvider = "invalidAuthorizations")
    public void shouldRejectUnauthenticatedLoanList(String authorization) {
        RequestSpecification request = given().spec(requestSpec);
        if (authorization != null) {
            request.header("Authorization", authorization);
        }

        request
        .when()
            .get("/api/emprestimos")
        .then()
            .statusCode(401)
            .body("mensagem", equalTo("Autenticação necessária. Informe um token válido"));
    }

    private CustomerContext prepareCustomer() {
        Customer customer = customerHelper.createCustomer(HIGH_INCOME);
        String authorization = authHelper.authenticate(customer);
        Long accountId = accountHelper.openCheckingAccount(authorization);
        return new CustomerContext(customer, authorization, accountId);
    }

    private Long createLoanAt(CustomerContext context, BigDecimal amount, LocalDateTime contractedAt) {
        clockHelper.setFixedTime(contractedAt);
        return createLoan(context, amount, INSTALLMENTS);
    }

    private Long createLoan(CustomerContext context, BigDecimal amount, int installments) {
        return loanHelper.createLoan(context.authorization(), context.customer(), context.accountId(), amount,
            installments);
    }

    private Response listLoans(String authorization) {
        return given()
            .spec(requestSpec)
            .header("Authorization", authorization)
        .when()
            .get("/api/emprestimos");
    }

    private record CustomerContext(Customer customer, String authorization, Long accountId) {
    }
}
