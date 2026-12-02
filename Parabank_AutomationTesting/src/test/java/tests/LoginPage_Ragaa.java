package tests;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

public class LoginPage_Ragaa {
    private final WebDriver driver;

    private final By username = By.name("username");
    private final By password = By.name("password");
    private final By submit = By.cssSelector("input[value='Log In']");
    // ParaBank writes its message into an element with class "error".
    private final By error = By.cssSelector("p.error, .error");

    public LoginPage_Ragaa(WebDriver driver) {
        this.driver = driver;
    }

    public LoginPage_Ragaa open(String baseUrl) {
        driver.get(baseUrl + "/index.htm");
        return this;
    }

    public void login(String user, String pass) {
        driver.findElement(username).sendKeys(user);
        driver.findElement(password).sendKeys(pass);
        driver.findElement(submit).click();
    }

    public String errorText() {
        return driver.findElement(error).getText();
    }

    public String currentUrl() {
        return driver.getCurrentUrl();
    }
}
