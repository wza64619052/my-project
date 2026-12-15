package com.wb.common;

import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import com.wb.graal.DebugFiles;
import com.wb.util.LogxUtil;
import com.wb.util.WebUtil;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionBindingListener;
import jakarta.websocket.CloseReason;
import jakarta.websocket.CloseReason.CloseCodes;
import jakarta.websocket.Session;

/**
 * Monitor the process of creating and destroying sessions, maintain a list of sessions and their
 * related members.
 */
public class SessionListener implements HttpSessionBindingListener, java.io.Serializable {
	/**
	 * Serial UID.
	 */
	private static final long serialVersionUID = 4050178079241074375L;
	/**
	 * WebSocket map, key is Socket session, value is Socket name.
	 */
	private transient ConcurrentHashMap<Session, String> wsMap;
	/**
	 * Current Ct.
	 * Not volatile because it's safely published before any request thread starts.
	 */
	public static int currentCt = -1;
	/**
	 * Session Ct.
	 */
	private static AtomicInteger sessionCt = new AtomicInteger(0);
	/**
	 * User id.
	 */
	private String userid;

	/**
	 * IP address.
	 */
	private String ip;

	/**
	 * Gets the WebSocket map associated with the current session.
	 * @return WebSocket map.
	 */
	public ConcurrentHashMap<Session, String> getWSMap() {
		return wsMap;
	}

	/**
	 * Clear the sessions with the specified name in the WebSocket map, and these sessions will be closed
	 * at the same time.
	 * @param name Session name.
	 */
	public void clearWsMap(String name) {
		Session session;
		var toRemove = new ArrayList<Session>();
		var es = wsMap.entrySet();

		for (var e : es) {
			if (name.equals(e.getValue())) {
				session = e.getKey();
				try {
					session.close();
				} catch (Throwable t) {
				}
				toRemove.add(session);
			}
		}
		for (var sess : toRemove) {
			wsMap.remove(sess);
		}
	}

	/**
	 * The method executed when the session is destroyed.
	 */
	public void valueUnbound(HttpSessionBindingEvent event) {
		if (userid == null) {
			sessionCt.decrementAndGet();
			return;
		}
		HttpSession session;

		sessionCt.decrementAndGet();
		session = event.getSession();
		Sessions.remove(userid, session);
		if (Config.debug)
			DebugFiles.closeContexts(userid);
		//Close all WebSocket sessions related to the HTTP sessions
		if (wsMap != null && !wsMap.isEmpty()) {
			var es = wsMap.entrySet();
			var reason = new CloseReason(CloseCodes.NORMAL_CLOSURE, "##401: HTTP Session closed.");
			for (var e : es) {
				try {
					e.getKey().close(reason);
				} catch (Throwable ex) {
					//Ignore
				}
			}
		}
		LogxUtil.logToDb(userid, ip, 0, "session", "logged out");
	}

	/**
	 * Execute this method when the session is created.
	 */
	public void valueBound(HttpSessionBindingEvent event) {
		HttpSession session;
		int ct;

		ct = sessionCt.incrementAndGet();
		session = event.getSession();
		if (currentCt != -1 && ct > currentCt) {
			sessionCt.decrementAndGet();
			session.invalidate();
		} else {
			userid = WebUtil.getUserid(session);
			ip = (String) session.getAttribute("sys.ip");
			wsMap = new ConcurrentHashMap<Session, String>();
			Sessions.add(userid, session);
			LogxUtil.logToDb(userid, ip, 0, "session", "logged in");
		}
	}
}
