package com.wb.websocket;

import java.net.URI;

import jakarta.websocket.ClientEndpoint;
import jakarta.websocket.CloseReason;
import jakarta.websocket.ContainerProvider;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.WebSocketContainer;

/**
 * WebSocket client.
 */
@ClientEndpoint
public class Client {
	/**
	 * Client session.
	 */
	private Session session;
	/**
	 * Handler.
	 */
	private Handler handler;

	/**
	 * WebSocket client constructor.
	 * @param uri The server URI address.
	 * @param wsBufferSize Maximum text buffer size.
	 * @param handler Message event processing handler.
	 */
	public Client(URI uri, int wsBufferSize, Handler handler) {
		try {
			this.handler = handler;
			WebSocketContainer container = ContainerProvider.getWebSocketContainer();
			container.setDefaultMaxTextMessageBufferSize(wsBufferSize);
			container.connectToServer(this, uri);
		} catch (Throwable e) {
			throw new RuntimeException("Connect to \"" + uri + "\" failed", e);
		}
	}

	/**
	 * WebSocket open event.
	 * @param session WebSocket session.
	 * @param conf End point config.
	 */
	@OnOpen
	public void onOpen(Session session, EndpointConfig conf) throws Exception {
		this.session = session;
		handler.onOpen(session, conf);
	}

	/**
	 * WebSocket close event.
	 * @param session WebSocket session.
	 * @param reason The close reason.
	 */
	@OnClose
	public void onClose(Session session, CloseReason reason) throws Exception {
		this.session = null;
		handler.onClose(session, reason);
	}

	/**
	 * WebSocket notify event.
	 * @param message message text.
	 * @param session WebSocket session.
	 */
	@OnMessage
	public void onMessage(String message, Session session) throws Exception {
		handler.onMessage(message, session);
	}

	/**
	 * WebSocket error event.
	 * @param session WebSocket session.
	 * @param error Exception object.
	 */
	@OnError
	public void onError(Session session, Throwable error) throws Exception {
		handler.onError(session, error);
	}

	/**
	 * Send message. If the session has been closed, an exception is thrown.
	 * @param message The message to be sent.
	 */
	public void sendMessage(String message) throws Exception {
		if (session == null || !session.isOpen())
			throw new RuntimeException("Session closed");
		session.getAsyncRemote().sendText(message);
	}

	/**
	 * Send synchronize message. If the session has been closed, an exception is thrown.
	 * @param message The message to be sent.
	 */
	public void sendSyncMessage(String message) throws Exception {
		if (session == null || !session.isOpen())
			throw new RuntimeException("Session closed");
		session.getBasicRemote().sendText(message);
	}

	/**
	 * Get session.
	 * @return Session object or null if the session has been closed.
	 */
	public Session getSession() {
		if (session == null || !session.isOpen())
			return null;
		else
			return this.session;
	}
}