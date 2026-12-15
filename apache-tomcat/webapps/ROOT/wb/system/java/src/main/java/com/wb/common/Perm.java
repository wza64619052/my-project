package com.wb.common;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.ConcurrentHashMap;

import com.wb.tool.DataSource;
import com.wb.util.StringUtil;
import com.wb.util.SysUtil;
import com.wb.util.WebUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Permission Manager.
 */
public class Perm {
	/** Permission Data Cache. */
	public static final ConcurrentHashMap<String, Boolean> buffer = new ConcurrentHashMap<>();

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() throws Exception {
		Connection conn = null;
		Statement st = null;
		ResultSet rs = null;

		buffer.clear();
		try {
			conn = DataSource.getConnection();
			st = conn.createStatement();
			rs = st.executeQuery("select module_path,role_id from wb_perm");
			while (rs.next()) {
				buffer.put(rs.getString(1) + "|" + rs.getString(2), true);
			}
		} finally {
			SysUtil.close(rs);
			SysUtil.close(st);
			SysUtil.close(conn);
		}
	}

	/**
	 * Add a role with the specified module path to the permission cache.
	 * @param modulePath Module path.
	 * @param roleId Role id.
	 */
	public static void put(String modulePath, String roleId) {
		buffer.put(modulePath + "|" + roleId, true);
	}

	/**
	 * Remove the role of the specified module path from the cache.
	 * @param modulePath Module path.
	 * @param roleId Role id.
	 */
	public static void remove(String modulePath, String roleId) {
		buffer.remove(modulePath + "|" + roleId);
	}

	/**
	 * Determine whether the specified role can access the specified module. The "admin" role directly
	 * returns true.This function ignores whether the module needs login, and only determines whether
	 * the permission to access is set.
	 * @param path Module file relative path.
	 * @param roleId Role id.
	 * @return true allows access, false prohibits access.
	 */
	public static boolean permit(String path, String roleId) {
		if (path == null)
			throw new NullPointerException("Module path is null.");
		if (StringUtil.isEmpty(roleId))
			return false;
		if ("admin".equals(roleId))
			return true;
		return buffer.get(path.substring(0, path.length() - 4) + "|" + roleId) != null;
	}

	/**
	 * Determine whether the specified role list can access the specified module. The "admin" role
	 * directly returns true.
	 * @param path Module file relative path.
	 * @param roleList The role list.
	 * @return true allows access, false prohibits access.
	 */
	public static boolean permit(String path, String[] roleList) {
		if (path == null || roleList == null) {
			return permit(path, (String) null); // for show exception
		} else {
			int i, j = roleList.length;
			for (i = 0; i < j; i++) {
				if (permit(path, roleList[i]))
					return true;
			}
			return false;
		}
	}

	/**
	 * Determine whether the user of the specified session can access the specified module.
	 * @param path Module file relative path.
	 * @param session Http session.
	 * @return true allows access, false prohibits access.
	 */
	public static boolean permit(String path, HttpSession session) {
		if (!WebUtil.isLogined(session))
			return false;
		else
			return permit(path, (String[]) session.getAttribute("sys.roles"));
	}

	/**
	 * Determine whether the user of the specified request can access the specified module.
	 * @param path Module file relative path.
	 * @param request Http request.
	 * @return true allows access, false prohibits access.
	 */
	public static boolean permit(String path, HttpServletRequest request) {
		return permit(path, request.getSession(false));
	}
}
