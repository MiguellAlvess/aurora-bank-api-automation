package br.com.miguel.aurorabank.helpers;

import static io.restassured.RestAssured.given;

import java.util.Map;

import br.com.miguel.aurorabank.entity.Customer;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

public class AuthHelper {

    private final RequestSpecification requestSpec;

    public AuthHelper(RequestSpecification requestSpec) {
        this.requestSpec = requestSpec;
    }

    public String authenticate(Customer customer) {
        String token = given()
                .spec(requestSpec)
                .body(Map.of("cpf", customer.getCpf(), "senha", customer.getPassword()))
                .when()
                .post("/api/auth/login")
                .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .extract()
                .path("token");
        return "Bearer " + token;
    }
}
