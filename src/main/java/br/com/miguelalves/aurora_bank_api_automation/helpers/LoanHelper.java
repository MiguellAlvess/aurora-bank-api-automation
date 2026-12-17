package br.com.miguelalves.aurora_bank_api_automation.helpers;

import static io.restassured.RestAssured.given;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import br.com.miguelalves.aurora_bank_api_automation.entity.Customer;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

public class LoanHelper {

    private final RequestSpecification requestSpec;

    public LoanHelper(RequestSpecification requestSpec) {
        this.requestSpec = requestSpec;
    }

    public Long createLoan(String authorization, Customer customer, Long accountId, BigDecimal amount,
                           int installments) {
        Map<String, Object> request = new HashMap<>();
        request.put("contaId", accountId);
        request.put("valor", amount);
        request.put("parcelas", installments);
        request.put("email", customer.getEmail());
        request.put("senha", customer.getPassword());

        return given()
            .spec(requestSpec)
            .header("Authorization", authorization)
            .body(request)
        .when()
            .post("/api/emprestimos")
        .then()
            .statusCode(201)
            .contentType(ContentType.JSON)
            .extract()
            .jsonPath()
            .getLong("id");
    }
}
