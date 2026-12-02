package tests;   // <- Eclipse: delete this line if the class already has a package line, else remove // and put your package name.
//
// Restful Booker - POST /booking (Create Booking), API-01 .. API-08
// Stack: Java 11+, RestAssured 5.x, TestNG, Hamcrest. Jars needed on the Build Path (or the engineer's project already has them):
//   rest-assured, json-path, xml-path, hamcrest, testng (+ their dependencies).
// To use JUnit 5 instead: replace the org.testng imports with org.junit.jupiter.api.* and @Test(priority) with @Test + @Order.
//
// NOT compiled and NOT run. Written by hand from the API-01..08 cases in the report / test log.
// Honest note: on the real server, API-03, 04, 05, 07, 08 returned 500 in Postman (the report marks them FAIL),
// and API-06 returned 400 (PASS). The assertions below check the EXPECTED correct behaviour (400 for bad input),
// so tests 03, 04, 05, 07, 08 are expected to FAIL against the real server. That matches the Issue Log.

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

public class RestfulBookerCreateBookingTest_Fatma {

    private static final String BASE_URI = "https://restful-booker.herokuapp.com";
    private static final String ENDPOINT = "/booking";

    @BeforeClass
    public void setUp() {
        RestAssured.baseURI = BASE_URI;
    }

    // Builds a valid body; each test removes or changes one thing.
    private String body(String firstname, String totalprice, String bookingdates, String additionalneeds) {
        StringBuilder sb = new StringBuilder("{");
        if (firstname != null) sb.append("\"firstname\": \"").append(firstname).append("\",");
        sb.append("\"lastname\": \"Hassan\",");
        if (totalprice != null) sb.append("\"totalprice\": ").append(totalprice).append(",");
        sb.append("\"depositpaid\": true");
        if (bookingdates != null) sb.append(",\"bookingdates\": ").append(bookingdates);
        if (additionalneeds != null) sb.append(",\"additionalneeds\": \"").append(additionalneeds).append("\"");
        sb.append("}");
        return sb.toString();
    }

    private static final String VALID_DATES = "{\"checkin\": \"2026-12-10\", \"checkout\": \"2026-12-15\"}";

    private Response post(String contentType, String payload) {
        return given().contentType(contentType).accept("application/json").body(payload).when().post(ENDPOINT);
    }

    // API-01: valid booking with all fields -> 200 OK and a bookingid
    @Test(priority = 1)
    public void api01_createBookingValid() {
        Response r = post("application/json", body("Fatma", "150", VALID_DATES, "Breakfast"));
        System.out.println("API-01 status=" + r.statusCode() + " time=" + r.time() + "ms");
        r.then().statusCode(200)
                .body("bookingid", notNullValue())
                .body("booking.firstname", equalTo("Fatma"))
                .body("booking.lastname", equalTo("Hassan"))
                .body("booking.totalprice", equalTo(150))
                .body("booking.depositpaid", equalTo(true))
                .body("booking.bookingdates.checkin", equalTo("2026-12-10"))
                .body("booking.bookingdates.checkout", equalTo("2026-12-15"))
                .body("booking.additionalneeds", equalTo("Breakfast"));
    }

    // API-02: valid booking without the optional additionalneeds -> 200 OK and a bookingid
    @Test(priority = 2)
    public void api02_createBookingWithoutAdditionalNeeds() {
        Response r = post("application/json", body("Fatma", "150", VALID_DATES, null));
        System.out.println("API-02 status=" + r.statusCode() + " time=" + r.time() + "ms");
        r.then().statusCode(200)
                .body("bookingid", notNullValue())
                .body("booking.firstname", equalTo("Fatma"));
    }

    // API-03: missing firstname -> should be rejected with 400 (real server returned 500)
    @Test(priority = 3)
    public void api03_missingFirstname() {
        Response r = post("application/json", body(null, "150", VALID_DATES, "Breakfast"));
        System.out.println("API-03 status=" + r.statusCode() + " time=" + r.time() + "ms");
        Assert.assertEquals(r.statusCode(), 400, "Expected 400 for missing firstname");
    }

    // API-04: missing bookingdates -> should be rejected with 400 (real server returned 500)
    @Test(priority = 4)
    public void api04_missingBookingDates() {
        Response r = post("application/json", body("Fatma", "150", null, "Breakfast"));
        System.out.println("API-04 status=" + r.statusCode() + " time=" + r.time() + "ms");
        Assert.assertEquals(r.statusCode(), 400, "Expected 400 for missing bookingdates");
    }

    // API-05: valid body but Content-Type text/plain -> should be rejected (400 or 415). Real server returned 500.
    @Test(priority = 5)
    public void api05_wrongContentType() {
        Response r = post("text/plain", body("Fatma", "150", VALID_DATES, "Breakfast"));
        System.out.println("API-05 status=" + r.statusCode() + " time=" + r.time() + "ms");
        Assert.assertTrue(r.statusCode() == 400 || r.statusCode() == 415,
                "Expected 400 or 415 for text/plain, got " + r.statusCode());
    }

    // API-06: malformed JSON -> 400 Bad Request (real server returned 400, PASS)
    @Test(priority = 6)
    public void api06_malformedJson() {
        String broken = "{ \"lastname\": \"Hassan\", \"totalprice\": 150, \"depositpaid\": true, }}";
        Response r = post("application/json", broken);
        System.out.println("API-06 status=" + r.statusCode() + " time=" + r.time() + "ms");
        Assert.assertEquals(r.statusCode(), 400, "Expected 400 for malformed JSON");
    }

    // API-07: checkout before checkin -> should be rejected with 400 (real server returned 500)
    @Test(priority = 7)
    public void api07_checkoutBeforeCheckin() {
        String dates = "{\"checkin\": \"2026-12-15\", \"checkout\": \"2026-12-10\"}";
        Response r = post("application/json", body("Fatma", "150", dates, "Breakfast"));
        System.out.println("API-07 status=" + r.statusCode() + " time=" + r.time() + "ms");
        Assert.assertEquals(r.statusCode(), 400, "Expected 400 for checkout before checkin");
    }

    // API-08: totalprice sent as text "abc" -> should be rejected with 400 (real server returned 500)
    @Test(priority = 8)
    public void api08_totalpriceAsText() {
        Response r = post("application/json", body("Fatma", "\"abc\"", VALID_DATES, "Breakfast"));
        System.out.println("API-08 status=" + r.statusCode() + " time=" + r.time() + "ms");
        Assert.assertEquals(r.statusCode(), 400, "Expected 400 for non-numeric totalprice");
    }
}
