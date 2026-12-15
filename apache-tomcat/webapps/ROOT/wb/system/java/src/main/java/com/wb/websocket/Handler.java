package com.wb.websocket;

import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.Session;

/**
 * WebSocket message handling event.
 */
public interface Handler {
	/**
	 * WebSocket open event.
	 * @param session WebSocket session.
	 * @param conf End point config.
	 */
	public void onOpen(Session session, EndpointConfig conf) throws Exception;

	/**
	 * WebSocket close event.
	 * @param session WebSocket session.
	 * @param reason The close reason.
	 */
	public void onClose(Session session, CloseReason reason) throws Exception;

	/**
	 * WebSocket notify event.
	 * @param message message text.
	 * @param session WebSocket session.
	 */
	public void onMessage(String message, Session session) throws Exception;

	/**
	 * WebSocket error event.
	 * @param session WebSocket session.
	 * @param error Exception object.
	 */
	public void onError(Session session, Throwable error) throws Exception;
}
