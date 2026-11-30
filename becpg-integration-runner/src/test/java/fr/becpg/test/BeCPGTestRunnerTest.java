package fr.becpg.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;
import org.junit.runner.RunWith;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * <p>BeCPGTestRunnerTest class.</p>
 *
 * Covers how {@link BeCPGTestRunner} reports a test it proxied to a remote Alfresco server: a remote
 * failure must be reported as a failed test that is also finished, otherwise the JUnit Platform provider
 * of surefire drops it from the count instead of failing the build.
 *
 * @author valentin
 */
public class BeCPGTestRunnerTest {

    private static final String ACS_ENDPOINT_PROP = "acs.endpoint.path";

    private static final String CONTEXT_ROOT = "/alfresco";

    private static final String LOGIN_PATH = CONTEXT_ROOT + "/service/api/login";

    private static final String TEST_WEBSCRIPT_PATH = CONTEXT_ROOT + "/service/testing/test.xml";

    private static final String LOGIN_RESPONSE = "{\"data\":{\"ticket\":\"TICKET_runnertest\"}}";

    private static final String RESPONSE_WITHOUT_RESULT = "<response><test>remote</test></response>";

    private static final String LOCAL_RUN_MESSAGE = "The runner must proxy this test to the remote server instead of running it locally";

    private static final int HTTP_OK = 200;

    private static final int HTTP_SERVER_ERROR = 500;

    private HttpServer server;

    private int testWebScriptStatus;

    private String testWebScriptBody;

    /**
     * Test class executed through the runner against the fake remote server; its body never runs locally.
     */
    @RunWith(BeCPGTestRunner.class)
    public static class RemoteSampleTest {

        @Test
        public void remoteTest() {
            fail(LOCAL_RUN_MESSAGE);
        }
    }

    @Before
    public void startFakeAlfresco() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext(LOGIN_PATH, exchange -> respond(exchange, HTTP_OK, LOGIN_RESPONSE));
        server.createContext(TEST_WEBSCRIPT_PATH, exchange -> respond(exchange, testWebScriptStatus, testWebScriptBody));
        server.start();
        System.setProperty(ACS_ENDPOINT_PROP, "http://localhost:" + server.getAddress().getPort() + CONTEXT_ROOT);
    }

    @After
    public void stopFakeAlfresco() {
        System.clearProperty(ACS_ENDPOINT_PROP);
        server.stop(0);
    }

    @Test
    public void testRemoteFailureIsReportedAsFinishedFailure() throws IOException {
        String throwable = BeCPGTestRunner.serializableToString(new AssertionError("remote assertion failed"));
        givenTestWebScriptResponse(HTTP_OK, "<response><result>" + BeCPGTestRunner.FAILURE + "</result><failures><throwable>"
                + throwable + "</throwable></failures></response>");

        assertReportedAsOneFinishedFailure(JUnitCore.runClasses(RemoteSampleTest.class));
    }

    @Test
    public void testHttpErrorIsReportedAsFinishedFailure() {
        givenTestWebScriptResponse(HTTP_SERVER_ERROR, "");

        assertReportedAsOneFinishedFailure(JUnitCore.runClasses(RemoteSampleTest.class));
    }

    @Test
    public void testUnreadableResponseIsReportedAsFinishedFailure() {
        givenTestWebScriptResponse(HTTP_OK, RESPONSE_WITHOUT_RESULT);

        assertReportedAsOneFinishedFailure(JUnitCore.runClasses(RemoteSampleTest.class));
    }

    private void givenTestWebScriptResponse(int status, String body) {
        testWebScriptStatus = status;
        testWebScriptBody = body;
    }

    private static void assertReportedAsOneFinishedFailure(Result result) {
        assertEquals("The remote test must be counted as run", 1, result.getRunCount());
        assertEquals("The remote test must be reported as failed", 1, result.getFailureCount());
        assertNotEquals("The remote test must not run locally", LOCAL_RUN_MESSAGE, result.getFailures().get(0).getMessage());
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

}
