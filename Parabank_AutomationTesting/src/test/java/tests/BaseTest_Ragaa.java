package tests;

import java.time.Duration;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

public class BaseTest_Ragaa {
    protected WebDriver driver;
    protected String baseUrl = System.getProperty("baseUrl", "https://parabank.parasoft.com/parabank");

    @BeforeMethod
    public void setUp() {
        // Selenium Manager downloads the matching driver, so no setup is needed.
        driver = new ChromeDriver();
        driver.manage().window().maximize();
        driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(5));
    }

    @AfterMethod
    public void tearDown() {
        if (driver != null) {
            driver.quit();
        }
    }
}
