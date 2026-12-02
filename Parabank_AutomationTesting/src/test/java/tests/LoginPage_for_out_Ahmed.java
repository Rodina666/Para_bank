package tests;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

public class LoginPage_for_out_Ahmed {
    private final WebDriver driver;

    private final By username = By.name("username");
    private final By password = By.name("password");
    private final By loginButton = By.cssSelector("input[value='Log In']");
    private final By loginHeading = By.xpath("//h2[normalize-space()='Customer Login']");
    private final By error = By.cssSelector("p.error");

    public LoginPage_for_out_Ahmed(WebDriver driver) {
        this.driver = driver;
    }

    public AccountsOverviewPage_Ahmed login(String user, String pass) {
        driver.findElement(username).clear();
        driver.findElement(username).sendKeys(user);
        driver.findElement(password).clear();
        driver.findElement(password).sendKeys(pass);
        driver.findElement(loginButton).click();
        return new AccountsOverviewPage_Ahmed(driver);
    }

    public boolean isLoginFormDisplayed() {
        return !driver.findElements(loginHeading).isEmpty()
                && driver.findElement(loginHeading).isDisplayed();
    }

    public String getErrorText() {
        return driver.findElements(error).isEmpty() ? "" : driver.findElement(error).getText();
    }
}
