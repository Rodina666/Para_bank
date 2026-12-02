package tests;

import org.testng.Assert;
import org.testng.annotations.Test;

import tests.LoginPage_Ragaa;

public class LoginTest_Ragaa extends BaseTest_Ragaa {

    @Test(description = "LGN-01 valid credentials open the accounts overview")
    public void validLoginOpensOverview() {
        LoginPage_Ragaa page = new LoginPage_Ragaa(driver).open(baseUrl);
        page.login(System.getProperty("parabankUser", "john"), System.getProperty("parabankPass", "demo"));
        Assert.assertTrue(page.currentUrl().contains("overview.htm"), "expected the accounts overview");
    }

    @Test(description = "LGN-03 and LGN-04 one generic message for a bad password or unknown user")
    public void wrongCredentialsShowGenericError() {
        LoginPage_Ragaa page = new LoginPage_Ragaa(driver).open(baseUrl);
        page.login("nobody.qa.0001", "WrongPass1");
        Assert.assertTrue(page.errorText().contains("could not be verified"));
    }
}
