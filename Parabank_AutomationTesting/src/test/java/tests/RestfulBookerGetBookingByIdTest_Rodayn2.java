package tests;
// Restful Booker - GET /booking/{id} (Get Booking By ID)
// Stack: Java 11+, RestAssured 5.x, TestNG, Hamcrest (same jars as the Create Booking test).
// NOT run yet. Expected results below are the correct behaviour; record the real result after running in Eclipse.

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

public class RestfulBookerGetBookingByIdTest_Rodayn2 {

    private static final String BASE_URI = "https://restful-booker.herokuapp.com";
    private int bookingId;

    @BeforeClass
    public void setUp() {
        RestAssured.baseURI = BASE_URI;
        // create a booking first so we have a real id to read
        String payload = "{\"firstname\":\"Fatma\",\"lastname\":\"Hassan\",\"totalprice\":150,"
                + "\"depositpaid\":true,\"bookingdates\":{\"checkin\":\"2026-12-10\",\"checkout\":\"2026-12-15\"},"
                + "\"additionalneeds\":\"Breakfast\"}";
        Response r = given().contentType("application/json").accept("application/json")
                .body(payload).when().post("/booking");
        bookingId = r.jsonPath().getInt("bookingid");
        System.out.println("Created booking id = " + bookingId);
    }

    private Response get(String id, String accept) {
        return given().accept(accept).when().get("/booking/" + id);
    }

    // GET-01: valid id -> 200 and the same data that was created
    @Test(priority = 1)
    public void get01_validId() {
        Response r = get(String.valueOf(bookingId), "application/json");
        System.out.println("GET-01 status=" + r.statusCode() + " time=" + r.time() + "ms");
        r.then().statusCode(200)
                .body("firstname", equalTo("Fatma"))
                .body("lastname", equalTo("Hassan"))
                .body("totalprice", equalTo(150))
                .body("depositpaid", equalTo(true))
                .body("bookingdates.checkin", equalTo("2026-12-10"))
                .body("bookingdates.checkout", equalTo("2026-12-15"))
                .body("additionalneeds", equalTo("Breakfast"));
    }

    // GET-02: id that does not exist -> 404
    @Test(priority = 2)
    public void get02_nonExistingId() {
        Response r = get("999999999", "application/json");
        System.out.println("GET-02 status=" + r.statusCode());
        r.then().statusCode(404);
    }

    // GET-03: id is text -> 404 (or 400)
    @Test(priority = 3)
    public void get03_textId() {
        Response r = get("abc", "application/json");
        System.out.println("GET-03 status=" + r.statusCode());
        r.then().statusCode(anyOf(is(404), is(400)));
    }

    // GET-04: id = 0 -> 404
    @Test(priority = 4)
    public void get04_zeroId() {
        Response r = get("0", "application/json");
        System.out.println("GET-04 status=" + r.statusCode());
        r.then().statusCode(404);
    }

    // GET-05: negative id -> 404
    @Test(priority = 5)
    public void get05_negativeId() {
        Response r = get("-1", "application/json");
        System.out.println("GET-05 status=" + r.statusCode());
        r.then().statusCode(404);
    }

    // GET-06: response contains all expected fields
    @Test(priority = 6)
    public void get06_allFieldsPresent() {
        Response r = get(String.valueOf(bookingId), "application/json");
        r.then().statusCode(200)
                .body("$", hasKey("firstname"))
                .body("$", hasKey("lastname"))
                .body("$", hasKey("totalprice"))
                .body("$", hasKey("depositpaid"))
                .body("$", hasKey("bookingdates"))
                .body("bookingdates", hasKey("checkin"))
                .body("bookingdates", hasKey("checkout"));
    }

    // GET-07: response time under 2 seconds
    @Test(priority = 7)
    public void get07_responseTime() {
        Response r = get(String.valueOf(bookingId), "application/json");
        System.out.println("GET-07 time=" + r.time() + "ms");
        r.then().statusCode(200).time(lessThan(2000L));
    }
}
