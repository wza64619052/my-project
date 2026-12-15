package com.wb.common;

import java.io.File;
import java.sql.Timestamp;
import java.util.Date;
import java.util.concurrent.ConcurrentHashMap;

import org.json.JSONArray;
import org.json.JSONObject;

import com.wb.util.DateUtil;
import com.wb.util.FileUtil;
import com.wb.util.JsonUtil;
import com.wb.util.StringUtil;
import com.wb.util.SysUtil;

/**
 * Store and maintain configurable values to server files and cache them in memory.
 */
public class Config {
	/** The file where the configuration items are stored. */
	public static File file = new File(Base.path, "wb/system/config.json");
	/** The HashMap of cache configuration items. */
	private static final ConcurrentHashMap<String, Object> buffer = new ConcurrentHashMap<>();
	/** Whether to run the system in debugging mode. */
	public static boolean debug;
	/** Whether to enable logging. */
	public static boolean logEnabled;
	/** Whether to enable Etag. */
	public static boolean xwlEtag;
	/** Whether to print on the client console. */
	public static boolean consolePrint;
	/** Enable GZIP compression for files larger than this value in bytes. */
	public static int gzipSize;
	/** Whether to record SQL logs when using Query for database access. */
	public static boolean logSql;
	/** Whether to automatically adapt the time zone when the client and server time zone are inconsistent. */
	public static boolean adaptTimeZone;
	/** List of loaded JS and CSS links. */
	public static JSONArray links;
	/** Whether cell bottom align to middle. */
	public static boolean bottomToMiddle;
	/** Whether to cache wb files into memory. */
	public static boolean cacheEnabled;
	/** Whether to check the cached file has been modified when getting it. */
	public static boolean checkModified;
	/** Whether to use the minimized JS/MJS/XWL/CSS files. */
	public static boolean useMinFile;
	/** The browser cache max age. */
	public static int cacheMaxAge;
	/** Database table log level. */
	public static int logLevel;
	/** The timeout in seconds to be used for HTTP session. */
	public static int sessionTimeout;
	/** The default maximum number of records when reading from database or system. */
	public static long maxRows;
	/** Whether to convert field name to lowercase without starts with "#". */
	public static boolean lowercase;
	/** Whether to show verify code. */
	public static boolean verifyCode;
	/** The maximum number of bytes allowed for a single file upload. */
	public static long uploadMaxSize;
	/** The total maximum number of bytes for upload, -1 means no limit. */
	public static long uploadTotalMaxSize;
	/** The cache size in bytes to be used for uploading files. */
	public static int uploadBufferSize;
	/** The language used by the system. */
	public static String language;
	/** The default language to be used if the specified language definition cannot be found. */
	public static String defaultLanguage;
	/** Encryption key for sensitive data. */
	public static String key;
	/** Server code. */
	public static String serverCode;
	/** Licensee. */
	public static String licensee;
	/** Authorization serial number. */
	public static String sn;
	/** Whether to preload server-side scripts for all modules. */
	public static boolean preloadModules;
	/** Whether to automatically reload when the server's JS and MJS files are changed. */
	public static boolean autoReload;
	/** The default data source used by the system. */
	public static String defaultSource;
	/** Whether is a demonstration version. */
	public static boolean isDemo;
	/** Whether to display detailed exception for the host language. */
	public static boolean showHostException;
	/** The port used by the local debugging service. */
	public static String debugPort;
	/** Whether use plain color in office */
	public static boolean plainColor;
	/** Whether SXSSFWorkbook is allowed */
	public static boolean SXSSFWorkbook;
	/** Application title. */
	public static String title;
	/** Anonymous debug user. */
	public static String anonymousUser;

	/**
	 * Gets the configuration value for the specified name.
	 * 
	 * @param name Configuration item full name.
	 * @return Configuration item value.
	 */
	public static Object get(String name) {
		Object val = buffer.get(name);
		if (val == null)
			throw new RuntimeException("Config item \"" + name + "\" does not exist.");
		return val;
	}

	/**
	 * Gets the configuration String value for the specified name.
	 * 
	 * @param name Configuration item full name.
	 * @return Configuration item value.
	 */
	public static String getString(String name) {
		return (String) get(name);
	}

	/**
	 * Gets the configuration Integer value for the specified name.
	 * 
	 * @param name Configuration item full name.
	 * @return Configuration item value.
	 */
	public static int getInt(String name) {
		return (int) get(name);
	}

	/**
	 * Gets the configuration Date value for the specified name.
	 * 
	 * @param name Configuration item full name.
	 * @return Configuration item value.
	 */
	public static Date getDate(String name) {
		return (Date) get(name);
	}

	/**
	 * Gets the configuration Long value for the specified name.
	 * 
	 * @param name Configuration item full name.
	 * @return Configuration item value.
	 */
	public static long getLong(String name) {
		return (long) get(name);
	}

	/**
	 * Gets the configuration Double value for the specified name.
	 * 
	 * @param name Configuration item full name.
	 * @return Configuration item value.
	 */
	public static double getDouble(String name) {
		return (double) get(name);
	}

	/**
	 * Gets the configuration Boolean value for the specified name.
	 * 
	 * @param name Configuration item full name.
	 * @return Configuration item value.
	 */
	public static boolean getBool(String name) {
		return (boolean) get(name);
	}

	/**
	 * Gets the configuration JSONArray value for the specified name.
	 * 
	 * @param name Configuration item full name.
	 * @return Configuration item value.
	 */
	public static JSONArray getArray(String name) {
		return (JSONArray) get(name);
	}

	/**
	 * Gets the configuration Object value for the specified name.
	 * 
	 * @param name Configuration item full name.
	 * @return Configuration item value.
	 */
	public static JSONObject getObject(String name) {
		return (JSONObject) get(name);
	}

	/**
	 * Remove the configuration item with the specified name.
	 * @param name Configuration item full name.
	 */
	public static synchronized void remove(String name) throws Exception {
		JSONObject object = JsonUtil.readObject(file);

		object.remove(name);
		JsonUtil.writeObject(file, object);
		buffer.remove(name);
	}

	/**
	 * Set the configuration item value for the specified name.
	 * @param name Configuration item value.
	 * @param value  Configuration item value. Null are not allowed, string types allow empty string.
	 * @param type Configuration item type. Specify when creating a new configuration item.
	 * @param list Configuration list. Specify when creating a new configuration item.
	 * @param text Configuration description. Specify when creating a new configuration item.
	 */
	public static synchronized void set(String name, Object value, String type, String list, String text)
			throws Exception {
		JSONObject item, object = JsonUtil.readObject(file);

		item = (JSONObject) object.opt(name);
		if (type == null) {
			if (item == null)
				throw new Exception("Config item \"" + name + "\" does not exist.");
			type = (String) item.opt("type");
		} else {
			if (item != null)
				throw new Exception("Config item \"" + name + "\" already exists.");
			String trimText = text.trim();
			JSONObject textObject;
			item = new JSONObject();
			object.put(name, item);
			if (trimText.startsWith("{") && trimText.endsWith("}")) {
				textObject = new JSONObject(trimText);
				var ks = textObject.keySet();
				for (var k : ks) {
					item.put(k, textObject.opt(k));
				}
			} else {
				item.put("text", text);
			}
			item.put("type", type);
			if (!StringUtil.isEmpty(list))
				item.put("list", new JSONArray(list));
		}
		try {
			switch (type) {
			case "int":
				if (!(value instanceof Integer))
					value = Integer.parseInt(value.toString());
				break;
			case "long":
				if (!(value instanceof Long || value instanceof Integer))
					value = Long.parseLong(value.toString());
				break;
			case "double":
				if (!(value instanceof Number))
					value = Double.parseDouble(value.toString());
				break;
			case "date":
				if (!(value instanceof Timestamp)) {
					if (value instanceof Date)
						value = new Timestamp(((Date) value).getTime());
					else
						value = DateUtil.strToDate(value.toString());
				}
				break;
			case "bool":
				if (!(value instanceof Boolean))
					value = Boolean.parseBoolean(value.toString());
				break;
			case "array":
				if (!(value instanceof JSONArray))
					value = new JSONArray(value.toString());
				break;
			case "object":
				if (!(value instanceof JSONObject))
					value = new JSONObject(value.toString());
				break;
			default:
				value = value.toString();
			}
		} catch (Throwable ex) {
			throw new RuntimeException("\"" + value + "\" is not a valid value.");
		}
		item.put("value", value);
		JsonUtil.writeObject(file, object);
		File realFile = FileUtil.getRealFile(file);
		if (realFile != null)
			JsonUtil.writeObject(realFile, object);
		buffer.put(name, value);
		loadBasicVars(false);
	}

	/**
	 * Set the configuration item value for the specified name. If the configuration item name
	 * does not exist, an exception will be thrown.
	 * @param name Configuration item full name.
	 * @param value Configuration item value.
	 */
	public static synchronized void set(String name, Object value) throws Exception {
		set(name, value, null, null, null);
	}

	/**
	 * Get the cached HashMap.
	 * @return The HashMap.
	 */
	public static ConcurrentHashMap<String, Object> getBuffer() {
		return buffer;
	}

	/**
	 * Load and initialization.
	 */
	public static synchronized void load() throws Exception {
		buffer.clear();
		JSONObject item, object = JsonUtil.readObject(file);
		var items = object.keySet();
		Object value;
		String type;

		for (String name : items) {
			item = (JSONObject) object.opt(name);
			type = (String) item.opt("type");
			switch (type) {
			case "int":
				value = item.getInt("value");
				break;
			case "long":
				value = item.getLong("value");
				break;
			case "double":
				value = item.getDouble("value");
				break;
			case "date":
				value = DateUtil.strToDate(item.getString("value"));
				break;
			case "bool":
				value = item.getBoolean("value");
				break;
			case "array":
				value = item.getJSONArray("value");
				break;
			case "object":
				value = item.getJSONObject("value");
				break;
			default:
				value = item.getString("value");
			}
			buffer.put(name, value);
		}
		loadBasicVars(true);
	}

	/**
	 * Load commonly used parameters.
	 * @param isInit Whether it is an initialization.
	 */
	private static void loadBasicVars(boolean isInit) {
		String logLevels[] = { "info", "warn", "error", "none" };

		if (isInit) {
			debug = getBool("sys.debug");
			checkModified = getBool("sys.file.checkModified");
		}
		xwlEtag = getBool("sys.file.xwlEtag");
		consolePrint = getBool("sys.consolePrint");
		gzipSize = Config.getInt("sys.file.gzipSize");
		logSql = getBool("sys.db.logSql");
		lowercase = getBool("sys.db.lowercase");
		verifyCode = getBool("sys.session.verifyCode");
		bottomToMiddle = getBool("sys.office.bottomToMiddle");
		adaptTimeZone = getBool("sys.locale.adaptTimeZone");
		links = getArray("sys.app.links");
		useMinFile = getBool("sys.file.useMinFile");
		cacheEnabled = getBool("sys.file.cacheEnabled");
		cacheMaxAge = getInt("sys.file.cacheMaxAge");
		logLevel = StringUtil.indexOf(logLevels, getString("sys.db.logLevel"));
		sessionTimeout = getInt("sys.session.timeout");
		maxRows = getLong("sys.db.maxRows");
		uploadMaxSize = getLong("sys.file.uploadMaxSize");
		uploadTotalMaxSize = getLong("sys.file.uploadTotalMaxSize");
		uploadBufferSize = getInt("sys.file.uploadBufferSize");
		language = getString("sys.locale.language");
		defaultLanguage = getString("sys.locale.defaultLanguage");
		key = getString("sys.app.key");
		preloadModules = getBool("sys.ss.preloadModules");
		autoReload = getBool("sys.ss.autoReload");
		showHostException = getBool("sys.ss.showHostException");
		plainColor = getBool("sys.office.plainColor");
		SXSSFWorkbook = getBool("sys.office.SXSSFWorkbook");
		defaultSource = getString("sys.db.defaultSource");
		logEnabled = getBool("sys.logEnabled");
		anonymousUser = getString("sys.ss.anonymousDebugUser");
		debugPort = getString("sys.ss.debugPort");
		if ("auto".equals(debugPort))
			debugPort = Integer.toString(SysUtil.getAvailablePort());
		isDemo = "Demo".equals(getString("sys.app.type"));
		title = getString("sys.app.title");
		//Optimal mode
		if (getBool("sys.optimal")) {
			if (isInit) {
				debug = false;
				checkModified = false;
			}
			logSql = false;
			useMinFile = true;
			consolePrint = false;
		}
	}
}