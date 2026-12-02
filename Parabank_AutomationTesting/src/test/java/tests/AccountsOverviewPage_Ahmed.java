package tests;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

public class AccountsOverviewPage_Ahmed {
    private final WebDriver driver;

    private final By heading = By.xpath("//h1[normalize-space()='Accounts Overview']");
    private final By logoutLink = By.linkText("Log Out");
    private final By accountsTable = By.id("accountTable");

    public AccountsOverviewPage_Ahmed(WebDriver driver) {
        this.driver = driver;
    }

    public boolean isDisplayed() {
        return !driver.findElements(heading).isEmpty() && driver.findElement(heading).isDisplayed();
    }

    public boolean isAccountsTableDisplayed() {
        return !driver.findElements(accountsTable).isEmpty();
    }

    public boolean isLogoutLinkDisplayed() {
        return !driver.findElements(logoutLink).isEmpty();
    }

    public LoginPage_for_out_Ahmed logout() {
        driver.findElement(logoutLink).click();
        return new LoginPage_for_out_Ahmed(driver);
    }
}
