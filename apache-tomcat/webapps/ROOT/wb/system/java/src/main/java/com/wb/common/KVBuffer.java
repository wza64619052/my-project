package com.wb.common;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;

import com.wb.tool.DataSource;
import com.wb.util.SysUtil;

/**
 * Key value data buffer.
 */
public class KVBuffer {
	/**
	 * The HashMap to cache the Key value data.
	 */
	public static ConcurrentHashMap<String, HashMap<Object, String>> buffer;

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() throws Exception {
		Connection conn = null;
		Statement st = null;
		ResultSet rs = null;
		String k, v, keyName, preKeyName = null;
		int keyType;
		HashMap<Object, String> map = new HashMap<Object, String>();
		Object key;

		buffer = new ConcurrentHashMap<String, HashMap<Object, String>>();
		try {
			conn = DataSource.getConnection();
			st = conn.createStatement();
			rs = st.executeQuery(
					"select a.rid,a.map_k,a.map_v,b.key_name,b.key_type from wb_key a, wb_key_type b where a.rid=b.sid order by a.rid,a.map_k");
			while (rs.next()) {
				k = rs.getString(2);
				v = rs.getString(3);
				keyName = rs.getString(4);
				keyType = rs.getInt(5);
				if (preKeyName != null && !preKeyName.equals(keyName)) {
					buffer.put(preKeyName, map);
					map = new HashMap<Object, String>();
				}
				if (keyType == 1) {
					try {
						key = Integer.parseInt(k);
					} catch (Throwable e) {
						key = 0;
					}
				} else {
					key = k;
				}
				map.put(key, v);
				preKeyName = keyName;
			}
			if (preKeyName != null)
				buffer.put(preKeyName, map);
		} finally {
			SysUtil.close(rs);
			SysUtil.close(st);
			SysUtil.close(conn);
		}
	}

	/**
	 * Gets the value corresponding to the key in the key value data of the specified key name.
	 * @param keyName Key name.
	 * @param key Key.
	 * @return The value or null if none was found.
	 */
	public static String getValue(String keyName, Object key) {
		if (key == null)
			return null;
		HashMap<Object, String> map = buffer.get(keyName);

		if (map == null)
			return null;
		if (key instanceof Number)
			return map.get(((Number) key).intValue());
		else
			return map.get(key.toString());
	}
}