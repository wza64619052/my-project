package com.wb.websocket;

import com.wb.util.WebUtil;

import jakarta.servlet.http.HttpSession;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.ServerEndpointConfig;
import jakarta.websocket.server.ServerEndpointConfig.Configurator;

/**
 * Get the HTTP session class by WebSocket.
 */
public class HttpSessionConfig extends Configurator {
	public void modifyHandshake(ServerEndpointConfig sec, HandshakeRequest request,
			HandshakeResponse response) {
		HttpSession httpSession = (HttpSession) request.getHttpSession();
		sec.getUserProperties().put("WbHttpSession",
				httpSession != null && WebUtil.isLogined(httpSession) ? httpSession : false);
	}
}