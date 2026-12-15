package com.wb.util;

import java.sql.Connection;
import java.sql.PreparedStatement;

import com.wb.common.Base;
import com.wb.common.Config;
import com.wb.tool.DataSource;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Database based Log utils.
 */
public class LogxUtil {
	/**
	 * Log object as information.
	 * @param object Object to be log.
	 */
	public static void info(Object object) {
		log(object, 0, null, null, false);
	}

	/**
	 * Log object as warning.
	 * @param object Object to be log.
	 */
	public static void warn(Object object) {
		log(object, 1, null, null, false);
	}

	/**
	 * Log object as error.
	 * @param object Object to be log.
	 */
	public static void error(Object object) {
		log(object, 2, null, null, false);
	}

	/**
	 * Log throwable object.
	 * @param object Object to be log.
	 */
	public static void except(Throwable throwable) {
		if (Config.logEnabled)
			log(throwable == null ? "null" : SysUtil.getStackMessage(throwable), 2, null, null, false);
	}

	/**
	 * Log object as information.
	 * @param object Object to be log.
	 * @param type Log type.
	 */
	public static void info(Object object, String type) {
		log(object, 0, type, null, false);
	}

	/**
	 * Log object as warning.
	 * @param object Object to be log.
	 * @param type Log type.
	 */
	public static void warn(Object object, String type) {
		log(object, 1, type, null, false);
	}

	/**
	 * Log object as error.
	 * @param object Object to be log.
	 * @param type Log type.
	 */
	public static void error(Object object, String type) {
		log(object, 2, type, null, false);
	}

	/**
	 * Log throwable object.
	 * @param object Object to be log.
	 * @param type Log type.
	 */
	public static void except(Throwable throwable, String type) {
		if (Config.logEnabled)
			log(throwable == null ? "null" : SysUtil.getStackMessage(throwable), 2, type, null, false);
	}

	/**
	 * Logs object as information and outputs to the client console associated with the specified session.
	 * @param object Log object.
	 * @param type Log type.
	 * @param sessionRequest Http servlet session or request.
	 */
	public static void info(Object object, String type, Object sessionRequest) {
		log(object, 0, type, sessionRequest, true);
	}

	/**
	 * Logs object as warning and outputs to the client console associated with the specified session.
	 * @param object Log object.
	 * @param type Log type.
	 * @param sessionRequest Http servlet session or request.
	 */
	public static void warn(Object object, String type, Object sessionRequest) {
		log(object, 1, type, sessionRequest, true);
	}

	/**
	 * Logs object as error and outputs to the client console associated with the specified session.
	 * @param object Log object.
	 * @param type Log type.
	 * @param sessionRequest Http servlet session or request.
	 */
	public static void error(Object object, String type, Object sessionRequest) {
		log(object, 2, type, sessionRequest, true);
	}

	/**
	 * Logs throwable object and outputs to the client console associated with the specified session.
	 * @param throwable Throwable object.
	 * @param type Log type.
	 * @param sessionRequest Http servlet session or request.
	 */
	public static void except(Throwable throwable, String type, Object sessionRequest) {
		if (Config.logEnabled || Config.consolePrint)
			log(throwable == null ? "null" : SysUtil.getStackMessage(throwable), 2, type, sessionRequest,
					true);
	}

	/**
	 * Logs object as the specified type and outputs to the client console associated with the specified session.
	 * @param object Log object.
	 * @param level Log level. 0: info, 1: warn, 2: error
	 * @param type Log type.
	 * @param sessionRequest Http servlet session or request.
	 * @param consolePrint Whether print to console.
	 */
	public static void log(Object object, int level, String type, Object sessionRequest,
			boolean consolePrint) {
		if ((!Config.logEnabled || Config.logLevel > level) && (!Config.consolePrint || !consolePrint))
			return;
		String msg;
		HttpSession session;
		HttpServletRequest request = null;

		msg = object == null ? "null" : object.toString();
		if (sessionRequest == null) {
			session = null;
		} else if (sessionRequest instanceof HttpServletRequest) {
			request = (HttpServletRequest) sessionRequest;
			session = request.getSession(false);
		} else {
			session = (HttpSession) sessionRequest;
		}
		if (Config.logEnabled && Config.logLevel <= level) {
			String ip, userId;

			if (request == null) {
				ip = null;
			} else {
				ip = request.getRemoteAddr();
			}
			if (session == null)
				userId = null;
			else
				userId = (String) session.getAttribute("sys.userid");
			logToDb(userId, ip, level, type, msg);
		}
		if (consolePrint && Config.consolePrint) {
			String value;

			value = "{\"type\":\"log\",\"style\":" + level + ",\"data\":" + StringUtil.quote(msg) + "}";
			try {
				if (!WebUtil.isLogined(session))
					WSUtil.send(Config.anonymousUser, "$ide", value);
				else
					WSUtil.send(session, "$ide", value);
			} catch (Throwable e) {
				System.err.println(SysUtil.getStackMessage(e));
			}
		}
	}

	/**
	 * Log msg to the database.
	 * @param userId User id.
	 * @param ip IP address.
	 * @param level Log level.
	 * @param type Log type.
	 * @param msg Log msg.
	 */
	public static void logToDb(String userId, String ip, int level, String type, String msg) {
		if (!Config.logEnabled || Config.logLevel > level)
			return;
		Connection conn = null;
		PreparedStatement st = null;
		var now = DateUtil.now();

		try {
			conn = DataSource.getConnection();
			st = conn.prepareStatement("insert into wb_log values(?,?,?,?,?,?,?)");
			st.setString(1, SysUtil.getId());
			st.setTimestamp(2, now);
			st.setString(3, StringUtil.select(userId, "admin"));
			st.setString(4, StringUtil.select(ip, "127.0.0.1"));
			st.setInt(5, level);
			if (type == null)
				type = "system";
			else
				type = StringUtil.ellipsis(type, 100);
			st.setString(6, type);
			st.setString(7, StringUtil.ellipsis(msg, 250));
			st.executeUpdate();
		} catch (Throwable e) {
			if (Config.consolePrint && !Base.isShutdown)
				System.err.println(SysUtil.getStackMessage(e));
		} finally {
			SysUtil.close(st);
			SysUtil.close(conn);
		}
	}
}
