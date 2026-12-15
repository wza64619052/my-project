package com.wb.websocket;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;

import com.wb.common.Base;
import com.wb.common.Config;
import com.wb.common.ModuleData;
import com.wb.common.Perm;
import com.wb.common.Sessions;
import com.wb.common.UrlBuffer;
import com.wb.common.Xwl;
import com.wb.tool.VirtualRequest;
import com.wb.tool.VirtualResponse;
import com.wb.util.FileUtil;
import com.wb.util.LogUtil;
import com.wb.util.StringUtil;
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
 * WebSocket service class.
 */
@ServerEndpoint(value = "/s", configurator = HttpSessionConfig.class)
public class Service {
	/**
	 * The http session object associated with the WebSocket.
	 */
	private HttpSession httpSession;
	/**
	 * WebSocket name.
	 */
	private String name;
	/**
	 * XWL module path.
	 */
	private String xwl;
	/**
	 * Current user roles.
	 */
	private String[] roles;
	/**
	 * XWL module params.
	 */
	private JSONObject xwlParams;

	/**
	 * WebSocket notify event.
	 * @param message message text.
	 * @param session WebSocket session.
	 */
	@OnMessage
	public void onMessage(String message, Session session) {
		if ("$$~!@ping".equals(message)) {
			try {
				session.getBasicRemote().sendText("$$~!@pong");
			} catch (IOException e) {
				// ignore
			}
		} else {
			handleMessage(message, session, "message", null, null);
		}
	}

	/**
	 * WebSocket notify event.
	 * @param message message InputStream.
	 * @param session WebSocket session.
	 */
	@OnMessage
	public void onMessage(InputStream is, Session session) {
		handleMessage(is, session, "message", null, null);
	}

	/**
	 * WebSocket open event.
	 * @param session WebSocket session.
	 * @param conf End point config.
	 */
	@OnOpen
	public void onOpen(Session session, EndpointConfig conf) {
		try {
			var paramMap = session.getRequestParameterMap();
			int i;
			Object value;
			String modulePath;

			session.setMaxTextMessageBufferSize(Config.getInt("sys.service.wsBufferSize"));
			session.setMaxBinaryMessageBufferSize(Config.getInt("sys.service.wsBinBufferSize"));
			session.setMaxIdleTimeout(Config.getInt("sys.session.wsTimeout"));
			name = StringUtil.select(getParam(paramMap, "name"), "default");
			value = conf.getUserProperties().get("WbHttpSession");
			if (value instanceof HttpSession)
				httpSession = (HttpSession) value;
			if (httpSession == null && ("1".equals(getParam(paramMap, "login"))
					|| !Config.getBool("sys.session.anonymousWebsocket"))) {
				throw new Exception("The WebSocket only allows connection after login.");
			}
			if (name.startsWith("$"))
				modulePath = UrlBuffer.getBuffer().get('/' + name.substring(1));
			else if (name.endsWith(".xwl"))
				modulePath = name;
			else
				modulePath = null;
			if (modulePath != null && !Perm.permit(modulePath, httpSession)) {
				throw new Exception("You do not have permission to access \"" + modulePath + "\".");
			}
			xwl = getParam(paramMap, "xwl");
			if (httpSession != null)
				roles = (String[]) httpSession.getAttribute("sys.roles");
			if (xwl != null) {
				i = xwl.indexOf("{");
				if (i != -1) {
					xwlParams = new JSONObject(xwl.substring(i).trim());
					xwl = xwl.substring(0, i).trim();
				}
				if (xwl.startsWith("$"))
					xwl = xwl.substring(1);
				xwl = FileUtil.getXwlPath(xwl);
			}
			Sessions.addWSSession(httpSession, session, name);
			handleMessage(null, session, "open", null, null);
		} catch (Throwable e) {
			try {
				session.close(new CloseReason(CloseCodes.CANNOT_ACCEPT, "##500: " + SysUtil.getErrorText(e)));
			} catch (Throwable ex) {
				//Ignore
			}
			processException(e);
		}
	}

	/**
	 * WebSocket close event.
	 * @param session WebSocket session.
	 * @param reason The close reason.
	 */
	@OnClose
	public void onClose(Session session, CloseReason reason) {
		if (Base.isShutdown) {
			return;
		}
		handleMessage(null, session, "close", reason, null);
		Sessions.removeWSSession(httpSession, session);
	}

	/**
	 * WebSocket error event.
	 * @param session WebSocket session.
	 * @param error Exception object.
	 */
	@OnError
	public void onError(Session session, Throwable error) {
		if (!(error instanceof EOFException))
			processException(error);
		handleMessage(null, session, "error", null, error);
	}

	/**
	 * Show exception message.
	 * @param exception Exception object.
	 */
	private void processException(Throwable exception) {
		LogUtil.except(exception, httpSession);
	}

	/**
	 * Get the parameter with the specified name in Map.
	 * @param map The map.
	 * @param name Parameter name.
	 * @return The value. Returns null if not found.
	 */
	private String getParam(Map<String, List<String>> map, String name) {
		var list = map.get(name);

		if (list != null && list.size() > 0)
			return list.get(0);
		else
			return null;
	}

	/**
	 * Processes WebSocket messages sent by client.
	 * @param data Data object.
	 * @param session Session object.
	 * @param event Event type.
	 * @param reason Close reason.
	 * @param error Throwable error.
	 */
	private void handleMessage(Object data, Session session, String event, CloseReason closeReason,
			Throwable error) {
		if (xwl == null)
			return;
		try {
			ModuleData module;
			module = Xwl.get(xwl);
			if (module == null)
				throw new Exception("Invalid xwl: " + xwl);
			// HttpSession may expire; cache roles for consistent WebSocket session.
			if (module.loginRequired && !Perm.permit(xwl, roles))
				throw new Exception("Access denied: " + xwl);
			VirtualRequest request = new VirtualRequest(httpSession);
			VirtualResponse response = new VirtualResponse();
			String[] paramNames = { "data", "event", "session", "httpSession", "closeReason", "error",
					"inWSSession" };
			Object[] paramValues = { data, event, session, httpSession, closeReason, error, true };

			if (xwlParams != null) {
				var names = xwlParams.keySet();
				for (String name : names) {
					request.setAttribute(name, xwlParams.opt(name));
				}
			}
			if (module.serverSource != null)
				Xwl.executeScript(module, request, response, paramNames, paramValues);
			if (module.serverMethod != null)
				SysUtil.executeMethod(module.serverMethod, request, response, paramNames, paramValues);
		} catch (Throwable e) {
			processException(e);
		}
	}
}