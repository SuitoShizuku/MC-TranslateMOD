package com.mctranslatemod.translate;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// ADD: Unit tests for GAS API client URI construction, response parsing, and HTTP redirect handling
class GasTranslateClientTest {
	@Test
	void buildsUriWithAutoDetectEmptySource() {
		URI uri = GasTranslateClient.buildRequestUri(
			"https://script.google.com/macros/s/test/exec",
			"",
			"ja",
			"Hello world"
		);
		assertEquals(
			"https://script.google.com/macros/s/test/exec?text=Hello%20world&source=&target=ja",
			uri.toString()
		);
	}

	@Test
	void parsesSuccessfulGasJsonResponse() {
		GasTranslateClient.TranslationResult result = GasTranslateClient.parseGasResponse(
			200,
			"{\"code\":200,\"text\":\"こんにちは\"}"
		);
		assertTrue(result.isSuccess());
		assertEquals("こんにちは", result.text());
	}

	@Test
	void detectsApiErrorCodeAndHtmlRedirectError() {
		GasTranslateClient.TranslationResult apiErr = GasTranslateClient.parseGasResponse(
			200,
			"{\"code\":400,\"text\":\"Bad Request\"}"
		);
		assertFalse(apiErr.isSuccess());
		assertTrue(apiErr.errorMessage().contains("400"));

		GasTranslateClient.TranslationResult htmlErr = GasTranslateClient.parseGasResponse(
			200,
			"<!DOCTYPE html><html><body>Sign in</body></html>"
		);
		assertFalse(htmlErr.isSuccess());
		assertTrue(htmlErr.errorMessage().contains("全員"));
	}

	@Test
	void stripsMinecraftFormattingCodesWithoutDroppingNewlines() {
		String stripped = GasTranslateClient.sanitizeBookText("§l§cChapter 1\n§rHello §aWorld");
		assertEquals("Chapter 1\nHello World", stripped);
	}

	@Test
	void splitsLongTextIntoSafeChunks() {
		String longText = ("Hello world line.\n").repeat(300);
		List<String> chunks = GasTranslateClient.splitIntoChunks(longText, 500);
		assertTrue(chunks.size() > 1);
		assertEquals(longText, String.join("\n", chunks));
	}

	@Test
	void followsHttpRedirectLikeGasWebApp() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		int port = server.getAddress().getPort();

		server.createContext("/exec", exchange -> {
			exchange.getResponseHeaders().add("Location", "http://127.0.0.1:" + port + "/echo?" + exchange.getRequestURI().getRawQuery());
			exchange.sendResponseHeaders(302, -1);
			exchange.close();
		});

		server.createContext("/echo", exchange -> {
			String query = exchange.getRequestURI().getRawQuery();
			assertTrue(query.contains("source="));
			assertTrue(query.contains("target=ja"));
			byte[] payload = "{\"code\":200,\"text\":\"テスト成功\"}".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
			exchange.sendResponseHeaders(200, payload.length);
			try (OutputStream os = exchange.getResponseBody()) {
				os.write(payload);
			}
		});

		server.start();
		try {
			GasTranslateClient client = new GasTranslateClient();
			GasTranslateClient.TranslationResult result = client.translate(
				"http://127.0.0.1:" + port + "/exec",
				"",
				"ja",
				"Test success"
			);
			assertTrue(result.isSuccess());
			assertEquals("テスト成功", result.text());
		} finally {
			server.stop(0);
		}
	}
}
