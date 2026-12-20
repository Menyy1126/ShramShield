package com.menix.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("demo")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DemoApiIntegrationTests {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    @Autowired private Environment environment;

    @Test
    void profileIsBoundToServerSideDemoIdentityAndIgnoresClientIdentityHeaders() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/api/v1/me"))
                .header("X-Worker-ID", "W002").GET().build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertEquals("\"profile-1\"", response.headers().firstValue("ETag").orElse(null));
        assertTrue(response.body().contains("\"workerId\":\"W001\""));
        assertTrue(response.body().contains("\"displayName\":\"Ramesh\""));
    }

    @Test
    void impactIsCalculatedFromFixtureShiftsAndConfirmedReceipts() throws Exception {
        HttpResponse<String> response = get("/api/v1/me/impact?programId=P001&periodId=DEC2026");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"estimatedLossPaise\":1200000"));
        assertTrue(response.body().contains("\"confirmedSupportPaise\":500000"));
        assertTrue(response.body().contains("\"remainingGapPaise\":700000"));
        assertTrue(response.body().contains("\"affectedShifts\":15"));
        assertTrue(response.body().contains("\"caseId\":\"REQ-001\""));
    }

    @Test
    void selectableProgrammePreservesTheApprovedCoverageAndApplicationWindow() throws Exception {
        HttpResponse<String> response = get("/api/v1/assistance-programmes?periodId=DEC2026");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"periodLabel\":\"December 2026\""));
        assertTrue(response.body().contains("\"coverageEnd\":\"2026-12-15T18:30:00Z\""));
        assertTrue(response.body().contains("\"opensAt\":\"2026-12-15T18:30:00Z\""));
        assertTrue(response.body().contains("\"closesAt\":\"2026-12-31T18:29:59Z\""));
    }

    @Test
    void shiftsAndRestrictionReadsReturnLiveCalculatedFields() throws Exception {
        HttpResponse<String> shifts = get("/api/v1/me/shifts?programId=P001&periodId=DEC2026&status=ALL&limit=20");
        assertEquals(200, shifts.statusCode());
        assertTrue(shifts.body().contains("\"shiftId\":\"S01\""));
        assertTrue(shifts.body().contains("\"lossPaise\":80000"));
        assertTrue(shifts.body().contains("\"applicableOrders\""));

        HttpResponse<String> orders = get("/api/v1/restrictions?siteId=A&periodId=DEC2026");
        assertEquals(200, orders.statusCode());
        assertTrue(orders.body().contains("\"orderId\":\"SIM-A\""));
        assertTrue(orders.body().contains("\"sourceRef\":\"SIM-REF-A\""));
    }

    @Test
    void shiftCursorIsBoundToTheRequestedListAndReturnsTheNextPage() throws Exception {
        HttpResponse<String> first = get("/api/v1/me/shifts?programId=P001&periodId=DEC2026&status=ALL&limit=5");
        assertEquals(200, first.statusCode());
        assertTrue(first.body().contains("\"shiftId\":\"S01\""));
        assertFalse(first.body().contains("\"shiftId\":\"S06\""));
        java.util.regex.Matcher cursor = java.util.regex.Pattern.compile("\\\"nextCursor\\\":\\\"([^\\\"]+)\\\"").matcher(first.body());
        assertTrue(cursor.find());
        HttpResponse<String> second = get("/api/v1/me/shifts?programId=P001&periodId=DEC2026&status=ALL&limit=5&cursor=" + cursor.group(1));
        assertEquals(200, second.statusCode());
        assertTrue(second.body().contains("\"shiftId\":\"S06\""));
        assertFalse(second.body().contains("\"shiftId\":\"S01\""));
    }

    @Test
    void correctionProposalRequiresCurrentCaseAndDoesNotChangeVerifiedCalculation() throws Exception {
        String body = """
                {"caseId":"REQ-001","programId":"P001","periodId":"DEC2026",
                 "reason":"Synthetic payment verification","changes":[
                   {"shiftId":"S14","expectedEvidenceVersion":1,"changeType":"PAYMENT_STATUS",
                    "proposed":{"payStatus":"PAID","retainedPayPaise":80000}},
                   {"shiftId":"S15","expectedEvidenceVersion":1,"changeType":"PAYMENT_STATUS",
                    "proposed":{"payStatus":"PAID","retainedPayPaise":80000}}]}
                """;
        HttpRequest request = HttpRequest.newBuilder(uri("/api/v1/me/corrections"))
                .header("Content-Type", "application/json")
                .header("If-Match", "\"case-4\"")
                .header("Idempotency-Key", "integration-correction-001")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(201, response.statusCode());
        assertEquals("false", response.headers().firstValue("Idempotency-Replayed").orElse(null));
        assertTrue(response.body().contains("\"correctionId\":\"COR-001\""));
        assertTrue(response.body().contains("\"status\":\"PENDING\""));

        HttpResponse<String> replay = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, replay.statusCode());
        assertEquals("true", replay.headers().firstValue("Idempotency-Replayed").orElse(null));
        assertTrue(replay.body().contains("\"correctionId\":\"COR-001\""));

        HttpResponse<String> correction = get("/api/v1/corrections/COR-001");
        assertEquals(200, correction.statusCode());
        assertEquals("\"correction-1\"", correction.headers().firstValue("ETag").orElse(null));

        HttpResponse<String> impact = get("/api/v1/me/impact?programId=P001&periodId=DEC2026");
        assertTrue(impact.body().contains("\"estimatedLossPaise\":1200000"));
        assertTrue(impact.body().contains("\"remainingGapPaise\":700000"));
    }

    @Test
    void assistanceRequestRecoveryResolvesTheExistingWorkerProgrammePeriodTuple() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/api/v1/assistance-requests"))
                .header("Content-Type", "application/json")
                .header("Idempotency-Key", "integration-request-existing")
                .POST(HttpRequest.BodyPublishers.ofString("{\"programId\":\"P001\",\"periodId\":\"DEC2026\",\"calculationRevision\":1}"))
                .build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"resolution\":\"EXISTING\""));
        assertTrue(response.body().contains("\"caseId\":\"REQ-001\""));
    }

    @Test
    void unknownIdentityFieldsAreRejectedAndDemoWorkerCannotReviewCorrections() throws Exception {
        HttpRequest malformed = HttpRequest.newBuilder(uri("/api/v1/me"))
                .header("Content-Type", "application/json")
                .header("If-Match", "\"profile-1\"")
                .header("Idempotency-Key", "integration-invalid-profile")
                .method("PATCH", HttpRequest.BodyPublishers.ofString("{\"workerId\":\"W002\"}"))
                .build();
        HttpResponse<String> badRequest = CLIENT.send(malformed, HttpResponse.BodyHandlers.ofString());
        assertEquals(400, badRequest.statusCode());
        assertFalse(badRequest.body().contains("W002"));
        assertFalse(badRequest.body().contains("stackTrace"));

        HttpRequest review = HttpRequest.newBuilder(uri("/api/v1/corrections/COR-001/review"))
                .header("Content-Type", "application/json")
                .header("If-Match", "\"correction-1\"")
                .header("Idempotency-Key", "integration-review-forbidden")
                .method("PATCH", HttpRequest.BodyPublishers.ofString("{\"decision\":\"VERIFY\",\"expectedCaseVersion\":5,\"reason\":\"x\",\"evidenceRef\":\"SIM-1\"}"))
                .build();
        HttpResponse<String> forbidden = CLIENT.send(review, HttpResponse.BodyHandlers.ofString());
        assertEquals(403, forbidden.statusCode());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return CLIENT.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
    private URI uri(String path) { return URI.create("http://127.0.0.1:" + environment.getRequiredProperty("local.server.port", Integer.class) + path); }
}
