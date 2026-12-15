package com.wb.common;

import java.util.ArrayList;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.wb.util.WebUtil;

import jakarta.servlet.http.HttpSession;
import jakarta.websocket.Session;

/**
 * Maintain and manage all session classes.
 */
public class Sessions {
	/**
	 * Place holder value.
	 */
	private static final Object PLACEHOLDER = Boolean.TRUE;
	/**
	 * The user id and session list object map, and the object in the session list map is meaningless.
	 */
	private static ConcurrentHashMap<String, ConcurrentHashMap<HttpSession, Object>> sessionMap = new ConcurrentHashMap<>();

	/**
	 * WebSocket map, key is Socket session, value is Socket name.
	 */
	private static ConcurrentHashMap<Session, String> noLoginMap = new ConcurrentHashMap<Session, String>();

	/**
	 * Get the corresponding session map through the user id.
	 * @param userid User id.
	 * @return Http Session map or null if none was found.
	 */
	public static ConcurrentHashMap<HttpSession, Object> getSessions(String userid) {
		return sessionMap.get(userid);
	}

	/**
	 * Get all corresponding websocket sessions through the user id.
	 * @param userid User id.
	 * @param name WebSocket name.
	 * @return WWebsocket session list or null if none was found.
	 */
	public static ArrayList<Session> getWSSessions(String userid, String socketName) {
		var sessions = sessionMap.get(userid);
		if (sessions == null)
			return null;
		ConcurrentHashMap<Session, String> wsMap;
		Set<Entry<Session, String>> wsEs;
		var ks = sessions.keySet();
		var result = new ArrayList<Session>();
		Object value;

		for (var k : ks) {
			try {
				value = k.getAttribute("sys.listener");
			} catch (Throwable e) {
				continue;
			}
			if (value != null) {
				wsMap = ((SessionListener) value).getWSMap();
				if (wsMap != null) {
					wsEs = wsMap.entrySet();
					for (var wsE : wsEs) {
						if (wsE.getValue().equals(socketName))
							result.add(wsE.getKey());
					}
				}
			}
		}
		return result;
	}

	/**
	 * Add the specified session in the Map.
	 * @param userid User id.
	 * @param session Session to be added.
	 */
	public static void add(String userid, HttpSession session) {
		if (userid == null || session == null)
			return;
		sessionMap.computeIfAbsent(userid, k -> new ConcurrentHashMap<>()).put(session, PLACEHOLDER);
	}

	/**
	 * Remove the specified session from the Map.
	 * @param userid User id.
	 * @param session Session to be removed.
	 */
	public static void remove(String userid, HttpSession session) {
		if (userid == null || session == null)
			return;
		sessionMap.computeIfPresent(userid, (k, sessions) -> {
			sessions.remove(session);
			return sessions.isEmpty() ? null : sessions;
		});
	}

	/**
	 * Log out and remove all sessions with the specified user id in the Map.
	 * @param userid User id.
	 */
	public static void invalidate(String userid) {
		if (userid == null)
			return;
		var sessions = sessionMap.remove(userid);
		if (sessions == null)
			return;
		sessions.forEach((session, v) -> {
			try {
				session.invalidate();
			} catch (Throwable e) {
			}
		});
	}

	/**
	 * Get the WebSocket session map associate with the specific HTTP session. If the HTTP session
	 * has expired, returns null. If the HTTP session is null, returns noLoginMap.
	 * @param session Http session.
	 * @return WebSocket map or null.
	 */
	public static ConcurrentHashMap<Session, String> getWSMap(HttpSession session) {
		if (!WebUtil.isLogined(session))
			return noLoginMap;
		try {
			var listener = (SessionListener) session.getAttribute("sys.listener");
			if (listener == null)
				return null;
			else
				return listener.getWSMap();
		} catch (Throwable e) {
			return null;
		}
	}

	/**
	 * Add a WebSocket session with the specified name to the specified HTTP session. If the HTTP session
	 * has expired, this method has no effect.
	 * @param httpSession Http session.
	 * @param wsSession WebSocket session.
	 * @param wsName WebSocket name.
	 */
	public static void addWSSession(HttpSession httpSession, Session wsSession, String wsName) {
		var map = getWSMap(httpSession);
		if (map != null)
			map.put(wsSession, wsName);
	}

	/**
	 * Remove the WebSocket session with the specified name from the HTTP session. If the HTTP session
	 * has expired, this method has no effect.
	 * @param httpSession Http session.
	 * @param wsSession WebSocket session.
	 */
	public static void removeWSSession(HttpSession httpSession, Session wsSession) {
		var map = getWSMap(httpSession);
		if (map != null)
			map.remove(wsSession);
	}

	/**
	 * Get the user id and HTTP session map.
	 * @return The session map.
	 */
	public static ConcurrentHashMap<String, ConcurrentHashMap<HttpSession, Object>> getSessionMap() {
		return sessionMap;
	}

	/**
	 * Get no login WS map.
	 * @return The WS session map of no login sessions.
	 */
	public static ConcurrentHashMap<Session, String> getNoLoginMap() {
		return noLoginMap;
	}

	/**
	 * Get the user name from the specified user id that has already been logged in.
	 * @param userid The user id.
	 * @return The user name. Returns null if the specified user is not logged in.
	 */
	public static String getUsername(String userid) {
		var map = sessionMap.get(userid);
		if (map == null)
			return null;
		var ks = map.keySet();

		for (var k : ks) {
			return (String) k.getAttribute("sys.username");
		}
		return null;
	}
}