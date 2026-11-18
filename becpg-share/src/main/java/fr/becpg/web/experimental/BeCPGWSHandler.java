package fr.becpg.web.experimental;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONObject;

import jakarta.websocket.CloseReason;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;

/**
 * <p>BeCPGWSHandler class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@ServerEndpoint(value = "/becpgws/{store_type}/{store_id}/{id}/{user}/{mode}")
public class BeCPGWSHandler {

	/** Constant <code>userSessions</code> */
	private static final Map<String, Session> userSessions = new ConcurrentHashMap<>();

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(BeCPGWSHandler.class);

	/**
	 * <p>onOpen.</p>
	 *
	 * @param session a {@link jakarta.websocket.Session} object.
	 * @param room a {@link java.lang.String} object.
	 * @param user a {@link java.lang.String} object.
	 * @param mode a {@link java.lang.String} object
	 */
	@OnOpen
	public void onOpen(Session session, @PathParam("id") final String room, @PathParam("user") final String user, @PathParam("mode") final String mode) {
		logger.debug("Connected ... " + session.getId() + " to room " + room);

		session.getUserProperties().put("room", room);
		session.getUserProperties().put("user", user);
		session.getUserProperties().put("mode", mode);
		BeCPGWSHandler.userSessions.put(session.getId(), session);

		for (Session s : BeCPGWSHandler.userSessions.values()) {
			if (isPeer(session, s, room)) {
				JSONObject message = new JSONObject();
				message.put("type", "JOINING");
				message.put("user", s.getUserProperties().get("user"));
				message.put("mode", s.getUserProperties().get("mode"));
				send(session, message.toString());

				message = new JSONObject();
				message.put("type", "JOINING");
				message.put("user", user);
				message.put("mode", mode);
				send(s, message.toString());
			}
		}
	}

	/**
	 * <p>onMessage.</p>
	 *
	 * @param message a {@link java.lang.String} object.
	 * @param session a {@link jakarta.websocket.Session} object.
	 */
	@OnMessage
	public void onMessage(String message, Session session) {

		logger.debug("Receiving ... " + session.getId());
		String room = (String) session.getUserProperties().get("room");
		for (Session s : BeCPGWSHandler.userSessions.values()) {
			if (isPeer(session, s, room)) {
				send(s, message);
			}
		}

	}

	/**
	 * <p>onClose.</p>
	 *
	 * @param session a {@link jakarta.websocket.Session} object.
	 * @param closeReason a {@link jakarta.websocket.CloseReason} object.
	 */
	@OnClose
	public void onClose(Session session, CloseReason closeReason) {
		logger.debug(String.format("Session %s closed because of %s", session.getId(), closeReason));
		BeCPGWSHandler.userSessions.remove(session.getId());
		String room = (String) session.getUserProperties().get("room");
		JSONObject message = new JSONObject();
		message.put("type", "LEAVING");
		message.put("user", session.getUserProperties().get("user"));

		for (Session s : BeCPGWSHandler.userSessions.values()) {
			if (isPeer(session, s, room)) {
				send(s, message.toString());
			}
		}
	}

	private static boolean isPeer(Session session, Session other, String room) {
		return other.isOpen() && room != null && room.equals(other.getUserProperties().get("room")) && !other.getId().equals(session.getId());
	}

	/**
	 * Sends a text frame to one peer. Tomcat refuses two concurrent sends on the same session
	 * (TEXT_FULL_WRITING) and any send on a session closed meanwhile: the sends are serialized per
	 * session, and a peer that left is skipped without stopping the broadcast to the others.
	 */
	static void send(Session session, String text) {
		synchronized (session) {
			try {
				if (session.isOpen()) {
					session.getBasicRemote().sendText(text);
				}
			} catch (IOException | IllegalStateException e) {
				logger.debug("Cannot send to websocket session " + session.getId() + ": " + e.getMessage());
			}
		}
	}

	/**
	 * <p>onError.</p>
	 *
	 * @param session a {@link jakarta.websocket.Session} object.
	 * @param thr a {@link java.lang.Throwable} object.
	 */
	@OnError
	public void onError(Session session, Throwable thr) {
		if (!session.isOpen()) {
			BeCPGWSHandler.userSessions.remove(session.getId());
		}
		if (logger.isDebugEnabled()) {
			logger.debug(thr, thr);
		}
	}

}
