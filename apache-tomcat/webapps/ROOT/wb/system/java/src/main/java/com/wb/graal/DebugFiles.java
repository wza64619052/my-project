package com.wb.graal;

import java.net.URI;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeoutException;

import org.graalvm.polyglot.Context;
import org.json.JSONObject;

import com.wb.common.Config;
import com.wb.tool.DataSource;
import com.wb.util.LogUtil;
import com.wb.util.SysUtil;
import com.wb.util.WSUtil;
import com.wb.websocket.Client;
import com.wb.websocket.DevTools;
import com.wb.websocket.Handler;

import jakarta.websocket.CloseReason;
import jakarta.websocket.CloseReason.CloseCodes;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.Session;

/**
 * Debugging file manager.
 */
public class DebugFiles {
	/** Debug files. Key is the user id, and value is the file map. The key of the file map is the
	 *  file name, and the value is DebugContext.
	 */
	private static final ConcurrentHashMap<String, ConcurrentHashMap<String, DebugContext>> filesMap = new ConcurrentHashMap<>();

	/**
	 * Add debugging files.
	 * @param userid User id.
	 * @param path The file relative path.
	 */
	public static void addDebugFile(String userid, String path) throws Exception {
		checkDebug();
		Connection conn = null;
		PreparedStatement st = null;
		DebugContext context;

		conn = DataSource.getConnection();
		try {
			st = conn.prepareStatement("insert into wb_debug_files values(?,?,?,?)");
			st.setString(1, SysUtil.getId());
			st.setString(2, userid);
			st.setString(3, path);
			st.setInt(4, 1);
			st.executeUpdate();
		} catch (Throwable e) {
			// If the insert is duplicated, the error is ignored.
			if (!SysUtil.hasError(e, "wb_debug_files_unq1"))
				throw e;
		} finally {
			SysUtil.close(st);
			SysUtil.close(conn);
		}
		var map = filesMap.computeIfAbsent(userid, k -> new ConcurrentHashMap<>());
		context = new DebugContext();
		context.status = 1;
		context.userid = userid;
		map.put(path, context);
		JSONObject debugInfo = new JSONObject();
		debugInfo.put("type", "addDebug");
		debugInfo.put("file", path);
		debugInfo.put("status", 1);
		WSUtil.send(userid, "$ide", debugInfo);
	}

	/**
	 * Closes all sessions started with the specified user id and session ID prefix.
	 * @param userid User id.
	 * @param sessionId Session id.
	 */
	public static void closeContexts(String userid) {
		var map = filesMap.get(userid);
		if (map == null)
			return;
		var es = map.entrySet();
		DebugContext ctx;

		for (var e : es) {
			ctx = e.getValue();
			userid = ctx.userid;
			if (userid != null && userid.equals(ctx.userid)) {
				try {
					terminate(ctx, false);
				} catch (Throwable ex) {
					LogUtil.except(ex);
				}
			}
		}
	}

	/**
	 * Remove the debug file.
	 * @param userid User id.
	 * @param path The file relative path.
	 */
	public static void removeDebugFile(String userid, String path) throws Exception {
		checkDebug();
		Connection conn = null;
		PreparedStatement st = null;
		DebugContext context = null;

		try {
			conn = DataSource.getConnection();
			st = conn.prepareStatement("delete from wb_debug_files where user_id=? and file_name=?");
			st.setString(1, userid);
			st.setString(2, path);
			st.executeUpdate();
		} finally {
			SysUtil.close(st);
			SysUtil.close(conn);
		}
		var map = filesMap.get(userid);
		if (map != null) {
			context = map.remove(path);
			if (context != null && map.isEmpty()) {
				filesMap.remove(userid);
			}
		}
		terminate(context, true);
		JSONObject debugInfo = new JSONObject();
		debugInfo.put("type", "removeDebug");
		debugInfo.put("file", path);
		WSUtil.send(userid, "$ide", debugInfo);
	}

	/**
	 * Sets the debug file state.
	 * @param userid User id.
	 * @param path The file relative path.
	 * @param status Status, 0 disabled, 1 enabled.
	 */
	public static void setDebugStatus(String userid, String path, int status) throws Exception {
		checkDebug();
		Connection conn = null;
		PreparedStatement st = null;
		DebugContext context = null;

		try {
			conn = DataSource.getConnection();
			st = conn.prepareStatement("update wb_debug_files set status=? where user_id=? and file_name=?");
			st.setInt(1, status);
			st.setString(2, userid);
			st.setString(3, path);
			st.executeUpdate();
		} finally {
			SysUtil.close(st);
			SysUtil.close(conn);
		}
		var map = filesMap.get(userid);
		if (map != null) {
			context = map.get(path);
			if (context != null) {
				context.status = status;
			}
		}
		if (status == 0)
			terminate(context, true);
		JSONObject debugInfo = new JSONObject();
		debugInfo.put("type", "setDebugStatus");
		debugInfo.put("file", path);
		debugInfo.put("status", status);
		WSUtil.send(userid, "$ide", debugInfo);
	}

	/**
	 * If current does not allow debugging, an exception is thrown.
	 */
	private static void checkDebug() {
		if (!Config.debug)
			throw new RuntimeException("Debug disabled, please check config item \"sys.debug\".");
	}

	/**
	 * Determines whether the specified file is in debug mode.
	 * @param userid User id.
	 * @param path The file relative path.
	 * @return true in debug mode, false in run mode.
	 */
	public static boolean inDebug(String userid, String path) {
		if (!Config.debug || userid == null || path == null)
			return false;
		var map = filesMap.get(userid);
		if (map == null)
			return false;
		return map.containsKey(path);
	}

	/**
	 * Gets whether the file under the specified user is debuggable.
	 * @param userid User id.
	 * @param path The file relative path.
	 * @return true is debuggable, false is not debuggable.
	 */
	public static boolean canDebug(String userid, String path) {
		if (!Config.debug || userid == null || path == null)
			return false;
		var map = filesMap.get(userid);
		if (map == null)
			return false;
		DebugContext context;
		context = map.get(path);
		return context != null && context.status == 1 && context.context == null;
	}

	/**
	 * Interrupts a debugging session for the specified user and file. If it cannot be interrupted,
	 * an exception is thrown.
	 * @param debugContext Debugging context.
	 * @param cancel Whether to terminate the execution.
	 */
	public static void terminate(DebugContext debugContext, boolean cancel) throws Exception {
		checkDebug();
		if (debugContext == null)
			return;
		var context = debugContext.context;
		if (context == null)
			return;
		String debugPath = debugContext.debugPath;
		var session = DevTools.getSession(debugPath);
		var reason = new CloseReason(CloseCodes.NORMAL_CLOSURE, "Debug terminated");

		if (session == null) {
			if (!cancel) {
				try {
					var client = new Client(new URI("ws://127.0.0.1:" + Config.debugPort + "/" + debugPath),
							Config.getInt("sys.ss.wsBufferSize"), new Handler() {
								@Override
								public void onOpen(Session session, EndpointConfig conf) throws Exception {
								}

								@Override
								public void onClose(Session session, CloseReason reason) throws Exception {
								}

								@Override
								public void onMessage(String message, Session session) throws Exception {
								}

								@Override
								public void onError(Session session, Throwable error) throws Exception {
								}
							});
					client.getSession().close(reason);
				} catch (Throwable e) {
					throw new RuntimeException("Debug session not found.");
				}
			}
		} else {
			//If there is a session directly interrupted
			session.close(reason);
		}
		if (cancel) {
			// Attempt 3 times
			for (var i = 0; i < 3; i++) {
				try {
					context.interrupt(Duration.ofMillis(200));
				} catch (TimeoutException e) {
				}
			}
		}
	}

	/**
	 * Interrupts a debugging session for the specified user and file. If it cannot be interrupted,
	 * an exception is thrown.
	 * @param userid User id.
	 * @param path The file relative path.
	 * @param cancel Whether to terminate the execution.
	 */
	public static void terminate(String userid, String path, boolean cancel) throws Exception {
		var map = filesMap.get(userid);
		if (map == null)
			return;
		var debugContext = map.get(path);
		if (debugContext != null)
			terminate(debugContext, cancel);
	}

	/**
	 * Sets whether files under the specified user are being debugged.
	 * @param userid User id.
	 * @param relPath The file relative path.
	 * @param debugPath The debugging path.
	 * @param context The debugging context or null.
	 */
	public static void setDebugging(String userid, String relPath, String debugPath, Context context) {
		checkDebug();
		var map = filesMap.get(userid);
		if (map != null) {
			var debugContext = map.get(relPath);
			if (debugContext != null) {
				debugContext.debugPath = debugPath;
				debugContext.context = context;
			}
		}
	}

	/**
	 * Gets the status of the debug file under the specified user id.
	 * @param userid User id.
	 * @param relPath The file relative path.
	 * @return The status.
	 */
	public static int getStatus(String userid, String relPath) {
		var map = filesMap.get(userid);
		if (map == null)
			return 0;
		else {
			var context = map.get(relPath);
			if (context == null)
				return 0;
			else
				return context.status;
		}
	}

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() throws Exception {
		if (!Config.debug)
			return;
		String userid, filename;
		int status;
		ConcurrentHashMap<String, DebugContext> map;
		DebugContext context;
		Connection conn = null;
		Statement st = null;
		ResultSet rs = null;

		filesMap.clear();
		try {
			conn = DataSource.getConnection();
			st = conn.createStatement();
			rs = st.executeQuery("select user_id,file_name,status from wb_debug_files");
			while (rs.next()) {
				userid = rs.getString(1);
				filename = rs.getString(2);
				status = rs.getInt(3);
				map = filesMap.get(userid);
				if (map == null) {
					map = new ConcurrentHashMap<>();
					filesMap.put(userid, map);
				}
				context = new DebugContext();
				context.status = status;
				context.userid = userid;
				map.put(filename, context);
			}
		} finally {
			SysUtil.close(rs);
			SysUtil.close(st);
			SysUtil.close(conn);
		}
	}

	/**
	 * Get the debugging map of the specified user id.
	 * @param userid User id.
	 * @return The debugging map or null.
	 */
	public static ConcurrentHashMap<String, DebugContext> getDebugFiles(String userid) throws Exception {
		checkDebug();
		return filesMap.get(userid);
	}
}
