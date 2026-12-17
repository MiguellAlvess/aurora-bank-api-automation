package br.com.miguelalves.aurora_bank_api_automation.helpers;

import static io.restassured.RestAssured.given;

import java.math.BigDecimal;
import java.util.Map;

import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

public class AccountHelper {

    private final RequestSpecification requestSpec;

    public AccountHelper(RequestSpecification requestSpec) {
        this.requestSpec = requestSpec;
    }

    public Long openCheckingAccount(String authorization) {
        return openAccount(authorization, "CORRENTE");
    }

    public Long openSavingsAccount(String authorization) {
        return openAccount(authorization, "POUPANCA");
    }

    private Long openAccount(String authorization, String type) {
        return given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(Map.of("tipo", type))
        .when()
            .post("/api/contas")
        .then()
            .statusCode(201)
            .contentType(ContentType.JSON)
            .extract()
            .jsonPath()
            .getLong("id");
    }

    public BigDecimal getBalance(String authorization, Long accountId) {
        return given()
            .spec(requestSpec)
            .header("Authorization", authorization)
        .when()
            .get("/api/contas")
        .then()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .extract()
            .jsonPath()
            .getList("findAll { it.id == %d }.saldo".formatted(accountId), BigDecimal.class)
            .stream()
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Account not found: " + accountId));
    }

    public BigDecimal deposit(String authorization, Long accountId, BigDecimal amount) {
        return given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(Map.of("valor", amount))
        .when()
            .post("/api/contas/{id}/deposito", accountId)
        .then()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .extract()
            .path("saldo");
    }
}
