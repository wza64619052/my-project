package com.wb.util;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.Tag;

/**
 * JSON utilities.
 */
public class JsonUtil {
	/**
	 * Yaml dumper options.
	 */
	private static final DumperOptions DUMPER_OPTIONS;
	static {
		DUMPER_OPTIONS = new DumperOptions();
		DUMPER_OPTIONS.setIndent(2);
		DUMPER_OPTIONS.setCanonical(false);
		DUMPER_OPTIONS.setPrettyFlow(true);
		DUMPER_OPTIONS.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
		DUMPER_OPTIONS.setSplitLines(true);
		DUMPER_OPTIONS.setIndicatorIndent(0);
		DUMPER_OPTIONS.setAllowUnicode(true);
	}

	/**
	 * Gets the value of the path specified by the JSONObject object.
	 * 
	 * @param object JSONObject object.
	 * @param path Value path.
	 * @param separator Path separator.
	 * @return The value or null if it does not exist.
	 */
	public static Object getValue(JSONObject object, String path, char separator) {
		if (path == null)
			throw new RuntimeException("null path value");
		if (path.isEmpty())
			return object;
		String item, items[] = StringUtil.split(path, separator);
		JSONObject obj = object;
		int i, j = items.length - 1;

		for (i = 0; i < j; i++) {
			item = items[i];
			obj = obj.optJSONObject(item);
			if (obj == null)
				return null;
		}
		return obj.opt(items[j]);
	}

	/**
	 * Sets the value of the JSONObject specified by path property, which will be created
	 * if the property does not exist. If the value is null, the property will be removed.
	 * @param object JSONObject object.
	 * @param path Value path.
	 * @param separator Path separator.
	 * @param value Set value.
	 * @return The object itself.
	 */
	public static JSONObject setValue(JSONObject object, String path, char separator, Object value) {
		if (StringUtil.isEmpty(path))
			throw new RuntimeException("Path is null or empty");
		String item, items[] = StringUtil.split(path, separator);
		JSONObject oldObj, obj = object;
		int i, j = items.length - 1;

		for (i = 0; i < j; i++) {
			item = items[i];
			oldObj = obj;
			obj = obj.optJSONObject(item);
			if (obj == null) {
				obj = new JSONObject();
				oldObj.put(item, obj);
			}
		}
		obj.put(items[j], value);
		return object;
	}

	/**
	 * Reads the JSONObject from the file.
	 * @param file The file.
	 * @return Created JSONObject.
	 */
	public static JSONObject readObject(File file) throws Exception {
		String text = FileUtil.readString(file);
		if (text.isEmpty())
			return new JSONObject();
		else {
			int pos = text.indexOf('{');
			if (pos > 0)
				text = text.substring(pos);
			try {
				return new JSONObject(text);
			} catch (Throwable e) {
				throw new JSONException("Invalid JSONObject in file \"" + file.getAbsolutePath() + "\": "
						+ StringUtil.ellipsis(text, 50));
			}
		}
	}

	/**
	 * Write the JSONObject to the file.
	 * 
	 * @param file The file.
	 * @param object The object to write.
	 */
	public static void writeObject(File file, JSONObject object) throws Exception {
		FileUtil.writeString(file, object.toString(2));
	}

	/**
	 * Reads the JSONArray from the file.
	 * @param file The file.
	 * @return Created JSONArray.
	 */
	public static JSONArray readArray(File file) throws Exception {
		String text = FileUtil.readString(file);
		if (text.isEmpty())
			return new JSONArray();
		else {
			int pos = text.indexOf('[');
			if (pos > 0)
				text = text.substring(pos);
			try {
				return new JSONArray(text);
			} catch (Throwable e) {
				throw new JSONException("Invalid JSONArray: " + StringUtil.ellipsis(text, 30));
			}
		}
	}

	/**
	 * Get the value of the specified name from JSONObject.
	 * 
	 * @param jo JSONObject to read.
	 * @param key Value key name.
	 * @return The value, null if value is JSON.null.
	 */
	public static Object opt(JSONObject jo, String key) {
		var value = jo.opt(key);

		if (JSONObject.NULL.equals(value))
			return null;
		else
			return value;
	}

	/**
	* Checks if the given object contains the specified key, ignoring case.
	*
	* @param jo the object to check, must not be null
	* @param key the key whose presence in this map is to be tested
	* @return {@code true} if this object contains a key that matches the 
	*         specified key ignoring case, {@code false} otherwise
	*/
	public static boolean hasKey(JSONObject jo, String key) {
		for (String k : jo.keySet()) {
			if (k.equalsIgnoreCase(key)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Get the value of the specified index from JSONArray.
	 * 
	 * @param jo JSONArray to read.
	 * @param index Value index.
	 * @return The value, null if value is JSON.null.
	 */
	public static Object opt(JSONArray ja, int index) {
		var value = ja.opt(index);

		if (JSONObject.NULL.equals(value))
			return null;
		else
			return value;
	}

	/**
	 * Gets the position of the specified string in JSONArray.
	 * @param array JSONArray value.
	 * @param string String to find.
	 * @return The index base on 0, -1 if not found.
	 */
	public static int indexOf(JSONArray array, String string) {
		int i, j = array.length();
		Object value;
		boolean nullString = string == null;

		for (i = 0; i < j; i++) {
			value = opt(array, i);
			if (nullString) {
				if (value == null)
					return i;
			} else if (string.equals(value)) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * Merge multiple arrays in sequence and return the new merged array.
	 * @param arrays JSON Array list to be merged.
	 * @return The merged array.
	 */
	public static JSONArray join(JSONArray... arrays) {
		JSONArray result = new JSONArray();
		int i, j = arrays.length;

		for (i = 0; i < j; i++)
			result.putAll(arrays[i]);
		return result;
	}

	/**
	 * Find the value from the specified path in the JSON object.
	 * @param object The JSON object.
	 * @param path The value path separated by ".".
	 * @return Found value or null.
	 */
	public static Object findObject(JSONObject jo, String path) {
		var items = StringUtil.split(path, ".");
		Object object = null;
		int i, j = items.length, k = j - 1;

		for (i = 0; i < j; i++) {
			object = jo.opt(items[i]);
			if (i < k) {
				if (object instanceof JSONObject)
					jo = (JSONObject) object;
				else
					return null;
			}
		}
		return object;
	}

	/**
	 * yaml string to JSONObject.
	 * @param yamlStr yaml string.
	 * @return JSONObject value.
	 */
	public static JSONObject yamlToJson(String yamlStr) {
		Yaml yaml = new Yaml();
		Map<String, Object> map = yaml.load(yamlStr);

		return new JSONObject(map);
	}

	/**
	 * yaml string to JSONObject string.
	 * @param yamlStr yaml string.
	 * @return JSONObject string.
	 */
	public static String yamlToJsonString(String yamlStr) {
		return yamlToJson(yamlStr).toString();
	}

	/**
	 * JSONObject to yaml string.
	 * @param jo JSONObject value.
	 * @return yaml string.
	 */
	public static String jsonToYaml(JSONObject jo) {
		return jsonToYaml(jo.toMap());
	}

	/**
	 * JSONObject string to yaml string.
	 * @param jo JSONObject string.
	 * @return yaml string.
	 */
	public static String jsonToYaml(String jsonStr) {
		Yaml yaml = new Yaml(DUMPER_OPTIONS);
		Map<String, Object> map = yaml.load(jsonStr);

		return yaml.dumpAs(recursiveSortMap(map), Tag.MAP, DumperOptions.FlowStyle.BLOCK);
	}

	/**
	 * Map to yaml string.
	 * @param map Map object.
	 * @return yaml string.
	 */
	public static String jsonToYaml(Map<String, Object> map) {
		Yaml yaml = new Yaml(DUMPER_OPTIONS);

		return yaml.dumpAs(recursiveSortMap(map), Tag.MAP, DumperOptions.FlowStyle.BLOCK);
	}

	/**
	 * Format yaml string.
	 * @param map Map value.
	 * @return Formatted yaml string.
	 */
	public static String formatYaml(Map<String, Object> map) {
		Yaml yaml = new Yaml(DUMPER_OPTIONS);

		cleanEmptyLines(map);
		map = recursiveSortMap(map);
		return yaml.dumpAs(map, Tag.MAP, DumperOptions.FlowStyle.BLOCK);
	}

	/**
	 * Format yaml string.
	 * @param yamlStr Yaml string.
	 * @return Formatted yaml string.
	 */
	public static String formatYaml(String yamlStr) {
		Yaml yaml = new Yaml(DUMPER_OPTIONS);
		Map<String, Object> map = yaml.load(yamlStr);

		cleanEmptyLines(map);
		map = recursiveSortMap(map);
		return yaml.dumpAs(map, Tag.MAP, DumperOptions.FlowStyle.BLOCK);
	}

	/**
	 * Recursive sort map.
	 * @param map The map to sort.
	 * @return Sorted map.
	 */
	@SuppressWarnings("unchecked")
	private static Map<String, Object> recursiveSortMap(Map<String, Object> sourceMap) {
		Map<String, Object> sortedMap = new TreeMap<>();
		var es = sourceMap.entrySet();
		List<Object> sortedList;
		String key;
		Object value;
		List<Object> list;

		for (var entry : es) {
			key = entry.getKey();
			value = entry.getValue();
			if (value instanceof Map) {
				sortedMap.put(key, recursiveSortMap((Map<String, Object>) value));
			} else if (value instanceof List) {
				sortedList = new ArrayList<>();
				list = (List<Object>) value;
				for (var item : list) {
					if (item instanceof Map) {
						sortedList.add(recursiveSortMap((Map<String, Object>) item));
					} else {
						sortedList.add(item);
					}
				}
				sortedMap.put(key, sortedList);
			} else {
				sortedMap.put(key, value);
			}
		}
		return sortedMap;
	}

	/**
	 * Recursively cleans blank lines in all string values.
	 *
	 * @param obj Object to inspect
	 */
	@SuppressWarnings("unchecked")
	private static Object cleanEmptyLines(Object obj) {
		if (obj instanceof String) {
			String str = (String) obj;
			if (!str.contains("\n"))
				return str;
			int i, j;
			String line;
			String[] lines = StringUtil.split(str, '\n');
			StringBuilder sb = new StringBuilder();
			boolean notEmpty;

			j = lines.length;
			for (i = 0; i < j; i++) {
				line = lines[i];
				notEmpty = !line.trim().isEmpty();
				if (i > 0 && (i < j - 1 || notEmpty))
					sb.append('\n');
				if (notEmpty) {
					sb.append(line);
				}
			}
			return sb.toString();
		} else if (obj instanceof Map) {
			var map = (Map<String, Object>) obj;
			var es = map.entrySet();

			for (var entry : es) {
				map.put(entry.getKey(), cleanEmptyLines(entry.getValue()));
			}
		} else if (obj instanceof List) {
			int i = 0;
			var list = (List<Object>) obj;
			for (var item : list) {
				list.set(i++, cleanEmptyLines(item));
			}
		}
		return obj;
	}
}