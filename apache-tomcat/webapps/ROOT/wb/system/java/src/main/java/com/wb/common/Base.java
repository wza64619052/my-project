/*
 * Copyright (c) Geejing, All rights reserved.
 * https://www.geejing.com
 */
package com.wb.common;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.fileupload.FileItem;

import com.wb.graal.Executor;
import com.wb.tool.DataSource;
import com.wb.util.FileUtil;
import com.wb.util.JobUtil;
import com.wb.util.LogUtil;
import com.wb.util.StringUtil;
import com.wb.util.SysUtil;
import com.wb.util.WebUtil;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * WebBuilder basic filter that processes all requests and sends responses.
 */
@WebFilter(urlPatterns = "/*", asyncSupported = true, displayName = "Base", filterName = "Base")
public class Base implements Filter {
	/** Servlet Context. */
	public static ServletContext servletContext;
	/** The root path of the application directory. If a synchronization directory is specified,
	 *  this path is the synchronization directory path.
	 */
	public static File path;
	/** The root path text of the application directory. */
	public static String pathText;
	/** The actual path of the application directory. If no synchronization directory is
	 *  specified, the value is null.
	 */
	public static File realPath;
	/** The root path length of the application directory. */
	public static int pathLen;
	/** Root path of module file. */
	public static File modulePath;
	/** Module directory path text. */
	public static String modulePathText;
	/** The length of the module directory path. */
	public static int modulePathLen;
	/** The root path of the system file. */
	public static File systemPath;
	/** The startup time of the system. */
	public static Date startTime;
	/** Application directory root path. */
	public static String contextPath;
	/** Application directory root path length. */
	public static int contextPathLen;
	/** Provide a static shared ConcurrentHashMap, which can provide global sharing for any module. */
	public static final ConcurrentHashMap<String, Object> map = new ConcurrentHashMap<>();
	/** Whether initialization failed. */
	public static boolean initFailed;
	/** Is the trial version expired. */
	public static boolean expired;
	/** OS Charset. */
	public static String osCharset;
	/** Whether is shutting down. */
	public static boolean isShutdown;
	/** Blocked ips map. */
	private static HashSet<String> blockedIP;
	/** Passing headers. */
	private static ArrayList<String> headers;
	/** Initialize failed exception object. */
	private static Throwable initError;

	/**
	 * Filter method, processing all requests.
	 * @param request Request object.
	 * @param response Response object.
	 * @param chain Filter chain.
	 */
	public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
			throws IOException, ServletException {
		HttpServletRequest req = (HttpServletRequest) request;
		HttpServletResponse resp = (HttpServletResponse) response;
		String url, xwl;

		if (initFailed) {
			showError(req, resp);
			return;
		}
		if (blockedIP != null && blockedIP.contains(req.getRemoteAddr())
				&& (headers == null || checkHeaders(req))) {
			resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
			return;
		}
		url = req.getRequestURI().substring(contextPathLen);
		xwl = UrlBuffer.get(url);
		if (xwl == null) {
			// Access non xwl module
			String lowerUrl = url.toLowerCase();
			if (isForbidden(lowerUrl)) {
				// System protected directory access prohibited
				resp.sendError(HttpServletResponse.SC_FORBIDDEN, url);
			} else if (lowerUrl.startsWith("/wb/")) {
				// The resources in the wb directory are processed by WebBuilder
				if (!FileService.service(url, req, resp))
					chain.doFilter(req, resp);
			} else {
				// Others are handled by default
				chain.doFilter(req, resp);
			}
		} else {
			// Access xwl module
			List<FileItem> itemList = null;
			String header;

			try {
				req.setCharacterEncoding("utf-8");
				header = req.getHeader("Content-Type");
				if (header != null && header.contains("multipart/form-data"))
					itemList = WebUtil.setUploadFile(req);
				if (xwl.isEmpty()) {
					xwl = req.getParameter("xwl");
					if (xwl == null) {
						resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "xwl parameter cannot be empty");
						return;
					}
					if (xwl.startsWith("/"))
						xwl = xwl.substring(1);
					xwl += ".xwl";
				}
				Xwl.invoke(xwl, req, resp, null, null);
			} catch (Throwable e) {
				processException(e, req, resp);
			} finally {
				if (itemList != null)
					WebUtil.clearUploadFile(req, itemList);
			}
		}
	}

	/**
	 * The method executed during initialization.
	 * @param config Filter configuration object.
	 */
	public void init(FilterConfig config) throws ServletException {
		try {
			String dir;
			startTime = new Date();
			servletContext = config.getServletContext();
			contextPath = servletContext.getContextPath();
			contextPathLen = contextPath.length();
			dir = servletContext.getRealPath("/");
			if (dir == null || !new File(dir, "wb").exists()) {
				dir = StringUtil.select(servletContext.getInitParameter("wb.home"),
						System.getProperty("wb.home"), System.getenv("WB_HOME"));
				if (StringUtil.isEmpty(dir) || !new File(dir, "wb").exists()) {
					throw new ServletException((StringUtil.isEmpty(dir) ? ""
							: ("Path \"" + dir + "\" is invalid.\n"))
							+ "Failed to determine WebBuilder home directory for this application.\n"
							+ "Please configure one of the following:\n"
							+ "1, <context-param> 'wb.home' in WEB-INF/web.xml for multiple applications\n"
							+ "2, -Dwb.home JVM option for single application\n"
							+ "3, WB_HOME environment variable for single application");
				}
			}
			path = new File(dir);
			Config.load();
			dir = Config.getString("sys.file.syncPath");
			if (!dir.isEmpty()) {
				realPath = path;
				path = new File(dir);
				Config.file = new File(path, "wb/system/config.json");
				if (!path.exists())
					throw new FileNotFoundException("\"" + dir + "\" not found.");
			}
			pathText = FileUtil.getPath(path) + '/';
			pathLen = pathText.length();
			modulePath = new File(path, "wb/modules");
			modulePathText = FileUtil.getPath(Base.modulePath) + '/';
			modulePathLen = modulePathText.length();
			osCharset = System.getProperty("sun.jnu.encoding");
			systemPath = new File(path, "wb/system");
			SysUtil.reloadSystem(false);
			if (Config.getBool("sys.task.enabled"))
				JobUtil.startEngineSilent();
			runScript();
			reloadBlockedIPs();
		} catch (Throwable e) {
			initFailed = true;
			initError = e;
			LogUtil.except(e);
		}
	}

	/**
	 * Whether the path is forbidden.
	 * @param url The request lower url.
	 * @return true forbidden, false otherwise.
	 */
	private static boolean isForbidden(String url) {
		if (url.endsWith("/"))
			url = url.substring(0, url.length() - 1);
		else if (url.endsWith("/."))
			url = url.substring(0, url.length() - 2);
		return url.contains("./") || url.contains("%2e/") || url.contains("%2f") || url.contains("%5c")
				|| url.contains("\\") || url.contains("//")
				|| (url.startsWith("/wb/modules/")
						&& (url.endsWith(".xwl") || url.endsWith(".json") || url.endsWith(".mjs")))
				|| url.startsWith("/wb/ss/") || url.startsWith("/wb/system/");
	}

	/**
	 * Display error message when initialization error occurs.
	 */
	private void showError(HttpServletRequest request, HttpServletResponse response) throws IOException {
		if (expired) {
			response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
			response.getWriter()
					.println("Sorry, WebBuilder has expired or exceeded users count quota, "
							+ "please renew the license before continuing to use.\nServer Code: "
							+ Config.serverCode + "\nBuy WebBuilder: https://www.geejing.com/buy\n"
							+ "Contact us: contact@geejing.com\nThank you for your support.");
			response.flushBuffer();
		} else {
			if (WebUtil.fromAjax(request)) {
				response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
				response.getWriter().println(SysUtil.getErrorText(initError));
				response.flushBuffer();
				LogUtil.except(initError);
			} else {
				throw new RuntimeException(initError);
			}
		}
	}

	/**
	 * Initialize the script after startup, and if init.js exists, run it.
	 */
	private void runScript() throws Exception {
		File file = new File(Base.path, "wb/ss/init.js");

		if (file.exists())
			Executor.run(file);
	}

	/**
	 * Method to execute when the system stops.
	 */
	public void destroy() {
		isShutdown = true;
		// shutdown jobs
		try {
			JobUtil.shutdownEngine();
		} catch (Throwable e) {
		}
		try {
			SysUtil.shutdownScheduler();
		} catch (Throwable e) {
		}
		try {
			DataSource.closeAll();
		} catch (Throwable e) {
		}
		// shutdown derby
		if (Config.getBool("sys.db.closeDerby")) {
			// show thread local exception because derby use weak map, it's ok.
			try {
				DriverManager.getConnection("jdbc:derby:;shutdown=true");
			} catch (Throwable e) {
			}
		}
		// force shutdown
		if (Config.getBool("sys.app.forceShutdown")) {
			System.exit(0);
		}
	}

	/**
	 * Reload blocked ips.
	 */
	public static synchronized void reloadBlockedIPs() throws Exception {
		var file = new File(Base.path, Config.getString("sys.file.blockedIPs"));
		if (file.exists()) {
			blockedIP = new HashSet<>();
			try (BufferedReader reader = new BufferedReader(
					new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
				String line;
				while ((line = reader.readLine()) != null) {
					blockedIP.add(line);
				}
			}
			if (blockedIP.isEmpty())
				blockedIP = null;
		} else {
			blockedIP = null;
		}
		file = new File(Base.path, Config.getString("sys.file.allowedHeaders"));
		if (file.exists()) {
			headers = new ArrayList<>();
			try (BufferedReader reader = new BufferedReader(
					new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
				String line;
				while ((line = reader.readLine()) != null) {
					headers.add(line);
				}
			}
			if (headers.isEmpty())
				headers = null;
		} else {
			headers = null;
		}
	}

	/**
	 * Check whether headers not contains the specified keywords.
	 * @param request The request object.
	 * @return Whether user-agent not contains the specified keywords.
	 */
	private boolean checkHeaders(HttpServletRequest request) {
		String agent = request.getHeader("User-Agent");

		if (agent == null) {
			return true;
		}
		agent = agent.toLowerCase();
		for (String s : headers) {
			if (agent.contains(s))
				return false;
		}
		return true;
	}

	/**
	 * Handle exception information. When the client requests from Ajax, a 500 exception status code and
	 * concise error message will be sent, while others will send complete exception information.
	 * @param exception Exception object.
	 * @param request The request object.
	 * @param response The response object.
	 */
	private static void processException(Throwable exception, HttpServletRequest request,
			HttpServletResponse response) {
		String message = SysUtil.getStackMessage(exception);

		LogUtil.error(message, request.getSession(false));
		if (!response.isCommitted()) {
			try {
				response.reset();
				if (WebUtil.fromAjax(request)) {
					if (!Boolean.parseBoolean(request.getHeader("Showstack")))
						message = SysUtil.getErrorText(exception);
					response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
					WebUtil.send(response, message);
				} else {
					response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
							SysUtil.getErrorText(exception));
				}
			} catch (Throwable e) {
				response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
			}
		}
	}
}