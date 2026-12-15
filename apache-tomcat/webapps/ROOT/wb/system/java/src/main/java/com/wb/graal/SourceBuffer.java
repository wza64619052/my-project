package com.wb.graal;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.concurrent.ConcurrentHashMap;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Source;
import org.graalvm.polyglot.Value;

import com.wb.common.Base;
import com.wb.common.Config;
import com.wb.common.FileService;
import com.wb.common.ModuleData;
import com.wb.common.Xwl;
import com.wb.util.FileUtil;
import com.wb.util.LogUtil;

/**
 * JavaScript source buffer.
 */
public class SourceBuffer {
	/**
	 * Source cached map, key is relative path, value is source.
	 */
	private static final ConcurrentHashMap<String, Source> sourceMap = new ConcurrentHashMap<>();

	/**
	 * A list of all source paths that need to be preloaded.
	 */
	private static String[] preloadSources;

	/**
	 * The serverScript of all wb modules is combined into the source code.
	 */
	private static Source allModules;

	/**
	 * The source domain name.
	 */
	public static final String sourceDomain = "https://WebBuilder/";

	/**
	 * Gets the source code of the specified path. If the file does not exist, an exception is thrown.
	 * @param relPath Source relative path.
	 * @return The source.
	 */
	public static Source get(String relPath) throws Exception {
		var source = sourceMap.get(relPath);
		if (source == null) {
			String script = FileService.getFileText(relPath);
			if (script == null)
				throw new FileNotFoundException("File \"" + relPath + "\" not found.");
			source = Source.newBuilder("js", script, SourceBuffer.sourceDomain + toRelPath(relPath)).build();
			sourceMap.put(relPath, source);
		}
		return source;
	}

	/**
	 * Gets the source code for the specified path and script content. The source code will be
	 * encapsulated into a function. If the source code has been cached, the source code is 
	 * returned directly. If the file does not exist, an exception is thrown.
	 * @param relPath Source relative path.
	 * @param script Source script.
	 * @return The source.
	 */
	public static Source get(String relPath, String script) throws Exception {
		var source = sourceMap.get(relPath);
		if (source == null) {
			source = Source
					.newBuilder("js", createFunction(script), SourceBuffer.sourceDomain + toRelPath(relPath))
					.build();
			sourceMap.put(relPath, source);
		}
		return source;
	}

	/**
	 * Deletes the source code of the file in the specified path. If the file does not exist,
	 * the method has no effect.
	 * @param relPath Source relative path.
	 */
	public static void remove(String relPath) throws Exception {
		sourceMap.remove(relPath);
	}

	/**
	 * Loads all necessary source code in the specified session object. Static main methods in the
	 * source code are not executed.
	 * @param context The context to execute.
	 * @param preloadModules When modules are allowed to be preloaded, whether to load server-side
	 * scripts for all modules.
	 */
	public static void loadSource(Context context, boolean preloadModules) throws Exception {
		int i, j = preloadSources.length;
		Value globals = null;
		Value result;
		String path;

		for (i = 0; i < j; i++) {
			path = preloadSources[i];
			try {
				result = context.eval(get(path));
			} catch (Throwable e) {
				if (i < 2)
					throw e; // load wb.js wb-server.js error
				result = null;
				if (!ContextPool.hideExcept)
					LogUtil.except(e);
			}
			if (path.endsWith(".mjs")) {
				if (result != null && result.hasMember("default"))
					result = result.getMember("default");
			} else
				result = null;
			if (i == 0) {
				//Globals adds variables in the wb.js after it is loaded
				globals = context.getBindings("js").getMember("Globals");
				globals.putMember("context", context);
			}
			globals.putMember(path, result);
		}
		if (preloadModules && Config.preloadModules) {
			try {
				context.eval(allModules);
			} catch (Throwable e) {
				if (!ContextPool.hideExcept)
					LogUtil.except(e);
			}
		}
	}

	/**
	 * Encapsulate the script and parameters into a function.
	 * @param script The script to encapsulate.
	 * @return The function script.
	 */
	public static String createFunction(String script) {
		StringBuilder buf = new StringBuilder();
		buf.append("() => {");
		buf.append(script);
		buf.append("\n}");
		return buf.toString();
	}

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() throws Exception {
		var ja = Config.getArray("sys.ss.files");
		int i, j = ja.length();

		sourceMap.clear();
		preloadSources = new String[j + 2];
		preloadSources[0] = "wb/js/wb.js";
		preloadSources[1] = "wb/ss/wb-server.js";
		for (i = 0; i < j; i++) {
			preloadSources[i + 2] = ja.getString(i);
		}
		if (Config.preloadModules)
			allModules = Source
					.newBuilder("js", createMergedSource(), SourceBuffer.sourceDomain + "all-modules.js")
					.build();
	}

	/**
	 * Create ServerScript merged scripts for all modules.
	 * @return Merged script.
	 */
	private static CharSequence createMergedSource() throws Exception {
		StringBuilder script = new StringBuilder();
		mergeModuleSource(Base.modulePath, script);
		return script;
	}

	/**
	 * If the path is under the module directory, the relative path under the module directory is returned.
	 * @param path Relative app directory path.
	 * @return Relative module directory path.
	 */
	private static String toRelPath(String path) {
		if (path.startsWith("wb/modules/"))
			return path.substring(11);
		else
			return path;
	}

	/**
	 * Gets all modules ServerScript in the specified directory and adds them to script.
	 * @param modulePath Module path.
	 * @param script The buffer to put script.
	 */
	private static void mergeModuleSource(File modulePath, StringBuilder script) throws Exception {
		File files[] = modulePath.listFiles();
		String relPath;
		ModuleData module;

		for (var file : files) {
			if (file.isDirectory()) {
				mergeModuleSource(file, script);
			} else {
				relPath = FileUtil.getPath(file).substring(Base.modulePathLen);
				if (relPath.endsWith(".xwl") && !relPath.endsWith(".min.xwl")) {
					module = Xwl.get(relPath);
					if (module != null && module.serverSource != null) {
						if (script.length() > 0)
							script.append('\n');
						script.append("Globals[\"");
						script.append(relPath);
						script.append("\"] = ");
						script.append(module.getServerScript());
					}
				}
			}
		}
	}
}