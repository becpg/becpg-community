package fr.becpg.web.experimental;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Test;

import jakarta.websocket.RemoteEndpoint;
import jakarta.websocket.Session;

public class BeCPGWSHandlerTest {

	@Test
	public void sendWritesToAnOpenSession() throws Exception {
		RemoteEndpoint.Basic remote = mock(RemoteEndpoint.Basic.class);
		Session session = session(true, remote);

		BeCPGWSHandler.send(session, "{\"type\":\"LEAVING\"}");

		verify(remote).sendText("{\"type\":\"LEAVING\"}");
	}

	@Test
	public void sendSkipsAClosedSession() throws Exception {
		RemoteEndpoint.Basic remote = mock(RemoteEndpoint.Basic.class);
		Session session = session(false, remote);

		BeCPGWSHandler.send(session, "message");

		verify(remote, never()).sendText("message");
	}

	@Test
	public void sendSwallowsAnEndpointAlreadyWriting() throws Exception {
		RemoteEndpoint.Basic remote = mock(RemoteEndpoint.Basic.class);
		doThrow(new IllegalStateException("The remote endpoint was in state [TEXT_FULL_WRITING]")).when(remote).sendText("message");
		Session session = session(true, remote);

		BeCPGWSHandler.send(session, "message");

		verify(remote).sendText("message");
	}

	private static Session session(boolean open, RemoteEndpoint.Basic remote) {
		Session session = mock(Session.class);
		when(session.isOpen()).thenReturn(open);
		when(session.getId()).thenReturn("1");
		when(session.getBasicRemote()).thenReturn(remote);
		return session;
	}
}
