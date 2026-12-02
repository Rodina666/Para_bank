package tests;
// ParaBank - Transfer Funds automation tests (Java + Selenium 4 + TestNG, Chrome)
// Member 4 - Transfer Funds. Test IDs are the ones in the Manual Test Cases document:
//   TC-01 page loads (TF-01)                  TC-02 account lists (TF-02)
//   TC-03 valid transfer confirmation (TF-03) TC-04 balances after transfer (TF-04)
//   TC-05 activity of both accounts (TF-05)   TC-06 non-numeric amount (TF-07)
//   TC-07 transfer greater than the balance (TF-09)
//
// Same tests as ParaBankTransferFundsTest, renamed to TransferFundsFlowTest so both classes can live
// in the same tests package. File name must be exactly TransferFundsFlowTest.java.
//
// Setup runs ONCE per class (@BeforeClass / @AfterClass only - no @BeforeMethod / @AfterMethod), so the
// browser, the login and the opened SAVINGS account are shared and test04..test07 see the same balances.
//
// Hard timeouts: page load 30s, implicit wait 3s, every @Test capped at 180s (3 minutes).
// Java 8 compatible (no var, no List.of). Written for selenium-java 4.4+ (WebDriverWait with Duration).
//
// NOT RUN yet against the live site. test07 asserts the EXPECTED behaviour (a transfer larger than the
// balance is rejected). The demo site was seen accepting such a transfer by hand, so test07 may FAIL:
// record the real result and treat it as a candidate issue to confirm, not a confirmed defect.

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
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

public class TransferFundsFlowTest_Kerminia {

    private static final String BASE_URL = "https://parabank.parasoft.com/parabank";
    private static final int TIMEOUT = 20;          // seconds for explicit waits
    private static final int TEST_TIME_OUT = 180000; // ms, hard cap per test
    private static final boolean HEADLESS = false;   // true = no visible browser window
    private static final String AMOUNT = "25";
    private static final String AMOUNT_TEXT = "$25.00";

    private WebDriver driver;

    // shared state across the tests
    private String password = "Passw0rd!";
    private String fromAccount;   // starting CHECKING account
    private String toAccount;     // SAVINGS account opened in setUp
    private Map<String, String> before = new LinkedHashMap<String, String>(); // overview before the transfer (incl. "Total")
    private Map<String, String> after = new LinkedHashMap<String, String>();  // overview after the transfer (incl. "Total")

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

    /** True when the element exists and is visible. Never throws, so it is safe inside a wait. */
    private boolean shown(WebDriver browser, String id) {
        List<WebElement> found = browser.findElements(By.id(id));
        return !found.isEmpty() && found.get(0).isDisplayed();
    }

    private void openMenu(String linkText) {
        waitFor(ExpectedConditions.elementToBeClickable(By.linkText(linkText))).click();
    }

    /** Opens Transfer Funds and waits until both account lists are filled in. */
    private void openTransferPage() {
        openMenu("Transfer Funds");
        waitFor(browser -> {
            List<WebElement> from = browser.findElements(By.id("fromAccountId"));
            List<WebElement> to = browser.findElements(By.id("toAccountId"));
            if (from.isEmpty() || to.isEmpty()) {
                return null;
            }
            if (new Select(from.get(0)).getOptions().size() < 2
                    || new Select(to.get(0)).getOptions().size() < 2) {
                return null;
            }
            return from.get(0);
        });
    }

    private List<String> optionTexts(String selectId) {
        List<String> values = new ArrayList<String>();
        for (WebElement option : new Select(driver.findElement(By.id(selectId))).getOptions()) {
            values.add(option.getText().trim());
        }
        return values;
    }

    /** Fills the form and clicks Transfer. */
    private void submitTransfer(String from, String to, String amount) {
        new Select(driver.findElement(By.id("fromAccountId"))).selectByVisibleText(from);
        new Select(driver.findElement(By.id("toAccountId"))).selectByVisibleText(to);
        WebElement amountBox = driver.findElement(By.id("amount"));
        amountBox.clear();
        amountBox.sendKeys(amount);
        driver.findElement(By.cssSelector("input[value='Transfer']")).click();
    }

    /** Waits for either the success block or the error block and returns "result" or "error". */
    private String waitForOutcome() {
        return waitFor(browser -> shown(browser, "showResult") ? "result"
                : shown(browser, "showError") ? "error" : null);
    }

    /** Returns accounts (number -> balance); the Total goes in the "Total" key. */
    private Map<String, String> parseOverview(WebDriver browser) {
        Map<String, String> accounts = new LinkedHashMap<String, String>();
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
            Map<String, String> copy = new LinkedHashMap<String, String>(data);
            copy.remove("Total");
            return copy.isEmpty() ? null : data;
        });
    }

    private Map<String, String> openOverview() {
        openMenu("Accounts Overview");
        return readOverview();
    }

    private double money(String value) {
        return Double.parseDouble(value.replace("$", "").replace(",", ""));
    }

    /** Opens Account Activity for an account and returns the text of the transaction table. */
    private String readActivity(final String accountNumber) {
        driver.get(BASE_URL + "/activity.htm?id=" + accountNumber);
        try {
            return waitFor(browser -> {
                List<WebElement> rows = browser.findElements(By.cssSelector("#transactionTable tbody tr"));
                if (rows.isEmpty()) {
                    return null;
                }
                StringBuilder sb = new StringBuilder();
                for (WebElement row : rows) {
                    sb.append(row.getText()).append("\n");
                }
                return sb.toString();
            });
        } catch (TimeoutException e) {
            throw new AssertionError("Account Activity did not fill in for " + accountNumber
                    + ". url=" + driver.getCurrentUrl() + " title=" + driver.getTitle());
        }
    }

    // ------------------------------------------------------------------
    // Setup / teardown (browser + register one new customer + open a SAVINGS account)
    // Runs ONCE for the whole class.
    // ------------------------------------------------------------------
    @BeforeClass(alwaysRun = true)
    public void setUp() {
        ChromeOptions options = new ChromeOptions();
        if (HEADLESS) {
            options.addArguments("--headless=new");
        }
        options.addArguments("--window-size=1400,1000", "--no-sandbox",
                "--disable-dev-shm-usage", "--disable-gpu");
        driver = new ChromeDriver(options);

        // hard timeouts: no page load and no wait can hang the run
        driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(30));
        driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(3));
        String username = randomUsername();
        driver.get(BASE_URL + "/index.htm");
        openMenu("Register");

        Map<String, String> form = new LinkedHashMap<String, String>();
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

        // the registration account is the "from" account
        Map<String, String> accounts = openOverview();
        accounts.remove("Total");
        Assert.assertFalse(accounts.isEmpty(), "Registration should create one starting account");
        fromAccount = accounts.keySet().iterator().next();

        // open a SAVINGS account (the "to" account)
        openMenu("Open New Account");
        waitFor(browser -> {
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
        new Select(driver.findElement(By.id("type"))).selectByVisibleText("SAVINGS");
        new Select(driver.findElement(By.id("fromAccountId"))).selectByVisibleText(fromAccount);
        driver.findElement(By.cssSelector("input[value='Open New Account']")).click();
        WebElement number = waitFor(ExpectedConditions.visibilityOfElementLocated(By.id("newAccountId")));
        toAccount = number.getText().trim();
        Assert.assertTrue(toAccount.matches("\\d+"), "New account number should be numeric: " + toAccount);

        before = openOverview();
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
    @Test(priority = 1, timeOut = TEST_TIME_OUT)
    public void test01_transferPageLoads() {
        openTransferPage();

        Assert.assertTrue(driver.findElement(By.id("amount")).isDisplayed());
        Assert.assertTrue(driver.findElement(By.id("fromAccountId")).isDisplayed());
        Assert.assertTrue(driver.findElement(By.id("toAccountId")).isDisplayed());
        Assert.assertTrue(driver.findElement(By.cssSelector("input[value='Transfer']")).isDisplayed());
        Assert.assertTrue(driver.findElement(By.id("rightPanel")).getText().contains("Transfer Funds"));
    }

    @Test(priority = 2, timeOut = TEST_TIME_OUT)
    public void test02_accountLists() {
        openTransferPage();

        List<String> from = optionTexts("fromAccountId");
        List<String> to = optionTexts("toAccountId");
        Assert.assertTrue(from.contains(fromAccount) && from.contains(toAccount), "From list: " + from);
        Assert.assertTrue(to.contains(fromAccount) && to.contains(toAccount), "To list: " + to);
    }

    @Test(priority = 3, timeOut = TEST_TIME_OUT)
    public void test03_validTransfer() {
        openTransferPage();
        submitTransfer(fromAccount, toAccount, AMOUNT);

        Assert.assertEquals(waitForOutcome(), "result", "Transfer did not complete. url=" + driver.getCurrentUrl());
        Assert.assertTrue(driver.findElement(By.id("showResult")).getText().contains("Transfer Complete!"));
        Assert.assertEquals(driver.findElement(By.id("amountResult")).getText().trim(), AMOUNT_TEXT);
        Assert.assertEquals(driver.findElement(By.id("fromAccountIdResult")).getText().trim(), fromAccount);
        Assert.assertEquals(driver.findElement(By.id("toAccountIdResult")).getText().trim(), toAccount);
    }

    @Test(priority = 4, dependsOnMethods = "test03_validTransfer", timeOut = TEST_TIME_OUT)
    public void test04_balancesAfterTransfer() {
        after = openOverview();

        double amount = money(AMOUNT_TEXT);
        Assert.assertEquals(money(after.get(fromAccount)), money(before.get(fromAccount)) - amount, 0.01,
                "From account balance");
        Assert.assertEquals(money(after.get(toAccount)), money(before.get(toAccount)) + amount, 0.01,
                "To account balance");
        // the customer's total does not change because the money stays inside the customer's accounts
        Assert.assertEquals(money(after.get("Total")), money(before.get("Total")), 0.01, "Total");
    }

    @Test(priority = 5, dependsOnMethods = "test03_validTransfer", timeOut = TEST_TIME_OUT)
    public void test05_activityShowsTransfer() {
        String sent = readActivity(fromAccount);
        Assert.assertTrue(sent.contains("Funds Transfer Sent"), "From account activity: " + sent);
        Assert.assertTrue(sent.contains(AMOUNT_TEXT), "From account activity: " + sent);

        String received = readActivity(toAccount);
        Assert.assertTrue(received.contains("Funds Transfer Received"), "To account activity: " + received);
        Assert.assertTrue(received.contains(AMOUNT_TEXT), "To account activity: " + received);
    }

    @Test(priority = 6, dependsOnMethods = "test04_balancesAfterTransfer", timeOut = TEST_TIME_OUT)
    public void test06_nonNumericAmount() {
        openTransferPage();
        submitTransfer(fromAccount, toAccount, "abc");

        // Expected: the transfer is not completed and no money moves (the page may show an error).
        waitFor(browser -> shown(browser, "showResult") || shown(browser, "showError"));
        Assert.assertFalse(shown(driver, "showResult"),
                "A non-numeric amount must not complete a transfer");

        Map<String, String> now = openOverview();
        Assert.assertEquals(money(now.get(fromAccount)), money(after.get(fromAccount)), 0.01);
        Assert.assertEquals(money(now.get(toAccount)), money(after.get(toAccount)), 0.01);
    }

    @Test(priority = 7, dependsOnMethods = "test04_balancesAfterTransfer", timeOut = TEST_TIME_OUT)
    public void test07_amountGreaterThanBalance() {
        Map<String, String> start = openOverview();
        double tooMuch = money(start.get(fromAccount)) + 1000.00;

        openTransferPage();
        submitTransfer(fromAccount, toAccount, String.format(Locale.US, "%.2f", Double.valueOf(tooMuch)));

        // Expected: the bank refuses a transfer larger than the available balance.
        waitFor(browser -> shown(browser, "showResult") || shown(browser, "showError"));
        boolean completed = shown(driver, "showResult");

        Map<String, String> now = openOverview();
        Assert.assertFalse(completed, "A transfer larger than the balance should be rejected");
        Assert.assertEquals(money(now.get(fromAccount)), money(start.get(fromAccount)), 0.01,
                "From balance must not change");
    }
}

