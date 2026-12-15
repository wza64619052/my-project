package com.wb.common;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.concurrent.ConcurrentHashMap;

import com.wb.tool.DataSource;
import com.wb.util.DbUtil;
import com.wb.util.StringUtil;
import com.wb.util.SysUtil;

/**
 * Dictionary tool class.
 */
public class Dict {
	/** HashMap for caching dictionary data. */
	public static final ConcurrentHashMap<String, DictData> buffer = new ConcurrentHashMap<>();

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() throws Exception {
		Connection conn = null;
		Statement st = null;
		ResultSet rs = null;
		int types[], i, j;
		ResultSetMetaData meta;

		buffer.clear();
		try {
			conn = DataSource.getConnection();
			st = conn.createStatement();
			rs = st.executeQuery("select * from wb_dict");
			meta = rs.getMetaData();
			j = meta.getColumnCount();
			types = new int[j];
			for (i = 0; i < j; i++)
				types[i] = meta.getColumnType(i + 1);
			while (rs.next()) {
				updateData(rs, types);
			}
		} finally {
			SysUtil.close(rs);
			SysUtil.close(st);
			SysUtil.close(conn);
		}
	}

	/**
	 * Update the data in the current record of the result set to the cache.
	 * @param rs The result set.
	 * @param st The statement, null to create a new.
	 * @param types Field types, null to dynamic get.
	 */
	public static void updateData(ResultSet rs, int types[]) throws Exception {
		DictData dictData;
		String itemName, alias, groupName, items[];
		int i, j;

		if (types == null) {
			ResultSetMetaData meta = rs.getMetaData();
			j = meta.getColumnCount();
			types = new int[j];
			for (i = 0; i < j; i++)
				types[i] = meta.getColumnType(i + 1);
		}
		dictData = new DictData();
		itemName = rs.getString(2);
		dictData.text = rs.getString(3);
		alias = (String) DbUtil.getObject(rs, 4, types[3]);
		groupName = rs.getString(5);
		dictData.groupTitle = rs.getString(6);
		dictData.remark = rs.getString(7);
		dictData.editHidden = getBool(rs, 8);
		dictData.cname = rs.getString(9);
		dictData.maxLength = getInt(rs, 10);
		dictData.decimalCount = getInt(rs, 11);
		dictData.height = rs.getString(12);
		dictData.editType = rs.getString(13);
		dictData.hint = rs.getString(14);
		dictData.required = getBool(rs, 15);
		dictData.readonly = getBool(rs, 16);
		dictData.colspan = getInt(rs, 17);
		dictData.editFill = getBool(rs, 18);
		dictData.keyName = rs.getString(19);
		dictData.validateScript = (String) DbUtil.getObject(rs, 20, types[19]);
		dictData.editTags = (String) DbUtil.getObject(rs, 21, types[20]);
		dictData.displayHidden = getBool(rs, 22);
		dictData.displayWidth = rs.getString(23);
		dictData.displayFormat = rs.getString(24);
		dictData.displayType = rs.getString(25);
		dictData.autoWrap = rs.getString(26);
		dictData.checkBox = rs.getString(27);
		dictData.renderScript = (String) DbUtil.getObject(rs, 28, types[27]);
		dictData.columnTags = (String) DbUtil.getObject(rs, 29, types[28]);
		if (!StringUtil.isEmpty(groupName))
			itemName = groupName + "." + itemName;
		dictData.id = itemName;
		buffer.put(itemName, dictData);
		if (!StringUtil.isEmpty(alias)) {
			items = alias.split(",");
			j = items.length;
			for (i = 0; i < j; i++) {
				itemName = items[i].trim();
				if (!StringUtil.isEmpty(groupName))
					itemName = groupName + "." + itemName;
				if (!buffer.containsKey(itemName))
					buffer.put(itemName, dictData);

			}
		}
	}

	/**
	 * Gets the Boolean value of the specified index field in the result set.
	 * @param rs The result set.
	 * @param index Field index.
	 * @return The boolean value, null if returns SQL null.
	 */
	private static Boolean getBool(ResultSet rs, int index) throws Exception {
		Boolean result;

		result = rs.getInt(index) == 1;
		return rs.wasNull() ? null : result;
	}

	/**
	 * Gets the integer value of the specified index field in the result set.
	 * @param rs The result set.
	 * @param index Field index.
	 * @return The integer value, null if returns SQL null.
	 */
	private static Integer getInt(ResultSet rs, int index) throws Exception {
		int result;

		result = rs.getInt(index);
		return rs.wasNull() ? null : result;
	}

	/**
	 * Gets the dictionary data object for the specified item name.
	 * @param name Item name.
	 * @return Dictionary item, null if none was found.
	 */
	public static DictData findItem(String name) {
		return buffer.get(name);
	}
}