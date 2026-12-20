package com.menix.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"shramshield.demo.shared=true", "server.address=127.0.0.1"})
@ActiveProfiles("demo")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SharedDemoCaseWorkflowIntegrationTests {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final int REVIEW_PORT = freeLoopbackPort();

    @Autowired private Environment environment;

    @DynamicPropertySource
    static void reviewPort(DynamicPropertyRegistry properties) {
        properties.add("shramshield.demo.review-port", () -> REVIEW_PORT);
    }

    @Test
    void workerAndReviewerShareOneLoopbackCaseWithVersionedIdempotentTransitions() throws Exception {
        int workerPort = environment.getRequiredProperty("local.server.port", Integer.class);
        assertEquals(403, request(workerPort, "GET", "/api/v1/reviewer/requests?periodId=DEC2026",
                null, null, null, "COORDINATOR").statusCode());
        assertEquals(403, request(REVIEW_PORT, "GET", "/api/v1/me/assistance-requests",
                null, null, null, null).statusCode());

        HttpResponse<String> submitted = request(workerPort, "POST", "/api/v1/assistance-requests",
                "{\"programId\":\"P001\",\"periodId\":\"DEC2026\",\"calculationRevision\":1}",
                "worker-submit-001", null, null);
        assertEquals(201, submitted.statusCode());
        assertEquals("\"case-1\"", submitted.headers().firstValue("ETag").orElse(null));
        assertEquals("false", submitted.headers().firstValue("Idempotency-Replayed").orElse(null));
        assertTrue(submitted.body().contains("\"caseId\":\"REQ-001\""));

        HttpResponse<String> replay = request(workerPort, "POST", "/api/v1/assistance-requests",
                "{\"programId\":\"P001\",\"periodId\":\"DEC2026\",\"calculationRevision\":1}",
                "worker-submit-001", null, null);
        assertEquals(200, replay.statusCode());
        assertEquals("true", replay.headers().firstValue("Idempotency-Replayed").orElse(null));
        assertEquals(submitted.body(), replay.body());
        HttpResponse<String> changedReplay = request(workerPort, "POST", "/api/v1/assistance-requests",
                "{\"programId\":\"P001\",\"periodId\":\"DEC2026\",\"calculationRevision\":2}",
                "worker-submit-001", null, null);
        assertEquals(409, changedReplay.statusCode());
        assertTrue(changedReplay.body().contains("\"code\":\"IDEMPOTENCY_CONFLICT\""));

        HttpResponse<String> owned = request(workerPort, "GET", "/api/v1/assistance-requests/REQ-001",
                null, null, null, null);
        assertEquals(200, owned.statusCode());
        assertEquals("\"case-1\"", owned.headers().firstValue("ETag").orElse(null));
        HttpResponse<String> mine = request(workerPort, "GET",
                "/api/v1/me/assistance-requests?programId=P001&periodId=DEC2026", null, null, null, null);
        assertEquals(200, mine.statusCode());
        assertTrue(mine.body().contains("\"caseId\":\"REQ-001\""));
        assertTrue(mine.body().contains("\"remainingGapPaise\":1200000"));
        assertFalse(mine.body().contains("\"lines\""));
        HttpResponse<String> queue = request(REVIEW_PORT, "GET",
                "/api/v1/reviewer/requests?periodId=DEC2026", null, null, null, null);
        assertEquals(200, queue.statusCode());
        assertTrue(queue.body().contains("\"caseId\":\"REQ-001\""));
        assertTrue(queue.body().contains("\"workerDisplayName\":\"Ramesh\""));
        assertFalse(queue.body().contains("\"workerId\""));
        assertFalse(queue.body().contains("\"lines\""));

        HttpResponse<String> prematureAcceptance = request(REVIEW_PORT, "PATCH",
                "/api/v1/assistance-requests/REQ-001/review",
                "{\"action\":\"ACCEPT\",\"reason\":\"Too early.\",\"evidenceRef\":\"SIM-REVIEW-001\"}",
                "review-premature-001", "\"case-1\"", null);
        assertEquals(409, prematureAcceptance.statusCode());
        assertTrue(prematureAcceptance.body().contains("\"code\":\"INVALID_TRANSITION\""));

        HttpResponse<String> started = request(REVIEW_PORT, "PATCH",
                "/api/v1/assistance-requests/REQ-001/review",
                "{\"action\":\"START_REVIEW\",\"reason\":\"Review started.\"}",
                "review-start-001", "\"case-1\"", null);
        assertEquals(200, started.statusCode());
        assertEquals("\"case-2\"", started.headers().firstValue("ETag").orElse(null));
        HttpResponse<String> startedReplay = request(REVIEW_PORT, "PATCH",
                "/api/v1/assistance-requests/REQ-001/review",
                "{\"action\":\"START_REVIEW\",\"reason\":\"Review started.\"}",
                "review-start-001", "\"case-1\"", null);
        assertEquals(200, startedReplay.statusCode());
        assertEquals("true", startedReplay.headers().firstValue("Idempotency-Replayed").orElse(null));
        assertEquals(started.body(), startedReplay.body());

        HttpResponse<String> stale = request(REVIEW_PORT, "PATCH",
                "/api/v1/assistance-requests/REQ-001/review",
                "{\"action\":\"ACCEPT\",\"reason\":\"Stale acceptance.\",\"evidenceRef\":\"SIM-REVIEW-001\"}",
                "review-stale-001", "\"case-1\"", null);
        assertEquals(409, stale.statusCode());
        assertTrue(stale.body().contains("\"code\":\"STALE_VERSION\""));

        HttpResponse<String> accepted = request(REVIEW_PORT, "PATCH",
                "/api/v1/assistance-requests/REQ-001/review",
                "{\"action\":\"ACCEPT\",\"reason\":\"Evidence checked.\",\"evidenceRef\":\"SIM-REVIEW-001\"}",
                "review-accept-001", "\"case-2\"", null);
        assertEquals(200, accepted.statusCode());
        assertEquals("\"case-3\"", accepted.headers().firstValue("ETag").orElse(null));
        assertTrue(accepted.body().contains("\"status\":\"ACCEPTED\""));
        assertTrue(accepted.body().contains("\"confirmedSupportPaise\":0"));
        assertTrue(accepted.body().contains("\"remainingGapPaise\":1200000"));

        HttpResponse<String> fractionalReceipt = request(REVIEW_PORT, "POST",
                "/api/v1/assistance-requests/REQ-001/receipts",
                "{\"providerId\":\"NGO1\",\"providerReference\":\"DEMO-FRACTION\","
                        + "\"amountPaise\":500000.5,\"receivedOn\":\"" + LocalDate.now() + "\","
                        + "\"evidenceRef\":\"SIM-PROOF-1\"}",
                "receipt-fractional-001", "\"case-3\"", null);
        assertEquals(400, fractionalReceipt.statusCode());

        String receipt = "{\"providerId\":\"NGO1\",\"providerReference\":\"DEMO-5000\","
                + "\"amountPaise\":500000,\"receivedOn\":\"" + LocalDate.now() + "\","
                + "\"evidenceRef\":\"SIM-PROOF-1\"}";
        HttpResponse<String> recorded = request(REVIEW_PORT, "POST",
                "/api/v1/assistance-requests/REQ-001/receipts", receipt,
                "receipt-001", "\"case-3\"", null);
        assertEquals(201, recorded.statusCode());
        assertEquals("\"case-4\"", recorded.headers().firstValue("ETag").orElse(null));
        assertTrue(recorded.body().contains("\"confirmedSupportPaise\":500000"));
        assertTrue(recorded.body().contains("\"remainingGapPaise\":700000"));

        HttpResponse<String> receiptReplay = request(REVIEW_PORT, "POST",
                "/api/v1/assistance-requests/REQ-001/receipts", receipt,
                "receipt-001", "\"case-3\"", null);
        assertEquals(200, receiptReplay.statusCode());
        assertEquals("true", receiptReplay.headers().firstValue("Idempotency-Replayed").orElse(null));
        assertTrue(receiptReplay.body().contains("\"confirmedSupportPaise\":500000"));

        HttpResponse<String> duplicateReceipt = request(REVIEW_PORT, "POST",
                "/api/v1/assistance-requests/REQ-001/receipts", receipt,
                "receipt-002", "\"case-4\"", null);
        assertEquals(409, duplicateReceipt.statusCode());
        assertTrue(duplicateReceipt.body().contains("\"code\":\"DUPLICATE_RECEIPT\""));

        HttpResponse<String> history = request(workerPort, "GET",
                "/api/v1/assistance-requests/REQ-001/history?limit=2", null, null, null, null);
        assertEquals(200, history.statusCode());
        assertEquals(2, count(history.body(), "\"eventId\":"));
        assertNotNull(extractCursor(history.body()));
        HttpResponse<String> remainingHistory = request(workerPort, "GET",
                "/api/v1/assistance-requests/REQ-001/history?limit=2&cursor=" + extractCursor(history.body()),
                null, null, null, null);
        assertEquals(200, remainingHistory.statusCode());
        assertEquals(2, count(remainingHistory.body(), "\"eventId\":"));
        assertTrue(remainingHistory.body().contains("\"action\":\"RECEIPT_CONFIRMED\""));
        HttpResponse<String> invalidCursor = request(workerPort, "GET",
                "/api/v1/assistance-requests/REQ-001/history?cursor=not-a-valid-cursor",
                null, null, null, null);
        assertEquals(400, invalidCursor.statusCode());
        assertTrue(invalidCursor.body().contains("\"code\":\"INVALID_CURSOR\""));

        HttpResponse<String> spoofedReviewer = request(workerPort, "GET",
                "/api/v1/assistance-requests/REQ-001", null, null, null, "COORDINATOR");
        assertEquals(200, spoofedReviewer.statusCode());
        assertTrue(spoofedReviewer.body().contains("\"status\":\"SUPPORT_RECORDED\""));
    }

    private HttpResponse<String> request(int port, String method, String path, String body,
                                         String idempotencyKey, String etag, String ignoredRole) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (body != null) builder.header("Content-Type", "application/json");
        if (idempotencyKey != null) builder.header("Idempotency-Key", idempotencyKey);
        if (etag != null) builder.header("If-Match", etag);
        if (ignoredRole != null && ignoredRole.startsWith("X-Actor-Role:")) {
            builder.header("X-Actor-Role", ignoredRole.substring("X-Actor-Role:".length()));
        } else if (ignoredRole != null) {
            builder.header("X-Actor-Role", ignoredRole);
        }
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));
        return CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static int count(String text, String token) {
        return (text.length() - text.replace(token, "").length()) / token.length();
    }

    private static String extractCursor(String response) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\\\"nextCursor\\\":\\\"([^\\\"]+)\\\"").matcher(response);
        assertTrue(matcher.find());
        return matcher.group(1);
    }

    private static int freeLoopbackPort() {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            return socket.getLocalPort();
        } catch (IOException failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }
}
