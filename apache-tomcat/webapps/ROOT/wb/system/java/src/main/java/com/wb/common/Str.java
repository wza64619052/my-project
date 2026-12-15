package com.wb.common;

import java.io.File;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.json.JSONException;
import org.json.JSONObject;

import com.wb.util.FileUtil;
import com.wb.util.StringUtil;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Internationalization of text, numbers, and dates.
 */
public class Str {
	/**
	 * The cached map, key is lang name, value is name-text map.
	 */
	private static final ConcurrentHashMap<String, ConcurrentHashMap<String, String>> langMap = new ConcurrentHashMap<>();
	/**
	 * The different region in same language map.
	 */
	private static final ConcurrentHashMap<String, String> regionMap = new ConcurrentHashMap<>();

	/**
	 * Formats the specified keyword based on the default language and input parameters.
	 * @param key Predefined string keywords.
	 * @param args Parameter list to be formatted.
	 * @return The formatted string.
	 */
	public static String format(String key, Object... args) {
		return langFormat(Config.defaultLanguage, key, args);
	}

	/**
	 * Format the specified keyword based on the current client language and input parameters.
	 * @param request A request object that contains language information.
	 * @param key Predefined string keywords.
	 * @param args Parameter list to be formatted.
	 * @return The formatted string.
	 */
	public static String format(HttpServletRequest request, String key, Object... args) {
		return langFormat(getLanguage(request), key, args);
	}

	/**
	 * Get the closest language supported by the system based on the requested language.
	 * @param request A request object that contains language information.
	 * @return The closest language.
	 */
	public static String getLanguage(HttpServletRequest request) {
		if (Config.language.equals("auto")) {
			if (request == null)
				return Config.defaultLanguage;
			String acceptLang = request.getHeader("Accept-Language");
			if (acceptLang == null) {
				return Config.defaultLanguage;
			} else {
				int pos = acceptLang.indexOf(',');
				if (pos != -1)
					acceptLang = acceptLang.substring(0, pos);
				pos = acceptLang.indexOf(';');
				if (pos != -1)
					acceptLang = acceptLang.substring(0, pos);
				return optLanguage(acceptLang.toLowerCase());
			}
		} else {
			return Config.language;
		}
	}

	/**
	 * Convert a string starts with "Str." to text in the specified language, and return the original
	 * string if it does not starts with "Str.". For example, Str.ok is converted to "OK" in english.
	 * @param request A request object that contains language information.
	 * @param string The string to be converted.
	 * @return The converted text.
	 */
	public static String getText(HttpServletRequest request, String string) {
		if (string != null && string.startsWith("Str."))
			return format(request, string.substring(4));
		return string;
	}

	/**
	 * Formatting the specific keyword and parameters by the specific language.
	 * @param lang Language name.
	 * @param key The keyname.
	 * @param args Parameter list.
	 * @return The formatted text or null if none was found.
	 */
	public static String langFormat(String lang, String key, Object... args) {
		var buffer = langMap.get(lang);
		if (buffer == null)
			return "";
		String str = buffer.get(key);
		if (str == null)
			return "";
		if (args.length > 0) {
			int i = 0;
			for (Object object : args)
				str = StringUtil.replaceAll(str, "{" + (i++) + "}",
						object == null ? "null" : object.toString());
		}
		return str;
	}

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() throws Exception {
		File[] fs = new File(Base.path, "wb/js/locale").listFiles();
		ConcurrentHashMap<String, String> buffer;
		JSONObject jo;
		String name, areaLangs[];
		Set<String> ks;
		String text;

		langMap.clear();
		regionMap.clear();
		for (File file : fs) {
			name = file.getName().toLowerCase();
			if (!name.endsWith(".min.js") && name.endsWith(".js")) {
				name = name.substring(3, name.length() - 3);
				buffer = new ConcurrentHashMap<>();
				text = FileUtil.readString(file);
				try {
					text = text.substring(text.indexOf('{', text.indexOf("globalThis.Str")),
							text.lastIndexOf('}') + 1);
					jo = new JSONObject(text);
				} catch (Throwable e) {
					throw new JSONException("Invalid JSONObject in file \"" + file.getAbsolutePath() + "\": "
							+ StringUtil.ellipsis(text, 50));
				}
				ks = jo.keySet();
				for (String key : ks)
					buffer.put(key, jo.opt(key).toString());
				langMap.put(name, buffer);
			}
		}
		areaLangs = StringUtil.split(Config.getString("sys.locale.defaultRegionLanguage"), ';');
		for (String lang : areaLangs) {
			regionMap.put(StringUtil.getNamePart(lang), StringUtil.getValuePart(lang));
		}
	}

	/**
	 * Convert the specified language to the closest supported language by the system. If it cannot be
	 * matched, the system's default language will be returned. For example, the system supports en_ AU,
	 * en_ GB, en 3 English languages, if the request language is en_ GB, then return en_ GB. If the request
	 * is for en_ CA or en_ US returns the closest en. If no match is found, return to the default language.
	 * @param lang The language to convert.
	 * @return The closest language.
	 */
	public static String optLanguage(String lang) {
		if (!StringUtil.isEmpty(lang)) {
			if (langMap.containsKey(lang))
				return lang;
			int pos = lang.indexOf('-');
			if (pos != -1) {
				lang = lang.substring(0, pos);
				if (langMap.containsKey(lang))
					return lang;
			}
			String refLang = regionMap.get(lang);
			if (refLang != null && langMap.containsKey(refLang))
				return refLang;

		}
		return Config.defaultLanguage;
	}
}