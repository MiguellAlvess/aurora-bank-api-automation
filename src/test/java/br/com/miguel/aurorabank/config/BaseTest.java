package br.com.miguel.aurorabank.config;

import br.com.miguel.aurorabank.helpers.AccountHelper;
import br.com.miguel.aurorabank.helpers.AuthHelper;
import br.com.miguel.aurorabank.helpers.ClockHelper;
import br.com.miguel.aurorabank.helpers.CustomerHelper;
import br.com.miguel.aurorabank.helpers.LoanHelper;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;

public abstract class BaseTest {

    protected RequestSpecification requestSpec;
    protected CustomerHelper customerHelper;
    protected AuthHelper authHelper;
    protected AccountHelper accountHelper;
    protected ClockHelper clockHelper;
    protected LoanHelper loanHelper;

    @BeforeClass(alwaysRun = true)
    public void setUpApiClient() {
        String baseUrl = System.getenv().getOrDefault("AURORA_BASE_URL", "http://localhost:8080");
        requestSpec = new RequestSpecBuilder()
            .setBaseUri(baseUrl)
            .setContentType(ContentType.JSON)
            .setAccept(ContentType.JSON)
            .build();

        RestAssured.config = RestAssured.config().jsonConfig(RestAssured.config().getJsonConfig()
            .numberReturnType(io.restassured.path.json.config.JsonPathConfig.NumberReturnType.BIG_DECIMAL));
        customerHelper = new CustomerHelper(requestSpec);
        authHelper = new AuthHelper(requestSpec);
        accountHelper = new AccountHelper(requestSpec);
        clockHelper = new ClockHelper(requestSpec);
        loanHelper = new LoanHelper(requestSpec);
    }

    @AfterMethod(alwaysRun = true)
    public void restoreClock() {
        clockHelper.resetIfChanged();
    }
}
