package tests;

import org.testng.Assert;
import org.testng.annotations.Test;

import tests.RegisterPage_Ragaa;

public class RegisterTest_Ragaa extends BaseTest_Ragaa {

    @Test(description = "REG-01 a new customer is created and logged in")
    public void newCustomerIsCreated() {
        String user = "qa" + (System.currentTimeMillis() % 100000000L);
        RegisterPage_Ragaa page = new RegisterPage_Ragaa(driver).open(baseUrl);
        page.fill("QA", "Tester", "12 Nile Street", "Cairo", "Cairo", "11511",
                "01012345678", "123456789", user, "Bank@2026", "Bank@2026");
        page.submit();
        Assert.assertTrue(driver.getPageSource().contains("Your account was created successfully"));
    }

    @Test(description = "REG-22 mismatched passwords are refused")
    public void mismatchedPasswordsAreRefused() {
        RegisterPage_Ragaa page = new RegisterPage_Ragaa(driver).open(baseUrl);
        page.fill("QA", "Tester", "12 Nile Street", "Cairo", "Cairo", "11511",
                "01012345678", "123456789", "qa" + (System.currentTimeMillis() % 100000000L), "Bank@2026", "Other@2026");
        page.submit();
        Assert.assertTrue(driver.getPageSource().contains("Passwords did not match"));
    }
}
