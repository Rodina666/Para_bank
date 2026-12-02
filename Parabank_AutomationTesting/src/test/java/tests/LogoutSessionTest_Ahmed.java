package tests;

import tests.BaseTest_for_out_Ahmed;
import tests.AccountsOverviewPage_Ahmed;
import tests.LoginPage_for_out_Ahmed;

import org.openqa.selenium.By;
import org.openqa.selenium.Cookie;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

public class LogoutSessionTest_Ahmed extends BaseTest_for_out_Ahmed {

    // ------------------------------------------------------------------
    // Hard limits. Nothing in this class may wait forever.
    // ------------------------------------------------------------------
    private static final Duration PAGE_LOAD_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration SCRIPT_TIMEOUT = Duration.ofSeconds(20);
    private static final Duration IMPLICIT_WAIT = Duration.ofSeconds(3);
    private static final Duration ELEMENT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration HTTP_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration HTTP_REQUEST_TIMEOUT = Duration.ofSeconds(10);

    // Per-test caps, so TestNG aborts a stuck test instead of waiting for ever.
    private static final long TEST_TIMEOUT_MS = 180_000L;              // 3 min per test
    private static final long DATA_DRIVEN_TEST_TIMEOUT_MS = 300_000L;  // 5 min for the 7-page data test

    private static final String[] PROTECTED_PAGES = {
            "overview.htm", "transfer.htm", "billpay.htm", "openaccount.htm",
            "updateprofile.htm", "requestloan.htm", "findtrans.htm"
    };

    // One HTTP client for the whole class, with a connect timeout and daemon threads,
    // so a stalled socket can never keep the JVM alive after the suite ends.
    private static final ExecutorService HTTP_EXECUTOR =
            Executors.newCachedThreadPool(new ThreadFactory() {
                private int count = 0;

                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "parabank-http-" + (++count));
                    t.setDaemon(true);
                    return t;
                }
            });

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(HTTP_CONNECT_TIMEOUT)
            .executor(HTTP_EXECUTOR)
            .build();

    @DataProvider(name = "protectedPages")
    public Object[][] protectedPages() {
        Object[][] data = new Object[PROTECTED_PAGES.length][1];
        for (int i = 0; i < PROTECTED_PAGES.length; i++) {
            data[i][0] = PROTECTED_PAGES[i];
        }
        return data;
    }

    /**
     * Runs after BaseTest_for_out.setUp(), so it also caps the driver the base class created
     * and the implicit wait used by the page objects.
     */
    @BeforeMethod(alwaysRun = true)
    public void applyHardTimeouts() {
        if (driver == null) {
            return;
        }
        driver.manage().timeouts()
                .pageLoadTimeout(PAGE_LOAD_TIMEOUT)
                .scriptTimeout(SCRIPT_TIMEOUT)
                .implicitlyWait(IMPLICIT_WAIT);
    }

    @AfterClass(alwaysRun = true)
    public void stopHttpExecutor() {
        HTTP_EXECUTOR.shutdownNow();
    }

    private AccountsOverviewPage_Ahmed loginAsDefaultUser() {
        AccountsOverviewPage_Ahmed overview = new LoginPage_for_out_Ahmed(driver).login(USERNAME, PASSWORD);
        Assert.assertTrue(overview.isDisplayed(), "Login failed, Accounts Overview not shown");
        return overview;
    }

    /** driver.get with a hard cap: if the page keeps loading past PAGE_LOAD_TIMEOUT, stop it and carry on. */
    private void open(String url) {
        try {
            driver.get(url);
        } catch (TimeoutException e) {
            try {
                ((JavascriptExecutor) driver).executeScript("window.stop();");
            } catch (RuntimeException ignored) {
                // page already gone, nothing left to stop
            }
        }
    }

    /** Waits at most ELEMENT_TIMEOUT for the body, then returns its text ("" if the page never renders). */
    private String bodyText() {
        try {
            WebElement body = new WebDriverWait(driver, ELEMENT_TIMEOUT)
                    .until(ExpectedConditions.presenceOfElementLocated(By.tagName("body")));
            return body.getText();
        } catch (TimeoutException e) {
            return "";
        }
    }

    private static String shorten(String text) {
        String flat = text.replace("\n", " ").trim();
        return flat.length() <= 80 ? flat : flat.substring(0, 80);
    }

    private HttpResponse<String> get(String path, String sessionId) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(BASE_URL + path))
                .timeout(HTTP_REQUEST_TIMEOUT)   // hard cap on the whole request
                .GET();
        if (sessionId != null) {
            req.header("Cookie", "JSESSIONID=" + sessionId);
        }
        return HTTP.send(req.build(), HttpResponse.BodyHandlers.ofString());
    }

    // SES-01, SES-02
    @Test(timeOut = TEST_TIMEOUT_MS, description = "SES-01/02 Logout returns to the login page")
    public void logoutReturnsToLoginPage() {
        LoginPage_for_out_Ahmed login = loginAsDefaultUser().logout();
        Assert.assertTrue(login.isLoginFormDisplayed(), "Login form not shown after logout");
        Assert.assertTrue(driver.getCurrentUrl().contains("index.htm"));
    }

    // SES-03, SES-04. Known BUG-06: site shows an internal error instead of redirecting to login.
    @Test(timeOut = DATA_DRIVEN_TEST_TIMEOUT_MS, dataProvider = "protectedPages",
            description = "SES-04 Protected pages are not usable after logout")
    public void protectedPageNotAccessibleAfterLogout(String page) {
        loginAsDefaultUser().logout();
        open(BASE_URL + page);
        String text = bodyText();
        Assert.assertFalse(text.contains("Accounts Overview") && text.contains("Total"),
                "Account data visible on " + page + " after logout");
        // Expected behaviour (fails today, BUG-06): user is sent back to the login form.
        Assert.assertTrue(new LoginPage_for_out_Ahmed(driver).isLoginFormDisplayed(),
                "BUG-06: " + page + " did not redirect to login. Page said: " + shorten(text));
    }

    // SES-05. Known BUG-05: Back button shows the accounts page from cache.
    @Test(timeOut = TEST_TIMEOUT_MS, description = "SES-05 Back button after logout must not show account data")
    public void backButtonAfterLogoutDoesNotShowAccounts() {
        loginAsDefaultUser().logout();
        driver.navigate().back();
        boolean accountsShown = new AccountsOverviewPage_Ahmed(driver).isAccountsTableDisplayed();
        Assert.assertFalse(accountsShown, "BUG-05: accounts table shown after Back following logout");
    }

    // SES-07. Known BUG-06 (typed URL, no session at all)
    @Test(timeOut = TEST_TIMEOUT_MS, description = "SES-07 Typing a protected URL with no session redirects to login")
    public void protectedUrlWithoutSessionRedirectsToLogin() {
        open(BASE_URL + "overview.htm");
        Assert.assertTrue(new LoginPage_for_out_Ahmed(driver).isLoginFormDisplayed(),
                "BUG-06: no redirect to login, page said: " + shorten(bodyText()));
    }

    // SES-08
    @Test(timeOut = TEST_TIMEOUT_MS, description = "SES-08 Account activity URL with no session shows no account data")
    public void activityUrlWithoutSessionShowsNoData() {
        open(BASE_URL + "activity.htm?id=13344");
        Assert.assertTrue(new LoginPage_for_out_Ahmed(driver).isLoginFormDisplayed(),
                "BUG-06: activity page rendered without a session");
    }

    // SES-12. Old session id must be dead after logout.
    @Test(timeOut = TEST_TIMEOUT_MS, description = "SES-12 Old JSESSIONID is rejected after logout")
    public void oldSessionIdRejectedAfterLogout() throws Exception {
        loginAsDefaultUser();
        Cookie session = driver.manage().getCookieNamed("JSESSIONID");
        Assert.assertNotNull(session, "No JSESSIONID cookie");
        String oldId = session.getValue();
        Assert.assertEquals(get("overview.htm", oldId).statusCode(), 200, "Session should work before logout");
        new AccountsOverviewPage_Ahmed(driver).logout();
        HttpResponse<String> after = get("overview.htm", oldId);
        Assert.assertFalse(after.body().contains("Accounts Overview"),
                "Old session still returns the accounts page");
    }

    // SES-11. Known BUG-11: session id is not renewed at login (session fixation).
    @Test(timeOut = TEST_TIMEOUT_MS, description = "SES-11 Session id changes after login")
    public void sessionIdChangesAfterLogin() {
        Cookie beforeCookie = driver.manage().getCookieNamed("JSESSIONID");
        Assert.assertNotNull(beforeCookie, "No JSESSIONID cookie before login");
        String before = beforeCookie.getValue();
        loginAsDefaultUser();
        Cookie afterCookie = driver.manage().getCookieNamed("JSESSIONID");
        Assert.assertNotNull(afterCookie, "No JSESSIONID cookie after login");
        String after = afterCookie.getValue();
        Assert.assertNotEquals(after, before, "BUG-11: JSESSIONID unchanged after login");
    }

    // SES-13. Known BUG-12: cookie has HttpOnly but no Secure or SameSite.
    @Test(timeOut = TEST_TIMEOUT_MS, description = "SES-13 Session cookie flags")
    public void sessionCookieFlags() {
        loginAsDefaultUser();
        Cookie c = driver.manage().getCookieNamed("JSESSIONID");
        Assert.assertNotNull(c, "No JSESSIONID cookie");
        Assert.assertTrue(c.isHttpOnly(), "JSESSIONID should be HttpOnly");
        Assert.assertTrue(c.isSecure(), "BUG-12: JSESSIONID has no Secure flag");
        Assert.assertNotNull(c.getSameSite(), "BUG-12: JSESSIONID has no SameSite attribute");
    }

    // SES-14. Root cause of BUG-05.
    @Test(timeOut = TEST_TIMEOUT_MS, description = "SES-14 Authenticated pages send Cache-Control: no-store")
    public void authenticatedPagesAreNotCacheable() throws Exception {
        loginAsDefaultUser();
        Cookie c = driver.manage().getCookieNamed("JSESSIONID");
        Assert.assertNotNull(c, "No JSESSIONID cookie");
        String id = c.getValue();
        String cacheControl = get("overview.htm", id).headers().firstValue("Cache-Control").orElse("");
        Assert.assertTrue(cacheControl.contains("no-store") || cacheControl.contains("no-cache"),
                "BUG-05: Cache-Control missing on authenticated page, got: '" + cacheControl + "'");
    }

    // SES-15
    @Test(timeOut = TEST_TIMEOUT_MS, description = "SES-15 Opening logout while already logged out does not break")
    public void logoutWhileLoggedOutIsHarmless() {
        open(BASE_URL + "logout.htm");
        Assert.assertTrue(new LoginPage_for_out_Ahmed(driver).isLoginFormDisplayed());
    }

    // SES-17
    @Test(timeOut = TEST_TIMEOUT_MS, description = "SES-17 Login works again after logout")
    public void canLoginAgainAfterLogout() {
        loginAsDefaultUser().logout();
        AccountsOverviewPage_Ahmed again = new LoginPage_for_out_Ahmed(driver).login(USERNAME, PASSWORD);
        Assert.assertTrue(again.isDisplayed() && again.isLogoutLinkDisplayed());
    }
}
