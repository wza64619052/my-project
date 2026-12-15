package com.wb.graal;

import java.io.File;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Source;
import org.graalvm.polyglot.Value;

import com.wb.common.Config;
import com.wb.common.Sessions;
import com.wb.tool.ModuleRuntime;
import com.wb.tool.VirtualRequest;
import com.wb.tool.VirtualResponse;
import com.wb.util.FileUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * JavaScript executor, which supports multi-thread concurrent.
 */
public class Executor {
	/**
	 * Module runtime data map.
	 */
	public static final ConcurrentHashMap<String, ModuleRuntime> dataMap = new ConcurrentHashMap<>();

	/**
	 * Debug module files in the context of the servlet. Debugging will be done in a separate Context,
	 * and the Context will be closed and resources will be released after completion.
	 * 
	 * @param script Module script.
	 * @param relPath Module file relative path.
	 * @param request Request object.
	 * @param response Response object.
	 * @param paramNames Parameter names.
	 * @param paramValues Parameter values
	 * @param userid User id of debugging.
	 * @return The result string value returned by script.
	 */
	public static String debug(String script, String relPath, HttpServletRequest request,
			HttpServletResponse response, String[] paramNames, Object[] paramValues, String userid)
			throws Exception {
		Value globals = null, val, clearFn = null;
		String addDebugger, result;
		Context context = ContextPool.getDebugging(relPath, userid);
		boolean hasExcept = true;

		try {
			globals = context.getBindings("js").getMember("Globals");
			clearFn = globals.getMember("clear");
			globals.putMember("debug", true);
			globals.getMember("init").executeVoid("wb/modules/" + FileUtil.getDirectory(relPath), request,
					response, paramNames, paramValues);
			addDebugger = Config.getString("sys.ss.addDebugger");
			if (addDebugger.equals("auto") && !Pattern.matches("[\\s\\S]*\\bdebugger;[\\s\\S]*", script)
					|| addDebugger.equals("true"))
				script = getDebugScript(script);
			//The SourceBuffer.get method makes registering the source code to view source
			SourceBuffer.get(relPath, script.toString());
			val = context.eval(Source.newBuilder("js", script, SourceBuffer.sourceDomain + relPath)
					.cached(false).build()).execute();
			if (val.isNull())
				result = null;
			else
				result = val.toString();
			hasExcept = false;
		} finally {
			if (clearFn != null) {
				do {
					// An interruption may cause the getMember method to be exceptional, and it will take
					// multiple attempts to get it
					try {
						clearFn.executeVoid(hasExcept);
						break;
					} catch (Throwable e) {
						try {
							Thread.sleep(10);
						} catch (Throwable ex) {
						}
					}
				} while (true);
			}
			ContextPool.closeDebugging(Sessions.getWSSessions(userid, "$ide"), userid, relPath, context);
		}
		return result;
	}

	/**
	 * Run the module file in the context of the servlet. The script will run within a shared Context.
	 * 
	 * @param returnValue Whether return value.
	 * @param object Script source of file path.
	 * @param relPath Module file relative path.
	 * @param request Request object.
	 * @param response Response object.
	 * @param paramNames Parameter names.
	 * @param paramValues Parameter values
	 * @return The result string value returned by script.
	 */
	private static String doRun(boolean returnValue, Object object, String relPath,
			HttpServletRequest request, HttpServletResponse response, String[] paramNames,
			Object[] paramValues) throws Exception {
		Value fn, globals = null, val;
		ContextWrapper contextWrapper;
		boolean hasExcept = true;
		String result = null;
		ModuleRuntime runtimeData;
		long startTime = System.currentTimeMillis();

		runtimeData = dataMap.computeIfAbsent(relPath, k -> new ModuleRuntime());
		runtimeData.lastAccess = startTime;
		runtimeData.times.incrementAndGet();
		contextWrapper = ContextPool.getAndEnter();
		try {
			globals = contextWrapper.globals;
			contextWrapper.init.executeVoid("wb/modules/" + FileUtil.getDirectory(relPath), request, response,
					paramNames, paramValues);
			fn = globals.getMember(relPath);
			if (fn == null) {
				Source source;

				if (object instanceof Source)
					source = (Source) object;
				else {
					source = SourceBuffer.get(relPath, object.toString());
				}
				fn = contextWrapper.context.eval(source);
				globals.putMember(relPath, fn);
			}
			if (returnValue) {
				val = fn.execute();
				if (val.isNull())
					result = null;
				else
					result = val.toString();
			} else
				fn.executeVoid();
			hasExcept = false;
		} finally {
			try {
				contextWrapper.clear.executeVoid(hasExcept);
			} finally {
				ContextPool.leaveAndClose(contextWrapper);
			}
			runtimeData.duration.addAndGet(System.currentTimeMillis() - startTime);
		}
		return result;
	}

	/**
	 * Run the module file in the context of the servlet.
	 * Details see {@link #doRun(boolean, Object, String, HttpServletRequest, HttpServletResponse, String[], Object[])}.
	 */
	public static void run(Object object, String relPath, HttpServletRequest request,
			HttpServletResponse response, String[] paramNames, Object[] paramValues) throws Exception {
		doRun(false, object, relPath, request, response, paramNames, paramValues);
	}

	/**
	 * Run the module file in the context of the servlet and return value.
	 * Details see {@link #doRun(boolean, Object, String, HttpServletRequest, HttpServletResponse, String[], Object[])}.
	 */
	public static String runValue(Object object, String relPath, HttpServletRequest request,
			HttpServletResponse response, String[] paramNames, Object[] paramValues) throws Exception {
		return doRun(true, object, relPath, request, response, paramNames, paramValues);
	}

	/**
	 * Runs any script with the specified content. The script will be encapsulated to run inside a function.
	 * @param script Script text.
	 * @param paramNames Parameter names.
	 * @param paramValues Parameter values
	 * @return The string result returned by the script.
	 */
	public static String run(String script, String[] paramNames, Object[] paramValues) throws Exception {
		Value val;
		ContextWrapper contextWrapper;
		boolean hasExcept = true;
		String result;

		contextWrapper = ContextPool.getAndEnter();
		try {
			contextWrapper.init.executeVoid("wb", new VirtualRequest(), new VirtualResponse(), paramNames,
					paramValues);
			val = contextWrapper.context.eval("js", SourceBuffer.createFunction(script)).execute();
			if (val.isNull())
				result = null;
			else
				result = val.toString();
			hasExcept = false;
		} finally {
			try {
				contextWrapper.clear.executeVoid(hasExcept);
			} finally {
				ContextPool.leaveAndClose(contextWrapper);
			}
		}
		return result;
	}

	/**
	 * Runs any script with the specified content. The script will be encapsulated to run inside a function.
	 * @param script Script text.
	 * @return The string result returned by the script.
	 */
	public static String run(String script) throws Exception {
		return run(script, null, null);
	}

	/**
	 * Runs script of the specified file. The script will be encapsulated to run inside a function.
	 * @param file The script file.
	 * @return The string result returned by the script.
	 */
	public static String run(File file) throws Exception {
		return run(FileUtil.readString(file), null, null);
	}

	/**
	 * Execute a static JS function with arguments. When calling this method frequently, please use
	 * {@link com.wb.graal.JSFunc} class.
	 * 
	 * <p>Examples:
	 * <blockquote><pre>
	 * Executor.execute("Wb.loadCall", "wb/ss/myModule.mjs", "myExportFunc", "param1", "param2");
	 * </pre></blockquote>
	 * 
	 * @param functionName Static function name.
	 * @param arguments The function arguments.
	 * @return The string value returned by the function.
	 */
	public static String execute(String functionName, Object... arguments) throws Exception {
		try (var fn = new JSFunc(functionName)) {
			return fn.execute(arguments);
		}
	}

	/**
	 * Obtain the debugging script and insert the 'debugger' keyword at the beginning of the script.
	 * @param script The debug script.
	 * @return Debugging script after adding the 'debugger' keyword.
	 */
	private static String getDebugScript(String script) {
		int pos = script.indexOf('{') + 1;
		return script.substring(0, pos) + "debugger; " + script.substring(pos);
	}
}