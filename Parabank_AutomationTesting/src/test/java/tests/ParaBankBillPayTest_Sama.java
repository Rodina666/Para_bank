package tests;
// ParaBank - Bill Pay automation tests (Java + Selenium 4 + TestNG, Chrome)
// Member 5 - Bill Pay (paying bills and verifying the result of the operation).
// Same structure as ParaBankOpenAccountTest: one new customer is registered in @BeforeClass,
// the tests then run in priority order on the same session.
//
//   TC-01 Bill Pay page loads and shows the form            (BP-01)
//   TC-02 Valid payment completes ("Bill Payment Complete") (BP-02, BP-03)
//   TC-03 Overview balance drops by the paid amount         (BP-04)
//   TC-04 Account Activity lists "Bill Payment to <payee>"  (BP-05)
//   TC-05 Decimal amount (25.50) is accepted                (BP-06)
//   TC-06 Account numbers that do not match are rejected    (BP-07)
//   TC-07 Empty form shows the "required" messages          (BP-08)
//   TC-08 Non-numeric amount is rejected                    (BP-09)
// (BP-xx = the Bill Pay manual test case IDs in the manual test cases document.)
//
// STATUS: written from the live ParaBank Bill Pay page, NOT RUN yet by the tester.
// Expected results below are the correct behaviour; record the real outcome of your own run.
//
// To use JUnit 5 instead of TestNG: replace the org.testng imports with
// org.junit.jupiter.api.* , @BeforeClass -> @BeforeAll (static), @AfterClass -> @AfterAll (static),
// @Test(priority = n) -> @Test + @Order(n) with @TestMethodOrder(MethodOrderer.OrderAnnotation.class),
// and Assert.assertX(actual, expected) -> Assertions.assertX(expected, actual) (order is swapped).

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

public class ParaBankBillPayTest_Sama {

    private static final String BASE_URL = "https://parabank.parasoft.com/parabank";
    private static final int TIMEOUT = 20;
    private static final boolean HEADLESS = false; // true = no visible browser window

    private static final String PAYEE_NAME = "Electric Co";

    private WebDriver driver;

    // shared state across the tests
    private String password = "Passw0rd!";
    private String accountNumber;      // the customer's starting account
    private double balanceBefore;      // balance before the first valid payment
    private double balanceAfterFirst;  // balance after the first valid payment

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

    private double money(String value) {
        return Double.parseDouble(value.replace("$", "").replace(",", "").trim());
    }

    private void openBillPayPage() {
        openMenu("Bill Pay");
        waitFor(ExpectedConditions.visibilityOfElementLocated(By.name("payee.name")));
        // wait until the "From account" list is filled in
        waitFor(browser -> browser.findElements(By.cssSelector("select[name='fromAccountId'] option")).isEmpty()
                ? null : Boolean.TRUE);
    }

    private void type(String fieldName, String value) {
        WebElement field = driver.findElement(By.name(fieldName));
        field.clear();
        field.sendKeys(value);
    }

    /** Fills the Bill Pay form (account and verify account are the same number) without sending it. */
    private void fillForm(String payee, String payeeAccount, String verifyAccount, String amount) {
        type("payee.name", payee);
        type("payee.address.street", "5 Main Street");
        type("payee.address.city", "Cairo");
        type("payee.address.state", "Cairo");
        type("payee.address.zipCode", "11511");
        type("payee.phoneNumber", "0225551234");
        type("payee.accountNumber", payeeAccount);
        type("verifyAccount", verifyAccount);
        type("amount", amount);
    }

    private void sendPayment() {
        driver.findElement(By.cssSelector("input[value='Send Payment']")).click();
    }

    /** Opens Bill Pay, pays and waits for the "Bill Payment Complete" block. */
    private WebElement payBill(String payee, String amount) {
        openBillPayPage();
        fillForm(payee, "12345", "12345", amount);
        sendPayment();
        WebElement result = waitFor(ExpectedConditions.visibilityOfElementLocated(By.id("billpayResult")));
        Assert.assertTrue(result.getText().contains("Bill Payment Complete"),
                "Unexpected result: " + result.getText());
        return result;
    }

    /** Text of every validation message that is currently visible on the Bill Pay form. */
    private String visibleErrors() {
        StringBuilder sb = new StringBuilder();
        for (WebElement e : driver.findElements(By.cssSelector("[id^='validationModel']"))) {
            String text = e.getText().trim();
            if (!text.isEmpty()) {
                sb.append(text).append(" | ");
            }
        }
        return sb.toString();
    }

    private String waitForErrors() {
        return waitFor(browser -> {
            String errors = visibleErrors();
            return errors.isEmpty() ? null : errors;
        });
    }

    private Map<String, String> readOverview() {
        return waitFor(browser -> {
            Map<String, String> accounts = new LinkedHashMap<>();
            for (WebElement row : browser.findElements(By.cssSelector("#accountTable tr"))) {
                List<WebElement> cells = row.findElements(By.tagName("td"));
                if (cells.size() < 2) {
                    continue;
                }
                String first = cells.get(0).getText().trim();
                if (first.matches("\\d+")) {
                    accounts.put(first, cells.get(1).getText().trim());
                }
            }
            return accounts.isEmpty() ? null : accounts;
        });
    }

    private double overviewBalance() {
        openMenu("Accounts Overview");
        return money(readOverview().get(accountNumber));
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
        Assert.assertFalse(accounts.isEmpty(), "Registration should create one starting account");
        accountNumber = accounts.keySet().iterator().next();
        balanceBefore = money(accounts.get(accountNumber));
    }

    @AfterClass(alwaysRun = true)
    public void tearDown() {
        if (driver != null) {
            driver.quit();
        }
    }

    // ------------------------------------------------------------------
    // Tests
    // ------------------------------------------------------------------
    @Test(priority = 1)
    public void test01_billPayPageLoads() {
        openBillPayPage();

        String[] fields = {"payee.name", "payee.address.street", "payee.address.city", "payee.address.state",
                "payee.address.zipCode", "payee.phoneNumber", "payee.accountNumber", "verifyAccount", "amount"};
        for (String field : fields) {
            Assert.assertTrue(driver.findElement(By.name(field)).isDisplayed(), "Missing field: " + field);
        }
        Assert.assertTrue(driver.findElement(By.name("fromAccountId")).isDisplayed());
        Assert.assertTrue(driver.findElement(By.cssSelector("input[value='Send Payment']")).isDisplayed());
        Assert.assertTrue(driver.findElement(By.id("rightPanel")).getText().contains("Bill Payment Service"));
    }

    @Test(priority = 2)
    public void test02_validPaymentCompletes() {
        WebElement result = payBill(PAYEE_NAME, "50");

        Assert.assertEquals(result.findElement(By.id("payeeName")).getText().trim(), PAYEE_NAME);
        Assert.assertEquals(result.findElement(By.id("amount")).getText().trim(), "$50.00");
        Assert.assertEquals(result.findElement(By.id("fromAccountId")).getText().trim(), accountNumber);
        Assert.assertTrue(result.getText().contains("was successful"));
    }

    @Test(priority = 3)
    public void test03_overviewBalanceDropsByAmount() {
        balanceAfterFirst = overviewBalance();
        Assert.assertEquals(balanceAfterFirst, balanceBefore - 50.0, 0.001,
                "Balance should drop by the paid amount");
    }

    @Test(priority = 4)
    public void test04_activityShowsBillPayment() {
        driver.get(BASE_URL + "/activity.htm?id=" + accountNumber);
        WebElement table = waitFor(ExpectedConditions.visibilityOfElementLocated(By.id("transactionTable")));
        String text = waitFor(browser -> {
            String t = browser.findElement(By.id("transactionTable")).getText();
            return t.contains("Bill Payment to " + PAYEE_NAME) ? t : null;
        });
        Assert.assertTrue(table.isDisplayed());
        Assert.assertTrue(text.contains("$50.00"), "Debit of $50.00 expected in: " + text);
    }

    @Test(priority = 5)
    public void test05_decimalAmountAccepted() {
        WebElement result = payBill(PAYEE_NAME, "25.50");

        Assert.assertEquals(result.findElement(By.id("amount")).getText().trim(), "$25.50");
        double balance = overviewBalance();
        Assert.assertEquals(balance, balanceAfterFirst - 25.50, 0.001,
                "Balance should drop by 25.50");
    }

    @Test(priority = 6)
    public void test06_accountMismatchRejected() {
        openBillPayPage();
        fillForm(PAYEE_NAME, "12345", "99999", "10");
        sendPayment();

        String errors = waitForErrors();
        Assert.assertTrue(errors.contains("The account numbers do not match."), "Errors shown: " + errors);
        Assert.assertFalse(driver.findElement(By.id("billpayResult")).isDisplayed(),
                "No payment should be completed");
    }

    @Test(priority = 7)
    public void test07_emptyFormShowsRequiredMessages() {
        openBillPayPage();
        sendPayment();

        String errors = waitForErrors();
        Assert.assertTrue(errors.contains("Payee name is required."), errors);
        Assert.assertTrue(errors.contains("Address is required."), errors);
        Assert.assertTrue(errors.contains("City is required."), errors);
        Assert.assertTrue(errors.contains("State is required."), errors);
        Assert.assertTrue(errors.contains("Zip Code is required."), errors);
        Assert.assertTrue(errors.contains("Phone number is required."), errors);
        Assert.assertTrue(errors.contains("Account number is required."), errors);
        Assert.assertTrue(errors.contains("The amount cannot be empty."), errors);
        Assert.assertFalse(driver.findElement(By.id("billpayResult")).isDisplayed());
    }

    @Test(priority = 8)
    public void test08_nonNumericAmountRejected() {
        openBillPayPage();
        fillForm(PAYEE_NAME, "12345", "12345", "abc");
        sendPayment();

        String errors = waitForErrors();
        Assert.assertTrue(errors.contains("Please enter a valid amount."), "Errors shown: " + errors);
        Assert.assertFalse(driver.findElement(By.id("billpayResult")).isDisplayed());
    }
}
