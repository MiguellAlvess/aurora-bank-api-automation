package br.com.miguelalves.aurora_bank_api_automation.helpers;

import static io.restassured.RestAssured.given;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;

import br.com.miguelalves.aurora_bank_api_automation.entity.Customer;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

public class CustomerHelper {

    private static final String TEST_PASSWORD = "Aurora@123";

    private final RequestSpecification requestSpec;

    public CustomerHelper(RequestSpecification requestSpec) {
        this.requestSpec = requestSpec;
    }

    public Customer createCustomer(BigDecimal monthlyIncome) {
        String cpf = generateCpf();
        Customer customer = Customer.builder()
            .name("Cliente Automação")
            .cpf(cpf)
            .email("cliente." + cpf + "@example.com")
            .birthDate(LocalDate.of(1990, 1, 15))
            .monthlyIncome(monthlyIncome)
            .password(TEST_PASSWORD)
            .build();

        Long customerId = given()
            .spec(requestSpec)
            .body(customer)
        .when()
            .post("/api/clientes")
        .then()
            .statusCode(201)
            .contentType(ContentType.JSON)
            .extract()
            .jsonPath()
            .getLong("id");

        customer.setId(customerId);
        return customer;
    }

    private String generateCpf() {
        int base = ThreadLocalRandom.current().nextInt(100_000_000, 1_000_000_000);
        String firstNineDigits = String.format("%09d", base);
        int firstCheckDigit = calculateCheckDigit(firstNineDigits, 10);
        int secondCheckDigit = calculateCheckDigit(firstNineDigits + firstCheckDigit, 11);
        return firstNineDigits + firstCheckDigit + secondCheckDigit;
    }

    private int calculateCheckDigit(String digits, int initialWeight) {
        int sum = 0;
        for (int index = 0; index < digits.length(); index++) {
            sum += Character.getNumericValue(digits.charAt(index)) * (initialWeight - index);
        }
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }
}
