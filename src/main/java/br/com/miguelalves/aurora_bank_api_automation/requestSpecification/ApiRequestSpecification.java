package br.com.miguelalves.aurora_bank_api_automation.requestSpecification;

import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.path.json.config.JsonPathConfig;
import io.restassured.specification.RequestSpecification;

public final class ApiRequestSpecification {

    private static final String DEFAULT_BASE_URL = "http://localhost:8080";

    private ApiRequestSpecification() {
    }

    public static RequestSpecification create() {
        String baseUrl = System.getenv().getOrDefault("AURORA_BASE_URL", DEFAULT_BASE_URL);
        RestAssured.config = RestAssured.config().jsonConfig(RestAssured.config().getJsonConfig()
            .numberReturnType(JsonPathConfig.NumberReturnType.BIG_DECIMAL));

        return new RequestSpecBuilder()
            .setBaseUri(baseUrl)
            .setContentType(ContentType.JSON)
            .setAccept(ContentType.JSON)
            .build();
    }
}
