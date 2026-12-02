package tests;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

public class RegisterPage_Ragaa {
    private final WebDriver driver;

    private final By firstName = By.id("customer.firstName");
    private final By lastName = By.id("customer.lastName");
    private final By address = By.id("customer.address.street");
    private final By city = By.id("customer.address.city");
    private final By state = By.id("customer.address.state");
    private final By zipCode = By.id("customer.address.zipCode");
    private final By phone = By.id("customer.phoneNumber");
    private final By ssn = By.id("customer.ssn");
    private final By username = By.id("customer.username");
    private final By password = By.id("customer.password");
    private final By confirm = By.id("repeatedPassword");
    private final By submit = By.cssSelector("input[value='Register']");

    public RegisterPage_Ragaa(WebDriver driver) {
        this.driver = driver;
    }

    public RegisterPage_Ragaa open(String baseUrl) {
        driver.get(baseUrl + "/register.htm");
        return this;
    }

    public void fill(String first, String last, String street, String cityName, String stateName,
                     String zip, String phoneNumber, String ssnNumber, String user, String pass, String confirmPass) {
        driver.findElement(firstName).sendKeys(first);
        driver.findElement(lastName).sendKeys(last);
        driver.findElement(address).sendKeys(street);
        driver.findElement(city).sendKeys(cityName);
        driver.findElement(state).sendKeys(stateName);
        driver.findElement(zipCode).sendKeys(zip);
        driver.findElement(phone).sendKeys(phoneNumber);
        driver.findElement(ssn).sendKeys(ssnNumber);
        driver.findElement(username).sendKeys(user);
        driver.findElement(password).sendKeys(pass);
        driver.findElement(confirm).sendKeys(confirmPass);
    }

    public void submit() {
        driver.findElement(submit).click();
    }
}
