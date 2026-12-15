package com.wb.websocket;

import java.io.EOFException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.wb.common.Config;
import com.wb.common.Perm;
import com.wb.graal.ContextPool;
import com.wb.util.LogUtil;
import com.wb.util.SysUtil;

import jakarta.servlet.http.HttpSession;
import jakarta.websocket.CloseReason;
import jakarta.websocket.CloseReason.CloseCodes;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

/**
 * WebSocket proxy service class for forwarding code debugging. More efficient service and security
 * management for commissioning.
 */
@ServerEndpoint(value = "/devtools", configurator = HttpSessionConfig.class)
public class DevTools {
	/**
	 * The map to save the debug address and session. Key is the debug address and value is the session.
	 */
	private static final ConcurrentHashMap<String, Session> debugSessions = new ConcurrentHashMap<>();
	/**
	 * Sync lock.
	 */
	private Object lock = new Object();
	/**
	 * Xwl path.
	 */
	private String path;

	/**
	 * WebSocket client.
	 */
	private Client wsClient;

	/**
	 * WebSocket open event.
	 * @param session WebSocket session.
	 * @param conf End point config.
	 */
	@OnOpen
	public void onOpen(Session serverSession, EndpointConfig conf) throws Exception {
		final String debugItem = "sys.ss.remoteDebug";
		if (!Config.getBool(debugItem)) {
			serverSession.close(new CloseReason(CloseCodes.CANNOT_ACCEPT,
					"Remote debug disabled, please check config item \"" + debugItem + "\"."));
			return;
		}
		var value = conf.getUserProperties().get("WbHttpSession");
		String userid;
		try {
			if (value instanceof HttpSession) {
				var httpSession = (HttpSession) value;
				userid = (String) httpSession.getAttribute("sys.userid");
				if (!Perm.permit("dev/ide", httpSession)) {
					throw new Exception("You do not have permission to access DevTools.");
				}
			} else {
				throw new Exception("The DevTools only allows connection after login.");
			}
		} catch (Throwable e) {
			serverSession
					.close(new CloseReason(CloseCodes.CANNOT_ACCEPT, "##500: " + SysUtil.getErrorText(e)));
			return;
		}
		Map<String, List<String>> map;
		Client client;
		int bufferSize = Config.getInt("sys.ss.wsBufferSize");
		String xwl;

		serverSession.setMaxTextMessageBufferSize(bufferSize);
		map = serverSession.getRequestParameterMap();
		xwl = map.get("xwl").get(0);
		path = ContextPool.getDebugUrl(userid, xwl);
		synchronized (debugSessions) {
			if (debugSessions.containsKey(path)) {
				serverSession.close(new CloseReason(CloseCodes.CANNOT_ACCEPT,
						"Debugging \"" + xwl + "\" is in progress."));
				return;
			}
			debugSessions.put(path, serverSession);
		}
		client = new Client(new URI("ws://127.0.0.1:" + Config.debugPort + "/" + path), bufferSize,
				new Handler() {
					@Override
					public void onOpen(Session session, EndpointConfig conf) {
					}

					@Override
					public void onClose(Session session, CloseReason reason) throws Exception {
						serverSession.close(reason);
					}

					@Override
					public void onMessage(String message, Session session) throws Exception {
						synchronized (lock) {
							var remote = serverSession.getBasicRemote();
							remote.sendText(message);
						}
					}

					@Override
					public void onError(Session session, Throwable error) {
						LogUtil.except(error);
					}
				});
		wsClient = client;
	}

	/**
	 * WebSocket close event.
	 * @param session WebSocket session.
	 * @param reason The close reason.
	 */
	@OnClose
	public void onClose(Session serverSession, CloseReason reason) throws Exception {
		if (path != null)
			debugSessions.remove(path);
		if (wsClient != null) {
			var session = wsClient.getSession();
			if (session != null)
				session.close(reason);
		}
	}

	/**
	 * WebSocket notify event.
	 * @param message message text.
	 * @param session WebSocket session.
	 */
	@OnMessage
	public void onMessage(String message, Session serverSession) throws Throwable {
		synchronized (lock) {
			if (wsClient != null)
				wsClient.sendSyncMessage(message);
		}
	}

	/**
	 * WebSocket error event.
	 * @param session WebSocket session.
	 * @param error Exception object.
	 */
	@OnError
	public void onError(Session session, Throwable error) {
		if (!(error instanceof EOFException))
			LogUtil.except(error);
	}

	/**
	 * Gets the WebSocket debugging session of the specified path.
	 * @return Debug session.
	 */
	public static Session getSession(String path) {
		return debugSessions.get(path);
	}
}
