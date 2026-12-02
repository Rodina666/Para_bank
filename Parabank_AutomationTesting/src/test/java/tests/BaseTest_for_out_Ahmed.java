package tests;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import java.time.Duration;

public class BaseTest_for_out_Ahmed {
    protected static final String BASE_URL = "https://parabank.parasoft.com/parabank/";
    protected static final String USERNAME = System.getProperty("pb.user", "john");
    protected static final String PASSWORD = System.getProperty("pb.pass", "demo");

    protected WebDriver driver;

    @BeforeMethod
    public void setUp() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1366,900");
        if (Boolean.getBoolean("headless")) {
            options.addArguments("--headless=new");
        }
        driver = new ChromeDriver(options);

        // >>> these three limits must be set BEFORE the first get(),
        // >>> otherwise index.htm can block for the default 5 minutes.
        driver.manage().timeouts()
                .pageLoadTimeout(Duration.ofSeconds(30))
                .scriptTimeout(Duration.ofSeconds(20))
                .implicitlyWait(Duration.ofSeconds(3));

        try {
            driver.get(BASE_URL + "index.htm");
        } catch (TimeoutException e) {
            // page still loading after 30s: stop it and let the test decide
            try {
                ((JavascriptExecutor) driver).executeScript("window.stop();");
            } catch (RuntimeException ignored) {
                // nothing left to stop
            }
        }
    }

    @AfterMethod(alwaysRun = true)
    public void tearDown() {
        if (driver != null) {
            try {
                driver.quit();
            } catch (RuntimeException ignored) {
                // a browser that will not shut down must not block the rest of the suite
            } finally {
                driver = null;
            }
        }
    }
}
