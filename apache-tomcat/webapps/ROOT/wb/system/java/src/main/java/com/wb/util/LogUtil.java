package com.wb.util;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import com.wb.common.Config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * File based Log utils.
 */
public class LogUtil {
	/** Logger object. */
	public static Log logger = LogFactory.getLog(LogUtil.class);

	/**
	 * Log object as debug.
	 * @param object Object to be log.
	 */
	public static void debug(Object object) {
		if (Config.logEnabled)
			logger.debug(object);
	}

	/**
	 * Log object as information.
	 * @param object Object to be log.
	 */
	public static void info(Object object) {
		if (Config.logEnabled)
			logger.info(object);
	}

	/**
	 * Log object as warning.
	 * @param object Object to be log.
	 */
	public static void warn(Object object) {
		if (Config.logEnabled)
			logger.warn(object);
	}

	/**
	 * Log object as error.
	 * @param object Object to be log.
	 */
	public static void error(Object object) {
		if (Config.logEnabled)
			logger.error(object);
	}

	/**
	 * Log throwable object.
	 * @param object Object to be log.
	 */
	public static void except(Throwable throwable) {
		if (Config.logEnabled && logger.isErrorEnabled()) {
			logger.error(throwable == null ? "null" : SysUtil.getStackMessage(throwable));
		}
	}

	/**
	 * Log object as fatal.
	 * @param object Object to be log.
	 */
	public static void fatal(Object object) {
		if (Config.logEnabled)
			logger.fatal(object);
	}

	/**
	 * Log object as trace.
	 * @param object Object to be log.
	 */
	public static void trace(Object object) {
		if (Config.logEnabled)
			logger.trace(object);
	}

	/**
	 * Logs object as debug and outputs to the client console associated with the specified session or request.
	 * @param object Log object.
	 * @param sessionRequest Http session or Http request.
	 */
	public static void debug(Object object, Object sessionRequest) {
		log(object, 3, sessionRequest);
	}

	/**
	 * Logs object as information and outputs to the client console associated with the specified session or request.
	 * @param object Log object.
	 * @param sessionRequest Http session or Http request.
	 */
	public static void info(Object object, Object sessionRequest) {
		log(object, 0, sessionRequest);
	}

	/**
	 * Logs object as warning and outputs to the client console associated with the specified session or request.
	 * @param object Log object.
	 * @param sessionRequest Http session or Http request.
	 */
	public static void warn(Object object, Object sessionRequest) {
		log(object, 1, sessionRequest);
	}

	/**
	 * Logs object as error and outputs to the client console associated with the specified session or request.
	 * @param object Log object.
	 * @param sessionRequest Http session or Http request.
	 */
	public static void error(Object object, Object sessionRequest) {
		log(object, 2, sessionRequest);
	}

	/**
	 * Logs throwable object and outputs to the client console associated with the specified session or request.
	 * @param throwable Throwable object.
	 * @param sessionRequest Http session or Http request.
	 */
	public static void except(Throwable throwable, Object sessionRequest) {
		if (Config.logEnabled && logger.isErrorEnabled() || Config.consolePrint)
			log(throwable == null ? "null" : SysUtil.getStackMessage(throwable), 2, sessionRequest);
	}

	/**
	 * Logs object as fatal and outputs to the client console associated with the specified session or request.
	 * @param object Log object.
	 * @param sessionRequest Http session or Http request.
	 */
	public static void fatal(Object object, Object sessionRequest) {
		log(object, 4, sessionRequest);
	}

	/**
	 * Logs object as trace and outputs to the client console associated with the specified session or request.
	 * @param object Log object.
	 * @param sessionRequest Http session or Http request.
	 */
	public static void trace(Object object, Object sessionRequest) {
		log(object, 5, sessionRequest);
	}

	/**
	 * Logs object as the specified type and outputs to the client console associated with the specified
	 * session or request.
	 * @param object Log object.
	 * @param type Log type. 0: info, 1: warn, 2: error, 3: debug, 4: fatal, 5: trace
	 * @param sessionRequest Http session or Http request.
	 */
	private static void log(Object object, int type, Object sessionRequest) {
		if (Config.logEnabled) {
			switch (type) {
			case 0:
				logger.info(object);
				break;
			case 1:
				logger.warn(object);
				break;
			case 2:
				logger.error(object);
				break;
			case 3:
				logger.debug(object);
				break;
			case 4:
				logger.fatal(object);
				type = 2;
				break;
			case 5:
				logger.trace(object);
				type = 0;
				break;
			}
		}
		if (Config.consolePrint) {
			String value;
			HttpSession httpSession;

			value = "{\"type\":\"log\",\"style\":" + type + ",\"data\":"
					+ StringUtil.quote(object == null ? "null" : object.toString()) + "}";
			try {
				if (sessionRequest instanceof HttpSession)
					httpSession = (HttpSession) sessionRequest;
				else if (sessionRequest instanceof HttpServletRequest)
					httpSession = ((HttpServletRequest) sessionRequest).getSession(false);
				else
					httpSession = null;
				if (httpSession == null || !WebUtil.isLogined(httpSession))
					WSUtil.send(Config.anonymousUser, "$ide", value);
				else
					WSUtil.send(httpSession, "$ide", value);
			} catch (Throwable e) {
				System.err.println(SysUtil.getStackMessage(e));
			}
		}
	}
}
