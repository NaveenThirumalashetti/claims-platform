package com.chubb.claims.claims_service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import java.util.regex.Pattern;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ApiSecurityAndWorkflowTest {

    private record Resp(int status, String body) {}

    @Value("${local.server.port}")
    int port;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    // ---- helpers ----------------------------------------------------------------------

    private Resp call(String method, String path, String token, String json) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (json != null) {
            builder.header("Content-Type", "application/json");
            builder.method(method, BodyPublishers.ofString(json));
        } else {
            builder.method(method, BodyPublishers.noBody());
        }
        var r = http.send(builder.build(), BodyHandlers.ofString());
        return new Resp(r.statusCode(), r.body());
    }

    private String find(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        assertTrue(m.find(), "pattern " + regex + " not found in: " + text);
        return m.group(1);
    }

    private String login(String user) throws Exception {
        Resp r = call("POST", "/api/auth/login", null,
                "{\"username\":\"" + user + "\",\"password\":\"password\"}");
        assertEquals(200, r.status(), "login failed for " + user);
        return find(r.body(), "\"token\"\\s*:\\s*\"([^\"]+)\"");
    }

    private String claimJson(String market, String amount) {
        return "{\"market\":\"" + market + "\",\"claimType\":\"MOTOR\",\"policyNumber\":\"POL-API-1\","
                + "\"incidentDate\":\"" + LocalDate.now().minusDays(1) + "\","
                + "\"description\":\"API test\",\"claimedAmount\":" + amount + ",\"currency\":\"SGD\"}";
    }

    private String submit(String claimantToken) throws Exception {
        Resp r = call("POST", "/api/claims", claimantToken, claimJson("SG", "800"));
        assertEquals(201, r.status(), r.body());
        return find(r.body(), "\"id\"\\s*:\\s*\"([0-9a-f-]{36})\"");
    }

    private static final String NO_BODY = null;

    // ---- tests ------------------------------------------------------------------------

    @Test
    void protectedEndpointsNeedAToken() throws Exception {
        assertEquals(401, call("GET", "/api/dashboard/workload", null, NO_BODY).status());
        assertEquals(401, call("GET", "/api/claims/mine", null, NO_BODY).status());
        assertEquals(401, call("POST", "/api/auth/login", null,
                "{\"username\":\"officer-1\",\"password\":\"wrong\"}").status());
    }

    @Test
    void rolesAreEnforced() throws Exception {
        String claimant = login("claimant-1");
        String officer = login("officer-1");
        String manager = login("manager-1");
        String id = submit(claimant);

        assertEquals(403, call("POST", "/api/claims/" + id + "/pick-up", claimant, NO_BODY).status());
        assertEquals(403, call("POST", "/api/claims", officer, claimJson("SG", "800")).status());
        assertEquals(403, call("GET", "/api/claims", claimant, NO_BODY).status());
        assertEquals(403, call("GET", "/api/dashboard/workload", claimant, NO_BODY).status());
        assertEquals(403, call("GET", "/api/dashboard/exposure", officer, NO_BODY).status());
        assertEquals(200, call("GET", "/api/dashboard/exposure", manager, NO_BODY).status());
        assertEquals(200, call("GET", "/api/dashboard/workload", officer, NO_BODY).status());
    }

    @Test
    void claimantsOnlySeeTheirOwnClaims() throws Exception {
        String c1 = login("claimant-1");
        String c2 = login("claimant-2");
        String id = submit(c1);

        assertEquals(200, call("GET", "/api/claims/" + id, c1, NO_BODY).status());
        assertEquals(404, call("GET", "/api/claims/" + id, c2, NO_BODY).status());
        assertEquals(404, call("GET", "/api/claims/" + id + "/history", c2, NO_BODY).status());
        assertTrue(call("GET", "/api/claims/mine", c1, NO_BODY).body().contains(id));
        assertFalse(call("GET", "/api/claims/mine", c2, NO_BODY).body().contains(id));
    }

    @Test
    void invalidSubmissionReturnsFieldErrors() throws Exception {
        Resp r = call("POST", "/api/claims", login("claimant-1"), claimJson("sg", "-5"));
        assertEquals(400, r.status());
        assertTrue(r.body().contains("errors"), r.body());
        assertTrue(r.body().contains("market"), r.body());
        assertTrue(r.body().contains("claimedAmount"), r.body());
    }

    @Test
    void illegalTransitionsAndWrongOfficersAreRejected() throws Exception {
        String claimant = login("claimant-1");
        String o1 = login("officer-1");
        String o2 = login("officer-2");
        String id = submit(claimant);
        String base = "/api/claims/" + id;

        assertEquals(200, call("POST", base + "/pick-up", o1, NO_BODY).status());
        assertEquals(409, call("POST", base + "/pick-up", o2, NO_BODY).status());                 // already assigned
        assertEquals(403, call("POST", base + "/assess", o2, "{\"reserveAmount\":700}").status()); // not the assigned officer
        assertEquals(409, call("POST", base + "/settle", o1, NO_BODY).status());                  // skips stages

        assertEquals(200, call("POST", base + "/assess", o1, "{\"reserveAmount\":700}").status());
        assertEquals(200, call("POST", base + "/approve", o1, NO_BODY).status());
        assertEquals(200, call("POST", base + "/settle", o1, NO_BODY).status());
        assertEquals(409, call("POST", base + "/settle", o1, NO_BODY).status());                  // terminal state
    }

    @Test
    void rejectionReasonAndTimelineAreVisibleToTheClaimant() throws Exception {
        String claimant = login("claimant-1");
        String officer = login("officer-1");
        String id = submit(claimant);
        String base = "/api/claims/" + id;

        assertEquals(200, call("POST", base + "/pick-up", officer, NO_BODY).status());
        Resp rejected = call("POST", base + "/reject", officer, "{\"reason\":\"Policy had lapsed\"}");
        assertEquals(200, rejected.status(), rejected.body());

        Resp seen = call("GET", base, claimant, NO_BODY);
        assertTrue(seen.body().contains("REJECTED"), seen.body());
        assertTrue(seen.body().contains("Policy had lapsed"), seen.body());

        String history = call("GET", base + "/history", claimant, NO_BODY).body();
        assertEquals(3, history.split("\"toStatus\"", -1).length - 1, history);   // submitted, picked up, rejected
        assertEquals(409, call("POST", base + "/reject", officer, "{\"reason\":\"again\"}").status());
    }

    @Test
    void claimEventsProduceNotificationsForTheClaimant() throws Exception {
        String claimant = login("claimant-2");
        String other = login("claimant-1");
        String officer = login("officer-1");

        Resp created = call("POST", "/api/claims", claimant, claimJson("SG", "800"));
        assertEquals(201, created.status(), created.body());
        String id = find(created.body(), "\"id\"\\s*:\\s*\"([0-9a-f-]{36})\"");
        String number = find(created.body(), "\"claimNumber\"\\s*:\\s*\"([^\"]+)\"");

        assertEquals(200, call("POST", "/api/claims/" + id + "/pick-up", officer, NO_BODY).status());
        assertEquals(200, call("POST", "/api/claims/" + id + "/reject", officer,
                "{\"reason\":\"Policy had lapsed\"}").status());

        String mine = call("GET", "/api/notifications/mine", claimant, NO_BODY).body();
        assertEquals(3, mine.split(Pattern.quote(number), -1).length - 1, mine);   // submitted, assigned, rejected
        assertTrue(mine.contains("Policy had lapsed"), mine);
        assertFalse(call("GET", "/api/notifications/mine", other, NO_BODY).body().contains(number));
        assertEquals(403, call("GET", "/api/notifications/mine", officer, NO_BODY).status());
    }
}