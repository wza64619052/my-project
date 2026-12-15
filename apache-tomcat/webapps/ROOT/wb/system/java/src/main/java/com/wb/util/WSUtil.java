package com.wb.util;

import java.io.InputStream;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.io.IOUtils;

import com.wb.common.Sessions;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.websocket.Session;

/**
 * WebSocket utilities.
 */
public class WSUtil {
	/**
	 * Send object to all WebSocket sessions with the specified name in the HTTP session associated with the
	 * specified request object.
	 * @param request The request object.
	 * @param name The WebSocket name.
	 * @param object The object to be sent, such as InputStream, bytes and string.
	 */
	public static void send(HttpServletRequest request, String name, Object object) throws Exception {
		send(request.getSession(false), name, object);
	}

	/**
	 * Send object to all WebSocket sessions with the specified name in all HTTP sessions associated with the
	 * specified user id.
	 * @param userid The user id.
	 * @param name The WebSocket name.
	 * @param object The object to be sent, such as InputStream, bytes and string.
	 */
	public static void send(String userid, String name, Object object) throws Exception {
		var sessions = Sessions.getSessions(userid);
		if (sessions == null)
			return;
		var es = sessions.entrySet();
		for (var e : es)
			send(e.getKey(), name, object);
	}

	/**
	 * Send object to all WebSocket sessions with the specified name in the specified Http session. 
	 * @param httpSession The Http session.
	 * @param name The WebSocket name.
	 * @param object The object to be sent, such as InputStream, bytes and string.
	 */
	public static void send(HttpSession httpSession, String name, Object object) throws Exception {
		var map = Sessions.getWSMap(httpSession);
		if (map == null)
			return;
		var es = map.entrySet();
		Session session;

		for (var e : es) {
			if (e.getValue().equals(name)) {
				session = e.getKey();
				if (session.isOpen())
					send(session, object);
			}
		}
	}

	/**
	 * Broadcast object to all WebSocket sessions with the specified name to all active users.
	 * If sending to a user fails, the system throws the first exception message. However,
	 * it does not affect sending to other users.
	 * @param name The WebSocket name.
	 * @param object The object to be sent, such as InputStream, bytes and string.
	 * @param logined Whether user is logined, true - logined user, false - unlogined user, null - all.
	 */
	public static void broadcast(String name, Object object, Boolean logined) throws Exception {
		ConcurrentHashMap<String, ConcurrentHashMap<HttpSession, Object>> map;
		Set<Entry<String, ConcurrentHashMap<HttpSession, Object>>> es;
		Exception error = null;
		Set<Entry<HttpSession, Object>> sessionES;

		if (logined == null || logined) {
			map = Sessions.getSessionMap();
			es = map.entrySet();
			for (var e : es) {
				sessionES = e.getValue().entrySet();
				for (var sessionE : sessionES) {
					try {
						//try,catch to prevent all failure
						send(sessionE.getKey(), name, object);
					} catch (Exception ex) {
						if (error == null)
							error = ex;
					}
				}
			}
		}
		if (logined == null || !logined) {
			var wsEs = Sessions.getNoLoginMap().entrySet();
			for (var wsE : wsEs) {
				if (wsE.getValue().equals(name)) {
					try {
						send(wsE.getKey(), object);
					} catch (Exception ex) {
						if (error == null)
							error = ex;
					}
				}
			}
		}
		//throw first exception
		if (error != null)
			throw error;
	}

	/**
	 * Send object to all logined WebSocket sessions with the specified name to all active users.
	 * If sending to a user fails, the system throws the first exception message. However,
	 * it does not affect sending to other users.
	 * @param name The WebSocket name.
	 * @param object The object to be sent, such as InputStream, bytes and string.
	 */
	public static void send(String name, Object object) throws Exception {
		broadcast(name, object, true);
	}

	/**
	 * Send object to the specified WebSocket session.
	 * @param session The WebSocket session.
	 * @param object The object to be sent, such as InputStream, bytes and string.
	 */
	public static void send(Session session, Object object) throws Exception {
		synchronized (session) {
			if (object instanceof InputStream) {
				try (var os = session.getBasicRemote().getSendStream()) {
					IOUtils.copy((InputStream) object, os);
					os.flush();
				}
			} else if (object instanceof byte[]) {
				try (var os = session.getBasicRemote().getSendStream()) {
					os.write((byte[]) object);
					os.flush();
				}
			} else {
				session.getBasicRemote().sendText(object == null ? "" : object.toString());
			}
		}
	}
}
