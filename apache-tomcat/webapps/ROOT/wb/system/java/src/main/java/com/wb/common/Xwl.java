package com.wb.common;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.concurrent.ConcurrentHashMap;

import com.wb.graal.ContextPool;
import com.wb.graal.DebugFiles;
import com.wb.graal.Executor;
import com.wb.util.DateUtil;
import com.wb.util.FileUtil;
import com.wb.util.StringUtil;
import com.wb.util.SysUtil;
import com.wb.util.WebUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * XWL module cache and execute manager.
 */
public class Xwl {
	/** The cached map. Key is the file name, and value is the module. */
	private static final ConcurrentHashMap<String, ModuleData> buffer = new ConcurrentHashMap<>();
	/**
	 * Place holder value.
	 */
	private static final Boolean PLACEHOLDER = Boolean.TRUE;
	/** Debug path map. */
	private static final ConcurrentHashMap<String, Boolean> debugPathMap = new ConcurrentHashMap<>();

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() throws Exception {
		buffer.clear();
		debugPathMap.clear();
	}

	/**
	 * Execute module files. When the module has a server-side script, execute the script first; If there
	 * is a server method, execute then server method; If there is a client script, it will output the client
	 * script to the response. When the request from Ajax, the default module returns a closure, which can be
	 * forced to specify the return format by specifying the request header "CloseScript".
	 * @param module The module data.
	 * @param request The request.
	 * @param response The response.
	 * @param paramNames Parameter names, null for none.
	 * @param paramValues Parameter values, null for none.
	 */
	public static void execute(ModuleData module, HttpServletRequest request, HttpServletResponse response,
			String[] paramNames, Object[] paramValues) throws Throwable {
		if (module.serverSource != null)
			executeScript(module, request, response, paramNames, paramValues);
		if (module.serverMethod != null)
			SysUtil.executeMethod(module.serverMethod, request, response, paramNames, paramValues);
		if (!response.isCommitted() && module.hasClientScript) {
			String closurescript;
			boolean isClosure;

			if (module.hasXwl)
				module.loadXwl(request, response, paramNames, paramValues);
			if (module.hasStateData)
				module.loadStateData(request);
			if (module.hasModuleBind)
				module.loadModuleBind(request);
			closurescript = request.getHeader("Closurescript");
			if (closurescript == null)
				isClosure = WebUtil.fromAjax(request);
			else
				isClosure = Boolean.parseBoolean(closurescript);
			if (isClosure) {
				if (module.hasParam)
					WebUtil.send(response, WebUtil.replaceParams(module.getClosureScript(), request));
				else {
					if (Config.xwlEtag) {
						var fileEtag = module.lastModified;
						if (fileEtag.equals(request.getHeader("If-None-Match"))) {
							response.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
							return;
						} else {
							response.setHeader("Etag", fileEtag);
						}
					}
					WebUtil.send(response, module.getClosureScript());
				}
			} else {
				String html = getHTML(module, request);
				if (module.hasParam)
					WebUtil.send(response, WebUtil.replaceParams(html, request));
				else
					WebUtil.send(response, html);
			}
		}
	}

	/**
	 * Obtain the full HTML script for the module.
	 * @param module The module data.
	 * @param request The request.
	 * @return Full HTML.
	 */
	public static String getHTML(ModuleData module, HttpServletRequest request) {
		String lang, theme, fontSize, moduleLang = module.language;
		HttpSession session = request.getSession(false);

		if (session == null) {
			if (moduleLang == null)
				lang = Str.getLanguage(request);
			else
				lang = moduleLang;
			theme = Config.getString("sys.theme");
			fontSize = null;
		} else {
			if (moduleLang == null) {
				lang = (String) session.getAttribute("sys.lang");
				if (StringUtil.isEmpty(lang))
					lang = Str.getLanguage(request);
				else
					lang = Str.optLanguage(lang);
			} else
				lang = moduleLang;
			theme = (String) session.getAttribute("sys.theme");
			if (StringUtil.isEmpty(theme))
				theme = Config.getString("sys.theme");
			fontSize = (String) session.getAttribute("sys.fontSize");
		}
		return module.getHtml(lang, theme, DateUtil.timeZone, fontSize);
	}

	/**
	 * Execute the module server-side script.
	 * @param module The module data.
	 * @param request The request.
	 * @param response The response.
	 * @param paramNames Parameter names, null for none.
	 * @param paramValues Parameter values, null for none.
	 */
	public static void executeScript(ModuleData module, HttpServletRequest request,
			HttpServletResponse response, String[] paramNames, Object[] paramValues) throws Exception {
		String path = module.path;
		boolean debugged = false;

		if (Config.debug) {
			String userid = WebUtil.getUserid(request);
			if (userid == null)
				userid = Config.anonymousUser;
			String debugPath = ContextPool.getDebugUrl(userid, path);
			boolean allowDebug;

			allowDebug = debugPathMap.putIfAbsent(debugPath, PLACEHOLDER) == null;
			try {
				if (allowDebug) {
					if (DebugFiles.canDebug(userid, path) && request.getParameter("_noDebug") == null) {
						Executor.debug(module.getServerScript(), path, request, response, paramNames,
								paramValues, userid);
						debugged = true;
					}
				}
			} finally {
				if (allowDebug)
					debugPathMap.remove(debugPath);
			}
		}
		if (!debugged)
			Executor.run(module.serverSource, path, request, response, paramNames, paramValues);
	}

	/**
	 * Execute the module at the specified path.
	 * Details see {@link #execute(ModuleData, HttpServletRequest, HttpServletResponse, String[], Object[])}.
	 */
	public static void execute(String path, HttpServletRequest request, HttpServletResponse response,
			String[] paramNames, Object[] paramValues) throws Throwable {
		ModuleData module;

		module = get(getXwlPath(path));
		if (module == null)
			throw new FileNotFoundException("\"" + path + "\" not found.");
		execute(module, request, response, paramNames, paramValues);
	}

	/**
	 * Invoke the module at the specified path.
	 * The difference with {@link #execute(String, HttpServletRequest, HttpServletResponse, String[], Object[])}
	 * is: This method first checks whether the file exists, and if it does not, sends 404 to the response;
	 * Then check if the module needs to be logged in, and if it needs to be logged in and not logged in
	 * will return to the login page; Check if the current user has access to the module, and if 403 is not
	 * sent to the response; Check if it is in file upload mode,If so, set the file upload content as a parameter;
	 * Finally, execute the module and return to the page. If an exception occurs during the running process,
	 * the exception will not be thrown. Exception information will write to the response object.
	 */
	public static void invoke(String path, HttpServletRequest request, HttpServletResponse response,
			String[] paramNames, Object[] paramValues) throws Throwable {
		ModuleData module;

		if (path.contains("./"))
			path = FileUtil.normalize(path);
		path = getXwlPath(path);
		module = get(path);
		if (module == null) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND, path);
			return;
		}
		if (module.loginRequired) {
			HttpSession session = request.getSession(false);

			if (!WebUtil.isLogined(session)) {
				response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
				if (WebUtil.fromAjax(request))
					WebUtil.send(response, "$$login");
				else
					execute(Config.getString("sys.session.loginPage"), request, response, paramNames,
							paramValues);
				return;
			}
			if (!Perm.permit(path, request.getSession(false))) {
				if (WebUtil.fromAjax(request)) {
					response.setStatus(HttpServletResponse.SC_FORBIDDEN);
					WebUtil.send(response,
							Str.format(request, "notHavePerm", path.substring(0, path.length() - 4)));
				} else {
					response.sendError(HttpServletResponse.SC_FORBIDDEN, path);
				}
				return;
			}
		}
		execute(module, request, response, paramNames, paramValues);
	}

	/**
	 * Get the actual file relative path based on the path or shortcut of the module file.
	 * @param path The path or shortcut of the module file.
	 * @return The module file relative path.
	 */
	public static String getXwlPath(String path) {
		if (path.endsWith(".xwl"))
			return path;
		else
			return UrlBuffer.get("/" + path);
	}

	/**
	 * Get module data from the specified path module file cache. If the cache data does not exist,
	 * a new cache will be added.
	 * @param path Module relative path.
	 * @return The module data or null if none was found.
	 */
	public static ModuleData get(String path) throws Exception {
		if (path == null)
			throw new RuntimeException("Module path is null.");
		if (path.startsWith("/"))
			path = path.substring(1);
		if (path.contains("//") || path.contains("\\"))
			throw new RuntimeException("Illegal path \"" + path + "\".");
		var data = buffer.get(path);

		if (data == null) {
			File file = new File(Base.modulePath, path);
			if (Config.useMinFile) {
				File minFile = new File(Base.modulePath, path.substring(0, path.length() - 4) + ".min.xwl");
				if (minFile.lastModified() >= file.lastModified())
					file = minFile;
			}
			if (!file.exists())
				return null;
			ModuleData newData = new ModuleData(FileUtil.readString(file), path, file.lastModified());
			data = buffer.putIfAbsent(path, newData);
			if (data == null) {
				data = newData;
			}
		}
		return data;
	}

	/**
	 * Delete module data from the cache. If the file does not exist, this method has no effect.
	 * @param path Module relative path.
	 */
	public static void remove(String path) {
		buffer.remove(path);
	}
}