package com.menix.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BackendApplicationTests {

	private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

	@Autowired
	private Environment environment;

	@Autowired
	private BuildProperties buildProperties;

	@Test
	void contextLoads() {
	}

	@Test
	void systemStatusReturnsTheBackwardCompatibleJsonContract() throws Exception {
		HttpResponse<String> response = get("/api/v1/system/status");

		assertEquals(200, response.statusCode());
		assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
		assertTrue(response.body().contains("\"application\":\"ShramShield\""));
		assertTrue(response.body().contains("\"team\":\"Menix\""));
		assertTrue(response.body().contains("\"status\":\"RUNNING\""));
		assertTrue(response.body().contains("\"message\":\"ShramShield API is running successfully\""));
	}

	@Test
	void systemStatusReportsTheMavenBuildVersion() throws Exception {
		HttpResponse<String> response = get("/api/v1/system/status");

		assertEquals(200, response.statusCode());
		assertTrue(response.body().contains("\"version\":\"" + buildProperties.getVersion() + "\""));
		assertEquals("0.0.1-SNAPSHOT", buildProperties.getVersion());
	}

	@Test
	void actuatorHealthReturnsUpWithoutComponentDetails() throws Exception {
		HttpResponse<String> response = get("/actuator/health");

		assertEquals(200, response.statusCode());
		assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
		assertTrue(response.body().contains("\"status\":\"UP\""));
		assertFalse(response.body().contains("components"));
		assertFalse(response.body().contains("diskSpace"));
		assertFalse(response.body().contains("details"));
	}

	@Test
	void unknownEndpointReturnsSafeNotFoundResponse() throws Exception {
		HttpResponse<String> response = get("/api/v1/system/not-a-route");

		assertEquals(404, response.statusCode());
		assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
		assertTrue(response.body().contains("\"code\":\"NOT_FOUND\""));
		assertFalse(response.body().contains("NoResourceFoundException"));
		assertFalse(response.body().contains("stackTrace"));
	}

	@Test
	void protectedBusinessRoutesFailClosedWithoutAnAuthenticatedProfile() throws Exception {
		HttpResponse<String> response = get("/api/v1/me");

		assertEquals(401, response.statusCode());
		assertTrue(response.body().contains("\"code\":\"UNAUTHENTICATED\""));
		assertFalse(response.body().contains("W001"));
		assertFalse(response.body().contains("stackTrace"));
	}

	@Test
	void unsupportedMethodReturnsSafeClientError() throws Exception {
		HttpRequest request = HttpRequest.newBuilder(uri("/api/v1/system/status"))
				.header("Accept", "application/json")
				.POST(HttpRequest.BodyPublishers.noBody())
				.build();
		HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

		assertEquals(405, response.statusCode());
		assertTrue(response.body().contains("\"code\":\"METHOD_NOT_ALLOWED\""));
		assertFalse(response.body().contains("exception"));
		assertFalse(response.body().contains("at com.menix"));
	}

	@Test
	void responsesIncludeServerGeneratedRequestIds() throws Exception {
		HttpResponse<String> response = get("/api/v1/system/status");

		String requestId = response.headers().firstValue("X-Request-Id").orElse(null);
		assertNotNull(requestId);
		assertTrue(requestId.matches("[0-9a-fA-F-]{36}"));
	}

	@Test
	void errorBodyUsesTheRequestCorrelationIdAndDoesNotExposeImplementationDetails() throws Exception {
		HttpResponse<String> response = get("/api/v1/does-not-exist");

		String requestId = response.headers().firstValue("X-Request-Id").orElseThrow();
		assertEquals(404, response.statusCode());
		assertTrue(response.body().contains("\"requestId\":\"" + requestId + "\""));
		assertFalse(response.body().contains("exception"));
		assertFalse(response.body().contains("stackTrace"));
		assertFalse(response.body().contains("D:\\mensi"));
	}

	private HttpResponse<String> get(String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(uri(path))
				.header("Accept", "application/json")
				.GET()
				.build();
		return HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private URI uri(String path) {
		int port = environment.getRequiredProperty("local.server.port", Integer.class);
		return URI.create("http://127.0.0.1:" + port + path);
	}
}
