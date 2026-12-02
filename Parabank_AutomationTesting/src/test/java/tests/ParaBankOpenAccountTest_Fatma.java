
package tests;   // <-- ENGINEER'S PACKAGE: replace with your package, or delete this line
//
// ParaBank - Open Account automation tests (Java + Selenium 4 + TestNG, Chrome)
// Same 7 tests as the Python version:
//   TC-01 page loads (OA-01, OA-02)         TC-02 account types (OA-03)
//   TC-03 open CHECKING (OA-04, OA-05)      TC-04 overview + total (OA-06, OA-07)
//   TC-05 account details (OA-08)           TC-06 open SAVINGS (OA-09)
//   TC-07 unique account numbers (OA-10)
//
// To use JUnit 5 instead of TestNG: replace the org.testng imports with
// org.junit.jupiter.api.* , @BeforeClass -> @BeforeAll (static), @AfterClass -> @AfterAll (static),
// @Test(priority = n) -> @Test + @Order(n) with @TestMethodOrder(MethodOrderer.OrderAnnotation.class),
// and Assert.assertX(actual, expected) -> Assertions.assertX(expected, actual) (order is swapped).

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

public class ParaBankOpenAccountTest_Fatma {

    private static final String BASE_URL = "https://parabank.parasoft.com/parabank";
    private static final int TIMEOUT = 20;
    private static final boolean HEADLESS = false; // true = no visible browser window
    private static final String MIN_DEPOSIT = "$100.00";

    private WebDriver driver;

    // shared state across the tests (like the Python "session" fixture)
    private String password = "Passw0rd!";
    private Map<String, String> startingAccounts = new LinkedHashMap<>();
    private List<String[]> opened = new ArrayList<>(); // {type, number}

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------
    private String randomUsername() {
        String chars = "abcdefghijklmnopqrstuvwxyz0123456789";
        Random r = new Random();
        StringBuilder sb = new StringBuilder("fatma_qa_");
        for (int i = 0; i < 8; i++) {
            sb.append(chars.charAt(r.nextInt(chars.length())));
        }
        return sb.toString();
    }

    private <T> T waitFor(Function<WebDriver, T> condition) {
        return new WebDriverWait(driver, Duration.ofSeconds(TIMEOUT)).until(condition);
    }

    private void openMenu(String linkText) {
        waitFor(ExpectedConditions.elementToBeClickable(By.linkText(linkText))).click();
    }

    private WebElement openNewAccountPage() {
        openMenu("Open New Account");
        return waitFor(browser -> {
            List<WebElement> typeBoxes = browser.findElements(By.id("type"));
            List<WebElement> sourceBoxes = browser.findElements(By.id("fromAccountId"));
            if (typeBoxes.isEmpty() || sourceBoxes.isEmpty()) {
                return null;
            }
            if (new Select(typeBoxes.get(0)).getOptions().isEmpty()
                    || new Select(sourceBoxes.get(0)).getOptions().isEmpty()) {
                return null;
            }
            return typeBoxes.get(0);
        });
    }

    private String openAccount(String accountType) {
        openNewAccountPage();
        new Select(driver.findElement(By.id("type"))).selectByVisibleText(accountType);
        new Select(driver.findElement(By.id("fromAccountId"))).selectByIndex(0);
        driver.findElement(By.cssSelector("input[value='Open New Account']")).click();

        WebElement result = waitFor(ExpectedConditions.visibilityOfElementLocated(By.id("openAccountResult")));
        Assert.assertTrue(result.getText().contains("Account Opened!"),
                "Unexpected confirmation: " + result.getText());

        WebElement number = waitFor(ExpectedConditions.presenceOfElementLocated(By.id("newAccountId")));
        return number.getText().trim();
    }

    /** Returns accounts (number -> balance); the Total goes in the "Total" key. */
    private Map<String, String> parseOverview(WebDriver browser) {
        Map<String, String> accounts = new LinkedHashMap<>();
        String total = null;
        for (WebElement row : browser.findElements(By.cssSelector("#accountTable tr"))) {
            List<WebElement> cells = row.findElements(By.tagName("td"));
            if (cells.size() < 2) {
                continue;
            }
            String first = cells.get(0).getText().trim();
            String second = cells.get(1).getText().trim();
            if (first.equals("Total")) {
                total = second;
            } else if (first.matches("\\d+")) {
                accounts.put(first, second);
            }
        }
        if (total != null) {
            accounts.put("Total", total);
        }
        return accounts;
    }

    private Map<String, String> readOverview() {
        return waitFor(browser -> {
            Map<String, String> data = parseOverview(browser);
            Map<String, String> copy = new LinkedHashMap<>(data);
            copy.remove("Total");
            return copy.isEmpty() ? null : data;
        });
    }

    private double money(String value) {
        return Double.parseDouble(value.replace("$", "").replace(",", ""));
    }

    private Map<String, String> readAccountDetails(String accountNumber) {
        driver.get(BASE_URL + "/activity.htm?id=" + accountNumber);
        try {
            return waitFor(browser -> {
                if (browser.findElements(By.id("accountDetails")).isEmpty()) {
                    return null;
                }
                Map<String, String> values = new LinkedHashMap<>();
                for (String field : new String[] { "accountId", "accountType", "balance", "availableBalance" }) {
                    String text = browser.findElement(By.id(field)).getText().trim();
                    if (text.isEmpty()) {
                        return null;
                    }
                    values.put(field, text);
                }
                return values;
            });
        } catch (org.openqa.selenium.TimeoutException e) {
            throw new AssertionError("Account Details did not fill in for " + accountNumber
                    + ". url=" + driver.getCurrentUrl() + " title=" + driver.getTitle());
        }
    }

    // ------------------------------------------------------------------
    // Setup / teardown (browser + register one new customer)
    // ------------------------------------------------------------------
    @BeforeClass
    public void setUp() {
        ChromeOptions options = new ChromeOptions();
        if (HEADLESS) {
            options.addArguments("--headless=new");
        }
        options.addArguments("--window-size=1400,1000", "--no-sandbox",
                "--disable-dev-shm-usage", "--disable-gpu");
        driver = new ChromeDriver(options);

        String username = randomUsername();
        driver.get(BASE_URL + "/index.htm");
        openMenu("Register");

        Map<String, String> form = new LinkedHashMap<>();
        form.put("customer.firstName", "Fatma");
        form.put("customer.lastName", "Hassan");
        form.put("customer.address.street", "1 Testing Street");
        form.put("customer.address.city", "Assiut");
        form.put("customer.address.state", "Assiut");
        form.put("customer.address.zipCode", "71515");
        form.put("customer.phoneNumber", "01011586157");
        form.put("customer.ssn", "123456789");
        form.put("customer.username", username);
        form.put("customer.password", password);
        form.put("repeatedPassword", password);
        for (Map.Entry<String, String> entry : form.entrySet()) {
            WebElement element = waitFor(ExpectedConditions.presenceOfElementLocated(By.id(entry.getKey())));
            element.clear();
            element.sendKeys(entry.getValue());
        }
        driver.findElement(By.cssSelector("input[value='Register']")).click();

        waitFor(ExpectedConditions.presenceOfElementLocated(By.id("leftPanel")));
        openMenu("Accounts Overview");
        Map<String, String> accounts = readOverview();
        accounts.remove("Total");
        Assert.assertFalse(accounts.isEmpty(), "Registration should create one starting account");
        startingAccounts = accounts;
    }

    @AfterClass(alwaysRun = true)
    public void tearDown() {
        if (driver != null) {
            driver.quit();
        }
    }

    // ------------------------------------------------------------------
    // Tests (priority keeps the same order as the Python file)
    // ------------------------------------------------------------------
    @Test(priority = 1)
    public void test01_openAccountPageLoads() {
        openNewAccountPage();

        Assert.assertTrue(driver.findElement(By.id("type")).isDisplayed());
        Assert.assertTrue(driver.findElement(By.id("fromAccountId")).isDisplayed());
        Assert.assertTrue(driver.findElement(By.cssSelector("input[value='Open New Account']")).isDisplayed());
        Assert.assertTrue(driver.findElement(By.id("openAccountForm")).getText()
                .contains("minimum of $100.00 must be deposited"));
    }

    @Test(priority = 2)
    public void test02_accountTypeList() {
        openNewAccountPage();
        List<String> types = new ArrayList<>();
        for (WebElement option : new Select(driver.findElement(By.id("type"))).getOptions()) {
            types.add(option.getText().trim());
        }
        Assert.assertEquals(types, List.of("CHECKING", "SAVINGS"), "Unexpected account types: " + types);
    }

    @Test(priority = 3)
    public void test03_openCheckingAccount() {
        String newAccount = openAccount("CHECKING");

        Assert.assertTrue(newAccount.matches("\\d+"), "Account number should be numeric, got " + newAccount);
        Assert.assertFalse(startingAccounts.containsKey(newAccount), "Number must be new");
        opened.add(new String[] { "CHECKING", newAccount });
    }

    @Test(priority = 4, dependsOnMethods = "test03_openCheckingAccount")
    public void test04_newAccountInOverview() {
        String newAccount = opened.get(opened.size() - 1)[1];
        openMenu("Accounts Overview");
        Map<String, String> data = readOverview();
        String total = data.remove("Total");
        Map<String, String> accounts = data;

        Assert.assertTrue(accounts.containsKey(newAccount),
                newAccount + " missing from overview " + accounts.keySet());
        Assert.assertEquals(accounts.get(newAccount), MIN_DEPOSIT);

        double sum = 0;
        for (String balance : accounts.values()) {
            sum += money(balance);
        }
        Assert.assertNotNull(total);
        Assert.assertEquals(money(total), sum, 0.01);

        // OA-09: new account funded with $100 from the source account
        Map.Entry<String, String> first = startingAccounts.entrySet().iterator().next();
        Assert.assertEquals(money(accounts.get(first.getKey())), money(first.getValue()) - 100.00, 0.01);
    }

    @Test(priority = 5, dependsOnMethods = "test03_openCheckingAccount")
    public void test05_accountDetailsMatch() {
        String[] last = opened.get(opened.size() - 1);
        Map<String, String> details = readAccountDetails(last[1]);

        Assert.assertEquals(details.get("accountId"), last[1]);
        Assert.assertEquals(details.get("accountType").toUpperCase(), last[0]);
        Assert.assertEquals(details.get("balance"), MIN_DEPOSIT);
        Assert.assertEquals(details.get("availableBalance"), MIN_DEPOSIT);
    }

    @Test(priority = 6, dependsOnMethods = "test03_openCheckingAccount")
    public void test06_openSavingsAccount() {
        String newAccount = openAccount("SAVINGS");
        Assert.assertTrue(newAccount.matches("\\d+"));
        for (String[] item : opened) {
            Assert.assertNotEquals(newAccount, item[1]);
        }
        opened.add(new String[] { "SAVINGS", newAccount });

        Map<String, String> details = readAccountDetails(newAccount);
        Assert.assertEquals(details.get("accountType").toUpperCase(), "SAVINGS");
        Assert.assertEquals(details.get("balance"), MIN_DEPOSIT);
    }

    @Test(priority = 7, dependsOnMethods = { "test03_openCheckingAccount", "test06_openSavingsAccount" })
    public void test07_uniqueAccountNumbers() {
        Set<String> numbers = new HashSet<>();
        List<String> all = new ArrayList<>();
        for (String[] item : opened) {
            numbers.add(item[1]);
            all.add(item[1]);
        }
        Assert.assertEquals(numbers.size(), all.size(), "Duplicate account numbers: " + all);
        for (String n : numbers) {
            Assert.assertFalse(startingAccounts.containsKey(n));
        }

        openNewAccountPage();
        Set<String> options = new HashSet<>();
        for (WebElement option : new Select(driver.findElement(By.id("fromAccountId"))).getOptions()) {
            options.add(option.getText().trim());
        }
        Assert.assertTrue(options.containsAll(numbers));
    }
}
