package br.com.miguelalves.aurora_bank_api_automation.helpers;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import java.time.LocalDateTime;
import java.util.Map;

import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

public class ClockHelper {

    private final RequestSpecification requestSpec;
    private boolean changed;

    public ClockHelper(RequestSpecification requestSpec) {
        this.requestSpec = requestSpec;
    }

    public void setFixedTime(LocalDateTime dateTime) {
        given()
                .spec(requestSpec)
                .body(Map.of("dataHora", dateTime.toString(), "fixo", true))
                .when()
                .put("/api/suporte/relogio")
                .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("dataHora", equalTo(dateTime.toString()))
                .body("fixo", equalTo(true));
        changed = true;
    }

    public void resetIfChanged() {
        if (!changed) {
            return;
        }
        reset();
    }

    public void reset() {
        given()
                .spec(requestSpec)
                .when()
                .delete("/api/suporte/relogio")
                .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("fixo", equalTo(false));
        changed = false;
    }
}
