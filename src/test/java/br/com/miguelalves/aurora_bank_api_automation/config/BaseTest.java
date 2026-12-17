package br.com.miguelalves.aurora_bank_api_automation.config;

import br.com.miguelalves.aurora_bank_api_automation.helpers.AccountHelper;
import br.com.miguelalves.aurora_bank_api_automation.helpers.AuthHelper;
import br.com.miguelalves.aurora_bank_api_automation.helpers.ClockHelper;
import br.com.miguelalves.aurora_bank_api_automation.helpers.CustomerHelper;
import br.com.miguelalves.aurora_bank_api_automation.helpers.LoanHelper;
import br.com.miguelalves.aurora_bank_api_automation.requestSpecification.ApiRequestSpecification;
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
        requestSpec = ApiRequestSpecification.create();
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
