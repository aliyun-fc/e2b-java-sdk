package dev.e2b.sdk;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.e2b.sdk.client.ConnectionConfig;
import dev.e2b.sdk.exception.InvalidArgumentException;
import dev.e2b.sdk.model.NewSandbox;
import dev.e2b.sdk.model.PauseSandboxOutput;
import dev.e2b.sdk.model.SandboxAutoResumeConfig;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.*;

import java.io.IOException;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class PauseMemoryTest {

    private MockWebServer server;
    private ConnectionConfig config;
    private final ObjectMapper mapper = new ObjectMapper();

    private static final String CREATE_RESPONSE =
            "{\"sandboxID\":\"sbx-pm\",\"domain\":\"sandbox.e2b.app\","
                    + "\"templateID\":\"base\",\"clientID\":\"c-1\",\"envdVersion\":\"0.1.0\","
                    + "\"envdAccessToken\":\"tok-pm\"}";

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        config = ConnectionConfig.builder()
                .apiKey("e2b_test_key")
                .apiUrl(server.url("/").toString().replaceAll("/$", ""))
                .domain("localhost")
                .build();
    }

    @AfterEach
    void tearDown() throws IOException {
        server.shutdown();
    }

    private Sandbox createSandbox() {
        server.enqueue(new MockResponse()
                .setBody(CREATE_RESPONSE)
                .setHeader("Content-Type", "application/json"));
        return Sandbox.create("base", config);
    }

    private void enqueuePauseOk() {
        server.enqueue(new MockResponse()
                .setResponseCode(204)
                .setHeader("X-Request-ID", "req-pause"));
    }

    // -------------------------------------------------------------------------
    // Pause wire format — instance
    // -------------------------------------------------------------------------

    @Test
    void pause_noArg_sendsEmptyBody() throws Exception {
        Sandbox sandbox = createSandbox();
        server.takeRequest();
        enqueuePauseOk();

        sandbox.pause();

        RecordedRequest req = server.takeRequest();
        assertEquals("POST", req.getMethod());
        assertEquals("/sandboxes/sbx-pm/pause", req.getPath());
        assertEquals(0, req.getBodySize());
    }

    @Test
    void pause_null_sendsEmptyBody() throws Exception {
        Sandbox sandbox = createSandbox();
        server.takeRequest();
        enqueuePauseOk();

        sandbox.pause((Boolean) null);

        RecordedRequest req = server.takeRequest();
        assertEquals(0, req.getBodySize());
    }

    @Test
    void pause_true_sendsMemoryTrue() throws Exception {
        Sandbox sandbox = createSandbox();
        server.takeRequest();
        enqueuePauseOk();

        sandbox.pause(Boolean.TRUE);

        RecordedRequest req = server.takeRequest();
        JsonNode body = mapper.readTree(req.getBody().readUtf8());
        assertTrue(body.path("memory").asBoolean());
        assertEquals(1, body.size());
    }

    @Test
    void pause_false_sendsMemoryFalse() throws Exception {
        Sandbox sandbox = createSandbox();
        server.takeRequest();
        enqueuePauseOk();

        sandbox.pause(Boolean.FALSE);

        RecordedRequest req = server.takeRequest();
        JsonNode body = mapper.readTree(req.getBody().readUtf8());
        assertFalse(body.path("memory").asBoolean());
        assertTrue(body.has("memory"));
        assertEquals(1, body.size());
    }

    @Test
    void pause_returnsRequestIdAndHeaders() throws Exception {
        Sandbox sandbox = createSandbox();
        server.takeRequest();
        enqueuePauseOk();

        PauseSandboxOutput output = sandbox.pause(false);

        assertEquals("req-pause", output.getRequestId());
        assertNotNull(output.getHeaders());
    }

    // -------------------------------------------------------------------------
    // Pause wire format — static
    // -------------------------------------------------------------------------

    @Test
    void pause_static_noArg_sendsEmptyBody() throws Exception {
        enqueuePauseOk();

        Sandbox.pause("sbx-static", config);

        RecordedRequest req = server.takeRequest();
        assertEquals("POST", req.getMethod());
        assertEquals("/sandboxes/sbx-static/pause", req.getPath());
        assertEquals(0, req.getBodySize());
    }

    @Test
    void pause_static_false_sendsMemoryFalse() throws Exception {
        enqueuePauseOk();

        Sandbox.pause("sbx-static", config, Boolean.FALSE);

        RecordedRequest req = server.takeRequest();
        JsonNode body = mapper.readTree(req.getBody().readUtf8());
        assertFalse(body.path("memory").asBoolean());
        assertTrue(body.has("memory"));
    }

    // -------------------------------------------------------------------------
    // Create wire format — autoPauseMemory serialization
    // -------------------------------------------------------------------------

    @Test
    void create_omitsAutoPauseMemoryWhenNull() throws Exception {
        server.enqueue(new MockResponse()
                .setBody(CREATE_RESPONSE)
                .setHeader("Content-Type", "application/json"));

        Sandbox.create("base", config, NewSandbox.builder()
                .autoPause(true)
                .build());

        RecordedRequest req = server.takeRequest();
        JsonNode body = mapper.readTree(req.getBody().readUtf8());
        assertFalse(body.has("autoPauseMemory"));
    }

    @Test
    void create_serializesAutoPauseMemoryTrue() throws Exception {
        server.enqueue(new MockResponse()
                .setBody(CREATE_RESPONSE)
                .setHeader("Content-Type", "application/json"));

        Sandbox.create("base", config, NewSandbox.builder()
                .autoPause(true)
                .autoPauseMemory(true)
                .build());

        RecordedRequest req = server.takeRequest();
        JsonNode body = mapper.readTree(req.getBody().readUtf8());
        assertTrue(body.path("autoPauseMemory").asBoolean());
    }

    @Test
    void create_serializesAutoPauseMemoryFalse() throws Exception {
        server.enqueue(new MockResponse()
                .setBody(CREATE_RESPONSE)
                .setHeader("Content-Type", "application/json"));

        Sandbox.create("base", config, NewSandbox.builder()
                .autoPause(true)
                .autoPauseMemory(false)
                .build());

        RecordedRequest req = server.takeRequest();
        JsonNode body = mapper.readTree(req.getBody().readUtf8());
        assertTrue(body.has("autoPauseMemory"));
        assertFalse(body.path("autoPauseMemory").asBoolean());
    }

    @Test
    void create_copyBuilderPreservesAutoPauseMemory() throws Exception {
        server.enqueue(new MockResponse()
                .setBody(CREATE_RESPONSE)
                .setHeader("Content-Type", "application/json"));

        Sandbox.create("base", config, NewSandbox.builder()
                .autoPause(true)
                .autoPauseMemory(false)
                .envVars(Collections.singletonMap("FOO", "bar"))
                .build());

        RecordedRequest req = server.takeRequest();
        JsonNode body = mapper.readTree(req.getBody().readUtf8());
        assertTrue(body.has("autoPauseMemory"));
        assertFalse(body.path("autoPauseMemory").asBoolean());
    }

    // -------------------------------------------------------------------------
    // Client-side validation
    // -------------------------------------------------------------------------

    @Test
    void create_autoPauseMemoryTrue_withoutAutoPause_throws() {
        assertThrows(InvalidArgumentException.class, () ->
                Sandbox.create("base", config, NewSandbox.builder()
                        .autoPauseMemory(true)
                        .build()));
        assertEquals(0, server.getRequestCount());
    }

    @Test
    void create_autoPauseMemoryFalse_withoutAutoPause_throws() {
        assertThrows(InvalidArgumentException.class, () ->
                Sandbox.create("base", config, NewSandbox.builder()
                        .autoPauseMemory(false)
                        .build()));
        assertEquals(0, server.getRequestCount());
    }

    @Test
    void create_autoPauseMemoryFalse_autoPauseFalse_throws() {
        assertThrows(InvalidArgumentException.class, () ->
                Sandbox.create("base", config, NewSandbox.builder()
                        .autoPause(false)
                        .autoPauseMemory(false)
                        .build()));
        assertEquals(0, server.getRequestCount());
    }

    @Test
    void create_autoResume_withAutoPauseMemoryFalse_throws() {
        assertThrows(InvalidArgumentException.class, () ->
                Sandbox.create("base", config, NewSandbox.builder()
                        .autoPause(true)
                        .autoPauseMemory(false)
                        .autoResume(SandboxAutoResumeConfig.builder().enabled(true).build())
                        .build()));
        assertEquals(0, server.getRequestCount());
    }

    @Test
    void create_autoResume_withoutAutoPause_throws() {
        assertThrows(InvalidArgumentException.class, () ->
                Sandbox.create("base", config, NewSandbox.builder()
                        .autoResume(SandboxAutoResumeConfig.builder().enabled(true).build())
                        .build()));
        assertEquals(0, server.getRequestCount());
    }

    @Test
    void create_autoResumeDisabled_withMemoryFalse_ok() throws Exception {
        server.enqueue(new MockResponse()
                .setBody(CREATE_RESPONSE)
                .setHeader("Content-Type", "application/json"));

        Sandbox.create("base", config, NewSandbox.builder()
                .autoPause(true)
                .autoPauseMemory(false)
                .autoResume(SandboxAutoResumeConfig.builder().enabled(false).build())
                .build());

        assertEquals(1, server.getRequestCount());
    }

    @Test
    void create_autoResume_withMemoryNull_ok() throws Exception {
        server.enqueue(new MockResponse()
                .setBody(CREATE_RESPONSE)
                .setHeader("Content-Type", "application/json"));

        Sandbox.create("base", config, NewSandbox.builder()
                .autoPause(true)
                .autoResume(SandboxAutoResumeConfig.builder().enabled(true).build())
                .build());

        assertEquals(1, server.getRequestCount());
    }

    @Test
    void create_autoPauseMemoryTrue_autoPauseTrue_ok() throws Exception {
        server.enqueue(new MockResponse()
                .setBody(CREATE_RESPONSE)
                .setHeader("Content-Type", "application/json"));

        Sandbox.create("base", config, NewSandbox.builder()
                .autoPause(true)
                .autoPauseMemory(true)
                .build());

        assertEquals(1, server.getRequestCount());
    }
}