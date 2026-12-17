package br.com.miguelalves.aurora_bank_api_automation.tests;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import br.com.miguelalves.aurora_bank_api_automation.config.BaseTest;
import br.com.miguelalves.aurora_bank_api_automation.entity.Customer;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

public class LoanScheduleTest extends BaseTest {

    private static final LocalDate TEST_DATE = LocalDate.of(2026, 12, 14);
    private static final String OUTSIDE_BUSINESS_HOURS_MESSAGE =
        "Empréstimo só pode ser solicitado entre 8h e 19h. Por favor, tente novamente dentro desse horário";

    private String authorization;

    @BeforeClass(alwaysRun = true)
    public void prepareAuthenticatedCustomer() {
        Customer customer = customerHelper.createCustomer(new BigDecimal("5000.00"));
        authorization = authHelper.authenticate(customer);
    }

    @DataProvider
    public Object[][] businessHours() {
        return new Object[][] {
            {LocalTime.of(7, 59, 59), false},
            {LocalTime.of(8, 0), true},
            {LocalTime.of(8, 0, 1), true},
            {LocalTime.of(12, 0), true},
            {LocalTime.of(18, 59, 59), true},
            {LocalTime.of(19, 0), false},
            {LocalTime.of(19, 0, 1), false},
            {LocalTime.of(20, 0), false}
        };
    }

    @Test(dataProvider = "businessHours")
    public void shouldReturnExpectedPermissionAccordingToBusinessHours(LocalTime time, boolean expectedPermission) {
        LocalDateTime fixedDateTime = LocalDateTime.of(TEST_DATE, time);
        clockHelper.setFixedTime(fixedDateTime);

        ValidatableResponse response = given()
            .spec(requestSpec)
            .header("Authorization", authorization)
        .when()
            .get("/api/emprestimos/horario")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("permitido", equalTo(expectedPermission))
            .body("abertura", equalTo("08:00:00"))
            .body("fechamento", equalTo("19:00:00"))
            .body("agora", equalTo(fixedDateTime.toString()))
            .body(matchesJsonSchemaInClasspath("schemas/loan-schedule-schema.json"));

        if (expectedPermission) {
            response.body("mensagem", nullValue());
        } else {
            response.body("mensagem", equalTo(OUTSIDE_BUSINESS_HOURS_MESSAGE));
        }
    }

    @Test
    public void shouldRejectRequestWithoutToken() {
        given()
            .spec(requestSpec)
        .when()
            .get("/api/emprestimos/horario")
        .then()
            .log().ifValidationFails()
            .statusCode(401)
            .contentType(ContentType.JSON)
            .body("mensagem", equalTo("Autenticação necessária. Informe um token válido"));
    }

    @Test
    public void shouldRejectRequestWithInvalidToken() {
        given()
            .spec(requestSpec)
            .header("Authorization", "Bearer invalid-token")
        .when()
            .get("/api/emprestimos/horario")
        .then()
            .log().ifValidationFails()
            .statusCode(401)
            .contentType(ContentType.JSON)
            .body("mensagem", equalTo("Autenticação necessária. Informe um token válido"));
    }
}
