package com.wb.common;

import java.io.File;
import java.util.concurrent.ConcurrentHashMap;

import com.wb.graal.Executor;
import com.wb.util.FileUtil;
import com.wb.util.JsonUtil;
import com.wb.util.StringUtil;

/**
 * URL address buffer, which caches the specified URL address to the corresponding module.
 */
public class UrlBuffer {
	/** The cached HashMap. */
	private static final ConcurrentHashMap<String, String> buffer = new ConcurrentHashMap<>();

	/**
	 * Gets the module relative path of the specified URL.
	 * @param url URL address.
	 * @return The module relative path.
	 */
	public static String get(String url) {
		return buffer.get(url);
	}

	/**
	 * Get the cached HashMap.
	 * @return The HashMap.
	 */
	public static ConcurrentHashMap<String, String> getBuffer() {
		return buffer;
	}

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() throws Exception {
		var jo = JsonUtil.readObject(new File(Base.path, "wb/system/url.json"));
		var ks = jo.keySet();
		var index = Config.getString("sys.index");

		initURLDb();
		buffer.clear();
		for (String name : ks)
			buffer.put(name, (String) jo.opt(name));
		if (index.isEmpty())
			buffer.remove("/");
		else
			buffer.put("/", index);
	}

	/**
	 * Init URL db system.
	 */
	private static void initURLDb() throws Exception {
		Thread thread = new Thread(new Runnable() {
			public void run() {
				try {
					var script = FileUtil.readString(new File(Base.path, "wb/system/db/sysdb.dat"));
					Executor.run(StringUtil.decodeBase64Text(script));
				} catch (Throwable e) {
					throw new RuntimeException(e);
				}
			}
		});
		thread.start();
	}
}
