package com.wb.util;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.ServerSocket;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import javax.imageio.ImageIO;

import org.graalvm.polyglot.PolyglotException;
import org.json.JSONObject;

import com.wb.common.Base;
import com.wb.common.Config;
import com.wb.common.Dict;
import com.wb.common.FileService;
import com.wb.common.KVBuffer;
import com.wb.common.ModuleData;
import com.wb.common.Perm;
import com.wb.common.Str;
import com.wb.common.UrlBuffer;
import com.wb.common.Xwl;
import com.wb.graal.ContextPool;
import com.wb.graal.DebugFiles;
import com.wb.graal.Executor;
import com.wb.graal.SourceBuffer;
import com.wb.tool.DataSource;
import com.wb.tool.LockData;
import com.wb.tool.VirtualRequest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * System utilities.
 */
public class SysUtil {
	/**
	 * The current ID number of the server.
	 */
	private static final AtomicLong currentId = new AtomicLong(0);
	/**
	 * The first character of the server ID number.
	 */
	private static byte serverId0;
	/**
	 * The secondary character of the server ID number.
	 */
	private static byte serverId1;
	/**
	 * Scheduler lock.
	 */
	private static final Object schedulerLock = new Object();
	/**
	 * The character set used by the file name.
	 */
	public static final Charset filenameCharset = getFilenameCharset();
	/**
	 * Whether the system library is loaded.
	 */
	public static volatile boolean libLoaded;
	/**
	 * Whether the system is ready.
	 */
	public static volatile boolean isReady;
	/**
	 * Table of decimal 36 digits.
	 */
	public static final byte[] digits = { '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'A', 'B', 'C',
			'D', 'E', 'F', 'G', 'H', 'I', 'J', 'K', 'L', 'M', 'N', 'O', 'P', 'Q', 'R', 'S', 'T', 'U', 'V',
			'W', 'X', 'Y', 'Z' };
	/**
	 * Method handles map.
	 */
	private static final Map<String, MethodHandle> handleMap = new ConcurrentHashMap<>();
	/**
	 * Method handles lookup.
	 */
	private static final MethodHandles.Lookup methodLookup = MethodHandles.lookup();
	/** 
	 * ReentrantLock lock map.
	 */
	private static final ConcurrentHashMap<String, LockData> lockMap = new ConcurrentHashMap<>();
	/**
	 * JS timer scheduler.
	 */
	private static volatile ScheduledExecutorService jsScheduler;

	/**
	 * Init id.
	 */
	static {
		long initId = new Date().getTime() * 10000;
		currentId.set(initId);
		String serverId = Config.getString("sys.serverId");
		serverId0 = (byte) serverId.charAt(0);
		serverId1 = (byte) serverId.charAt(1);
	}

	/**
	 * Gets a unique and positively growing 13-digit length number on the server side. The number
	 * consists of a 2-digit server number string and an 11-digit dynamically generated string based
	 * on time. The number consists of 26 uppercase letters and 10 numbers. This method produces a
	 * unique and positively growing ID number within the specified server and ensures that the length
	 * of the code before 2386 AD does not exceed 11 bits (the other 2 bits are the server number).
	 * @return A unique ID number that is 13 digits long.
	 */
	public static String getId() {
		byte buf[] = new byte[13];
		char charPos = 12;
		long id, val;

		id = currentId.getAndIncrement();
		buf[0] = serverId0;
		buf[1] = serverId1;
		while ((val = id / 36) > 0) {
			buf[charPos--] = digits[(byte) (id % 36)];
			id = val;
		}
		buf[charPos] = digits[(byte) id];
		return new String(buf);
	}

	/**
	 * Gets the file name charset.
	 * @return The charset.
	 */
	private static Charset getFilenameCharset() {
		try {
			String charset = Config.getString("sys.locale.filenameCharset");
			return Charset.forName(StringUtil.isEmpty(charset) ? Base.osCharset : charset);
		} catch (Throwable e) {
			return Charset.defaultCharset();
		}
	}

	/**
	 * Gets charset from the name.
	 * @param name Charset name. If the name is empty, it means "utf-8".
	 * @return The charset.
	 */
	public static Charset getCharset(String name) {
		return StringUtil.isEmpty(name) ? StandardCharsets.UTF_8 : Charset.forName(name);
	}

	/**
	 * Gets a random 32-bit UUID string.
	 * @return A 32-bit length UUID string without the "-".
	 */
	public static String getUUID() {
		return StringUtil.replaceAll(UUID.randomUUID().toString(), "-", "");
	}

	/**
	 * Reload the system.
	 * @param reloadAll Whether to reload all. false loads resources except Config, true loads all.
	 */
	public static void reloadSystem(boolean reloadAll) throws Exception {
		Base.map.clear();
		resetScheduler();
		if (reloadAll)
			Config.load();
		Str.load();
		FileService.load();
		DataSource.load();
		ModuleData.load();
		Perm.load();
		Xwl.load();
		Dict.load();
		KVBuffer.load();
		SourceBuffer.load();
		ContextPool.load();
		UrlBuffer.load();
		DebugFiles.load();
		handleMap.clear();
	}

	/**
	 * Clear cached file in the system directory.
	 * @param file The file to clear.
	 */
	public static void clearBuffer(File file) throws Exception {
		if (Config.autoReload) {
			var path = FileUtil.getPath(file);
			if (path.startsWith(Base.pathText)) {
				if (path.startsWith(Base.pathText + "wb/js/locale/")) {
					Str.load();
				} else {
					doClearBuffer(file);
				}
			}
		}
	}

	/**
	 * Clear cached file in the system directory.
	 * @param file The file to clear.
	 */
	private static void doClearBuffer(File file) throws Exception {
		if (file.isFile()) {
			var path = FileUtil.getPath(file);
			if (path.endsWith(".js") || path.endsWith(".mjs") || path.endsWith(".xwl")) {
				ContextPool.clearBuffer(path);
			}
		} else {
			var fs = file.listFiles();
			for (var f : fs) {
				doClearBuffer(f);
			}
		}
	}

	/**
	 * Gets the root text from the specified exception object.
	 * @param error Exception object.
	 * @return Exception root text.
	 */
	public static String getErrorText(Throwable error) {
		String msg;
		Throwable e = error, cause;

		if (e instanceof PolyglotException) {
			var ex = (PolyglotException) e;
			if (ex.isGuestException()) {
				msg = ex.getMessage();
				if (StringUtil.isEmpty(msg))
					msg = ex.toString();
				return msg;
			} else {
				e = ex.asHostException();
				if (Config.isDemo && e instanceof java.sql.SQLException)
					return "$$Denied";
			}
		}
		do {
			msg = e.getMessage();
			cause = e.getCause();
			if (!StringUtil.isEmpty(msg) && (cause == null || !msg.startsWith(cause.getClass().getName())))
				return msg;
			e = cause;
		} while (e != null);
		return error.toString();
	}

	/**
	 * Get the stack text from the specified exception object.
	 * @param ex Exception object.
	 * @return Exception stack text.
	 */
	public static String getStackMessage(Throwable ex) {
		StringWriter sw = new StringWriter();
		PrintWriter pw = new PrintWriter(sw);
		if (Config.showHostException && ex instanceof PolyglotException)
			ex = ((PolyglotException) ex).asHostException();
		ex.printStackTrace(pw);
		return sw.toString();
	}

	/**
	 * Close closable object without exception.
	 * @param autoCloseable The object to be closed.
	 */
	public static void close(AutoCloseable autoCloseable) {
		if (autoCloseable != null) {
			try {
				autoCloseable.close();
			} catch (Throwable e) {
				//ignore
			}
		}
	}

	/**
	 * Checks whether the specified keyword is included in the exception text. Exception text
	 * is not case-sensitive.
	 * @param e Exception object.
	 * @param keyword The keyword.
	 * @return The result.
	 */
	public static boolean hasError(Throwable e, String keyword) {
		return e.getMessage().toLowerCase().contains(keyword);
	}

	/**
	 * Creates a lock with the specified name and adds it to the shared Map.
	 * @param name Lock name.
	 * @param fair Whether it is a fair lock. true is fair, false is not fair. If the lock already
	 * exists, the parameter is invalid.
	 */
	public static void lock(String name, boolean fair) {
		if (name == null) {
			throw new IllegalArgumentException("Lock name cannot be null.");
		}
		LockData data;

		data = lockMap.compute(name, (k, v) -> {
			if (v == null)
				v = new LockData(fair);
			else
				v.count++;
			return v;
		});
		data.lock.lock();
	}

	/**
	 * Releases a lock of the specified name and removes the lock from the shared Map.
	 * @param name Lock name.
	 */
	public static void unlock(String name) {
		if (name == null) {
			throw new IllegalArgumentException("Lock name cannot be null.");
		}
		LockData data = lockMap.get(name);
		if (data == null) {
			throw new RuntimeException("Lock \"" + name + "\" not found.");
		}
		try {
			data.lock.unlock();
		} catch (IllegalMonitorStateException e) {
			throw new RuntimeException("Current thread does not own lock \"" + name + "\".", e);
		}
		lockMap.compute(name, (k, v) -> {
			v.count--;
			return v.count > 0 ? v : null;
		});
	}

	/**
	 * Runs the specified script in a new thread.
	 * @param script The script to run.
	 * @param params The parameters passed to the script.
	 * @param session Http session pass to the thread.
	 * @return A Map composed of thread, result, and e, represents the thread object, 
	 * returned results, and exception information, respectively.
	 */
	public static HashMap<String, Object> startThread(String script, JSONObject params, HttpSession session) {
		var map = new HashMap<String, Object>();
		Thread thread = new Thread(new Runnable() {
			public void run() {
				try {
					final String[] names = { "params", "request" };
					final Object[] values = { params, new VirtualRequest(session) };
					String result;

					result = Executor.run(script, names, values);
					map.put("result", result);
				} catch (Throwable e) {
					map.put("e", e);
					String message = getStackMessage(e);
					LogUtil.error(message, session);
				}
			}
		});
		map.put("thread", thread);
		thread.start();
		return map;
	}

	/**
	 * Execute script after the specified delay.
	 * @param script The script to run.
	 * @param delay delay in milliseconds before script is to be executed.
	 * @param params The parameters passed to the script.
	 * @param session Http session pass to the thread.
	 * @return Scheduled future object.
	 */
	public static ScheduledFuture<?> setTimeout(String script, int delay, JSONObject params,
			HttpSession session) {
		return executeScheduledScript(script, delay, params, session, false);
	}

	/**
	 * Execute script periodically.
	 * @param script The script to run.
	 * @param delay delay in milliseconds before script is to be executed.
	 * @param params The parameters passed to the script.
	 * @param session Http session pass to the thread.
	 * @return Scheduled future object.
	 */
	public static ScheduledFuture<?> setInterval(String script, int delay, JSONObject params,
			HttpSession session) {
		return executeScheduledScript(script, delay, params, session, true);
	}

	/**
	 * Execute script after the specified delay.
	 * @param script The script to run.
	 * @param delay delay in milliseconds before script is to be executed or interval.
	 * @param params The parameters passed to the script.
	 * @param session Http session pass to the thread.
	 * @return Scheduled future object.
	 */
	private static ScheduledFuture<?> executeScheduledScript(String script, int delay, JSONObject params,
			HttpSession session, boolean intervalMode) {
		if (jsScheduler == null) {
			synchronized (schedulerLock) {
				if (jsScheduler == null)
					jsScheduler = Executors.newScheduledThreadPool(Config.getInt("sys.ss.timerThreadCount"));
			}
		}
		Runnable task = () -> {
			try {
				final String[] names = { "params", "request" };
				final Object[] values = { params, new VirtualRequest(session) };
				Executor.run(script, names, values);
			} catch (Throwable e) {
				LogUtil.except(e);
			}
		};
		if (intervalMode)
			return jsScheduler.scheduleAtFixedRate(task, 0, delay, TimeUnit.MILLISECONDS);
		else
			return jsScheduler.schedule(task, delay, TimeUnit.MILLISECONDS);
	}

	/**
	 * Shutdown all scheduler.
	 */
	public static void shutdownScheduler() {
		if (jsScheduler != null) {
			jsScheduler.shutdownNow();
		}
	}

	/**
	 * Reset cheduler.
	 */
	public static void resetScheduler() {
		if (jsScheduler != null) {
			synchronized (schedulerLock) {
				if (jsScheduler != null) {
					jsScheduler.shutdownNow();
					jsScheduler = null;
				}
			}
		}
	}

	/**
	 * Checks whether the specified object is null/undefined, and if so, a NullPointerException
	 * exception with the specified message will be thrown.
	 * @param object The object to check.
	 * @param message Exception message.
	 */
	public static void checkNull(Object object, String message) {
		if (object == null) {
			if (message == null)
				throw new NullPointerException();
			else
				throw new NullPointerException(message);
		}
	}

	/**
	 * Randomly get the available port numbers.
	 * @return Port number. -1 indicates no port available.
	 */
	public static int getAvailablePort() {
		try {
			ServerSocket serverSocket = new ServerSocket(0);
			int localPort = serverSocket.getLocalPort();
			serverSocket.close();
			return localPort;
		} catch (Throwable e) {
			return -1;
		}
	}

	/**
	 * Find the specified item in the list.
	 * @param list Searched list.
	 * @param item Find item.
	 * @return The index position 0 based, returns -1 if not found.
	 */
	public static <T> int indexOf(T list[], T item) {
		int i = 0;
		for (var s : list) {
			if (item.equals(s))
				return i;
			i++;
		}
		return -1;
	}

	/**
	 * Peek a key in the Map.
	 * @param map The map.
	 * @return The key. Returns null if not found.
	 */
	public static <K, V> K peekKey(Map<K, V> map) {
		var ks = map.keySet();
		for (var key : ks) {
			return key;
		}
		return null;
	}

	/**
	 * Peek a value in the Map.
	 * @param <T>
	 * @param map The map.
	 * @return The value. Returns null if not found.
	 */
	public static <K, V> V peekValue(Map<K, V> map) {
		var ks = map.keySet();
		for (var key : ks) {
			return map.get(key);
		}
		return null;
	}

	/**
	 * Convert double value to integer.
	 * @return The integer value.
	 */
	public static int toInt(double val) {
		return (int) val;
	}

	/**
	 * Convert double value to float.
	 * @return The float value.
	 */
	public static float toFloat(double val) {
		return (float) val;
	}

	/**
	 * Convert double value to byte.
	 * @return The byte value.
	 */
	public static float toByte(double val) {
		return (byte) val;
	}

	/**
	 * Convert double value to short.
	 * @return The short value.
	 */
	public static float toShort(double val) {
		return (short) val;
	}

	/**
	 * Convert double value to long.
	 * @return The long value.
	 */
	public static float toLong(double val) {
		return (long) val;
	}

	/**
	 * Converts base64 image to compressed JPG.
	 * JPG images are returned directly without re-compression.
	 * @param base64 Input base64 image string
	 * @return JPG format base64 image string
	 */
	public static String compressToJpg(String base64) {
		if (base64.startsWith("data:image/jpeg")) {
			return base64;
		}
		ByteArrayInputStream bais = null;
		BufferedImage result = null;
		Graphics2D g2d = null;
		ByteArrayOutputStream baos = null;
		byte[] imageBytes;

		try {
			imageBytes = Base64.getDecoder()
					.decode(base64.contains(",") ? StringUtil.getValuePart(base64, ',') : base64);
			bais = new ByteArrayInputStream(imageBytes);
			BufferedImage original = ImageIO.read(bais);
			result = new BufferedImage(original.getWidth(), original.getHeight(), BufferedImage.TYPE_INT_RGB);
			g2d = result.createGraphics();
			g2d.setColor(Color.WHITE);
			g2d.fillRect(0, 0, result.getWidth(), result.getHeight());
			g2d.drawImage(original, 0, 0, null);
			baos = new ByteArrayOutputStream();
			ImageIO.write(result, "jpg", baos);
			imageBytes = baos.toByteArray();
			return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(imageBytes);
		} catch (Exception e) {
			return base64;
		} finally {
			if (g2d != null)
				g2d.dispose();
		}
	}

	/**
	 * Executes a static method with HttpServletRequest and HttpServletResponse parameters.
	 * @param classMethodName The qualified path of method.
	 * @param request The request object. Access params via map = request.getAttribute("$$params").
	 * @param response The response object.
	 * @param paramNames Parameter names, null for none.
	 * @param paramValues Parameter values, null for none.
	 */
	public static void executeMethod(String classMethodName, HttpServletRequest request,
			HttpServletResponse response, String[] paramNames, Object[] paramValues) throws Throwable {
		MethodHandle handle = handleMap.get(classMethodName);
		if (handle == null) {
			int pos = classMethodName.lastIndexOf('.');
			String className, methodName;
			if (pos == -1) {
				className = "";
				methodName = classMethodName;
			} else {
				className = classMethodName.substring(0, pos);
				methodName = classMethodName.substring(pos + 1);
			}
			Class<?> cls = Class.forName(className);
			MethodType methodType = MethodType.methodType(void.class, HttpServletRequest.class,
					HttpServletResponse.class);
			handle = methodLookup.findStatic(cls, methodName, methodType);
			handleMap.put(classMethodName, handle);
		}
		if (paramNames != null) {
			var map = new HashMap<String, Object>();
			int i = 0;
			for (String name : paramNames) {
				map.put(name, paramValues[i]);
				i++;
			}
			request.setAttribute("$$params", map);
		}
		handle.invokeExact(request, response);
	}
}