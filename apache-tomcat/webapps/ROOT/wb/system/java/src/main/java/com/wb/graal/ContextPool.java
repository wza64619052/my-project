package com.wb.graal;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Context.Builder;
import org.graalvm.polyglot.Engine;
import org.graalvm.polyglot.Value;
import org.json.JSONObject;

import com.wb.common.Base;
import com.wb.common.Config;
import com.wb.common.Sessions;
import com.wb.common.Xwl;
import com.wb.util.WSUtil;

import jakarta.websocket.Session;

/**
 * Context cache pool, used to cache Context. By implementing the reuse of Context through this class,
 * system performance can be improved.
 */
public class ContextPool {
	/**
	 * JS Execution Engine.
	 */
	private static Engine engine;

	/**
	 * The updated files HashMap. key is Context, value is file map(Boolean value is meaningless).
	 */
	private static final ConcurrentHashMap<Context, ConcurrentHashMap<String, Boolean>> pendingFiles = new ConcurrentHashMap<>();

	/**
	 * Available contexts list.
	 */
	private static ContextWrapper[] contexts;

	/**
	 * Current context pointer.
	 */
	private static int contextPointer;

	/**
	 * Synchronous lock.
	 */
	private static Object lock = new Object();

	/**
	 * Whether to hide exceptions during loading.
	 */
	public static boolean hideExcept;

	/**
	 * Retrieves a ContextWrapper from the pool and automatically enters the context.
	 * This method ensures that enter() is always called after successfully obtaining a valid context.
	 * If entering the context fails, the context will be properly closed to prevent resource leaks.
	 *
	 * @return A ready-to-use ContextWrapper that has been entered
	 * @throws Exception If obtaining or entering the context fails
	 */
	public static ContextWrapper getAndEnter() throws Exception {
		ContextWrapper wrapper = get();
		try {
			wrapper.context.enter();
			return wrapper;
		} catch (Throwable t) {
			close(wrapper);
			throw t;
		}
	}

	/**
	 * Leaves the context and closes the wrapper to return it to the pool.
	 * This method guarantees that leave() is always executed before closing the wrapper,
	 * ensuring the context is properly released for use by other threads.
	 *
	 * @param wrapper The ContextWrapper to be left and returned to the pool
	 */
	public static void leaveAndClose(ContextWrapper wrapper) {
		try {
			wrapper.context.leave();
		} finally {
			close(wrapper);
		}
	}

	/**
	 * Get idle contexts in the pool, and if there are no extra contexts in the pool, create a new context.
	 * After using the context, the {@link #close(ContextData)} method must be called to return the context
	 * to the pool.
	 * @return The idle context.
	 */
	public static ContextWrapper get() throws Exception {
		ContextWrapper contextWrapper = null;

		synchronized (lock) {
			if (contextPointer > -1) {
				contextWrapper = contexts[contextPointer];
				contexts[contextPointer] = null;
				contextPointer--;
			}
		}
		if (contextWrapper == null)
			return createContext();
		//When the script is updated or deleted, it is necessary to clear the loaded script in the context
		if (Config.checkModified) {
			var context = contextWrapper.context;
			var map = pendingFiles.get(context);
			if (map == null) {
				// Dirty context;
				context.close();
				return createContext();
			} else if (map.size() > 0) {
				var es = map.entrySet();
				Value globals = context.getBindings("js").getMember("Globals");
				String path;

				//Clear invalid file cache
				for (var e : es) {
					path = e.getKey();
					if (path.endsWith(".js") || path.endsWith(".mjs")) {
						if (globals.hasMember(path)) {
							//If updating JS, it is necessary to recreate the Context
							pendingFiles.remove(context);
							context.close();
							return createContext();
						}
					} else {
						globals.removeMember(path);
					}
				}
				map.clear();
			}
		}
		return contextWrapper;
	}

	/**
	 * Release the context object into the pool.
	 * @param contextWrapper The context to be closed.
	 */
	public static void close(ContextWrapper contextWrapper) {
		synchronized (lock) {
			int len = contexts.length;
			//Double expansion
			if (contextPointer > len - 2) {
				ContextWrapper[] oldContexts = contexts;
				contexts = new ContextWrapper[len * 2];
				System.arraycopy(oldContexts, 0, contexts, 0, len);
			}
			contexts[++contextPointer] = contextWrapper;
		}
	}

	/**
	 * Clear cached files in the system directory. When clearing JS, the Context will be recreated.
	 * @param path The file to be clear.
	 */
	public static void clearBuffer(String path) throws Exception {
		if (!Config.checkModified)
			return;
		var es = pendingFiles.entrySet();
		String relPath;

		if (path.endsWith(".xwl")) {
			if (path.startsWith(Base.modulePathText)) {
				relPath = path.substring(Base.modulePathLen);
				Xwl.remove(relPath);
				for (var e : es) {
					e.getValue().put(relPath, false);
				}
			}
		} else {
			relPath = path.substring(Base.pathLen);
			SourceBuffer.remove(relPath);
			for (var e : es) {
				e.getValue().put(relPath, false);
			}
		}
	}

	/**
	 * Create a new context and explicitly enters the context on the current thread.
	 * @return New context.
	 */
	private static ContextWrapper createContext() throws Exception {
		Context context;
		Builder builder;

		builder = Context.newBuilder();
		builder.engine(engine);
		initBuilder(builder);
		context = builder.build();
		try {
			SourceBuffer.loadSource(context, true);
		} catch (Exception e) {
			context.close();
			throw e;
		}
		if (Config.checkModified)
			pendingFiles.put(context, new ConcurrentHashMap<>());
		return new ContextWrapper(context);
	}

	/**
	 * Create a new context for debugging and load the relative library.
	 * @param relPath Relative path.
	 * @param userid User id of debugging.
	 * @return Context object.
	 */
	public static Context getDebugging(String relPath, String userid) throws Exception {
		Context context;
		Builder builder;
		String inspect;
		String debugPath;

		builder = Context.newBuilder();
		initBuilder(builder);
		inspect = Config.getString("sys.ss.inspect");
		if (inspect.isEmpty())
			inspect = Config.debugPort;
		else
			inspect += ":" + Config.debugPort;
		builder.option("inspect", inspect);
		debugPath = getDebugUrl(userid, relPath.substring(0, relPath.length() - 4));
		builder.option("inspect.Path", debugPath);
		builder.option("inspect.Suspend", "false");
		builder.option("inspect.WaitAttached", Boolean.toString(Config.getBool("sys.ss.waitAttached")));
		context = builder.build();
		try {
			DebugFiles.setDebugging(userid, relPath, debugPath, context);
			//Send debugging information to the client
			JSONObject debugInfo = new JSONObject();
			debugInfo.put("type", "setDebug");
			debugInfo.put("file", relPath);
			debugInfo.put("path", relPath);
			debugInfo.put("status", 2);
			WSUtil.send(userid, "$ide", debugInfo);
			SourceBuffer.loadSource(context, false);
		} catch (Throwable e) {
			closeDebugging(Sessions.getWSSessions(userid, "$ide"), userid, relPath, context);
			throw e;
		}
		return context;
	}

	/**
	 * Get Debug url.
	 * @param userid User id.
	 * @param xwl Xwl path without ".xwl"
	 * @return Debug url.
	 */
	public static String getDebugUrl(String userid, String xwl) {
		return URLEncoder.encode(userid + "--" + xwl, StandardCharsets.UTF_8);
	}

	/**
	 * Close the debugging context and related resources.
	 * @param sessions WebSocket session list in IDE.
	 * @param userid User id for debugging.
	 * @param relPath Relative path.
	 * @param context Debugging context.
	 */
	public static void closeDebugging(ArrayList<Session> sessions, String userid, String relPath,
			Context context) throws Exception {
		JSONObject debugInfo = new JSONObject();
		String text;

		context.close(true);
		context.getEngine().close(true);
		DebugFiles.setDebugging(userid, relPath, null, null);
		if (sessions != null) {
			debugInfo.put("type", "setDebug");
			debugInfo.put("file", relPath);
			debugInfo.put("path", "");
			debugInfo.put("status", DebugFiles.getStatus(userid, relPath));
			text = debugInfo.toString();
			for (var session : sessions) {
				if (session.isOpen()) {
					synchronized (session) {
						session.getBasicRemote().sendText(text);
					}
				}
			}
		}
	}

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() throws Exception {
		engine = Engine.create();
		if (Config.checkModified)
			pendingFiles.clear();
		contexts = new ContextWrapper[100];
		contextPointer = -1;
		// first check potential exception
		prepareContexts(1);
		hideExcept = true;
		try {
			prepareContexts(Config.getInt("sys.ss.contextCount"));
		} finally {
			hideExcept = false;
		}
	}

	/**
	 * Get engine version.
	 * @return Version.
	 */
	public static String getEngineVersion() {
		return engine.getVersion();
	}

	/**
	 * Prepare a specified number of sessions.
	 * @param contextCount Number of sessions.
	 */
	private static void prepareContexts(int contextCount) {
		var list = new ArrayList<ContextWrapper>();
		ContextWrapper context;

		try {
			for (int i = 0; i < contextCount; i++) {
				context = getAndEnter();
				list.add(context);
			}
		} catch (Throwable e) {
			throw new RuntimeException(e);
		} finally {
			for (var ctx : list)
				leaveAndClose(ctx);
		}
	}

	/**
	 * Initialize the context builder.
	 * @param builder The context builder.
	 */
	private static void initBuilder(Builder builder) {
		builder.allowAllAccess(true);
		builder.currentWorkingDirectory(Path.of(Base.pathText));
		builder.option("js.strict", "true");
		builder.option("js.intl-402", "true");
		builder.option("js.foreign-object-prototype", "true");
		builder.option("js.esm-eval-returns-exports", "true");
	}
}