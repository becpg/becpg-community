package fr.becpg.repo.web.scripts.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.alfresco.repo.transaction.RetryingTransactionHelper.RetryingTransactionCallback;
import org.alfresco.service.cmr.repository.NodeRef;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.springframework.extensions.surf.util.Content;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.entity.remote.RemoteEntityService;
import fr.becpg.repo.entity.remote.RemoteParams;
import fr.becpg.repo.search.IndexWaitStatus;
import fr.becpg.repo.search.IndexedWrite;
import fr.becpg.repo.search.impl.IndexedWriteRunner;

/**
 * Unit tests of the {@code waitForIndex} parameter of the remote entity creation.
 */
public class CreateEntityWebScriptTest {

    private static final NodeRef ENTITY = new NodeRef("workspace://SpacesStore/entity");
    private static final String BODY = "{\"entity\":{}}";
    private static final String JSON = "json";

    private final CreateEntityWebScript webScript = new CreateEntityWebScript();
    private final RemoteEntityService remoteEntityService = mock(RemoteEntityService.class);
    private final IndexedWriteRunner runner = mock(IndexedWriteRunner.class);
    private final WebScriptRequest req = mock(WebScriptRequest.class);
    private final WebScriptResponse resp = mock(WebScriptResponse.class);
    private final StringWriter output = new StringWriter();

    @Before
    @SuppressWarnings("unchecked")
    public void setUp() throws IOException {
        webScript.setRemoteEntityService(remoteEntityService);
        webScript.setIndexedWriteRunner(runner);
        Content content = mock(Content.class);
        when(content.getInputStream()).thenAnswer(invocation -> new ByteArrayInputStream(BODY.getBytes(StandardCharsets.UTF_8)));
        when(req.getContent()).thenReturn(content);
        when(req.getParameter(AbstractEntityWebScript.PARAM_FORMAT)).thenReturn(JSON);
        when(resp.getWriter()).thenReturn(output);
        when(remoteEntityService.createOrUpdateEntity(any(), any(InputStream.class), any(RemoteParams.class))).thenReturn(ENTITY);
        when(runner.write(any(RetryingTransactionCallback.class), anyBoolean(), any(Duration.class)))
                .thenAnswer(invocation -> runWrite(invocation.getArgument(0), invocation.getArgument(1)));
    }

    @Test
    public void aWriteThatWaitedTellsItsIndexStatus() throws IOException {
        when(req.getParameter(AbstractEntityWebScript.PARAM_WAIT_FOR_INDEX)).thenReturn("true");

        webScript.executeInternal(req, resp);

        assertEquals(IndexWaitStatus.INDEXED.name(), new JSONObject(output.toString()).getString("indexStatus"));
        verify(resp).setHeader(AbstractEntityWebScript.INDEX_STATUS_HEADER, IndexWaitStatus.INDEXED.name());
        verify(runner).write(any(), eq(true), eq(Duration.ofSeconds(30)));
    }

    @Test
    public void aWriteThatDoesNotWaitAnswersAsBefore() throws IOException {
        webScript.executeInternal(req, resp);

        assertFalse(new JSONObject(output.toString()).has("indexStatus"));
        verify(resp, never()).setHeader(any(), any());
    }

    private static IndexedWrite<Object> runWrite(RetryingTransactionCallback<Object> write, boolean waitForIndex) throws Throwable {
        Object result = write.execute();
        return waitForIndex ? IndexedWrite.awaited(result, IndexWaitStatus.INDEXED) : IndexedWrite.notAwaited(result);
    }
}
