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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "shramshield.demo.actor-role=COORDINATOR")
@ActiveProfiles("demo")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CoordinatorDemoIntegrationTests {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    @Autowired private Environment environment;

    @Test
    void assignedCoordinatorVerifiesCorrectionAndReceivesUpdatedFinancialComparison() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/api/v1/corrections/COR-001/review"))
                .header("Content-Type", "application/json")
                .header("If-Match", "\"correction-1\"")
                .header("Idempotency-Key", "coordinator-review-correction-001")
                .method("PATCH", HttpRequest.BodyPublishers.ofString("""
                        {"decision":"VERIFY","expectedCaseVersion":5,
                         "reason":"Synthetic payroll evidence was reviewed.","evidenceRef":"SIM-PAYROLL-14-15"}
                        """))
                .build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertEquals("\"correction-2\"", response.headers().firstValue("ETag").orElse(null));
        assertTrue(response.body().contains("\"previousEstimatedLossPaise\":1200000"));
        assertTrue(response.body().contains("\"updatedEstimatedLossPaise\":1040000"));
        assertTrue(response.body().contains("\"previousRemainingGapPaise\":700000"));
        assertTrue(response.body().contains("\"updatedRemainingGapPaise\":540000"));
        assertTrue(response.body().contains("\"differencePaise\":160000"));
        assertTrue(response.body().contains("\"calculationRevision\":2"));
    }

    private URI uri(String path) { return URI.create("http://127.0.0.1:" + environment.getRequiredProperty("local.server.port", Integer.class) + path); }
}
