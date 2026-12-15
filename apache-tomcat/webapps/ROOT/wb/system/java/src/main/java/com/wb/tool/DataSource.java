package com.wb.tool;

import java.io.File;
import java.sql.Connection;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.dbcp2.BasicDataSource;
import org.json.JSONObject;

import com.wb.common.Base;
import com.wb.common.Config;
import com.wb.util.JsonUtil;
import com.wb.util.LogUtil;
import com.wb.util.StringUtil;

/**
 * DBCP data source, which is used to access the database connection pool.
 */
public class DataSource {
	/**
	 * The cached map.
	 */
	private static final ConcurrentHashMap<String, BasicDataSource> dataSourceMap = new ConcurrentHashMap<>();
	/**
	 * The default data source.
	 */
	public static volatile BasicDataSource defaultDataSource;

	/**
	 * Create data source from configuration file.
	 * @param file The configuration file.
	 */
	private static void createDataSource(File file) throws Exception {
		JSONObject jo = JsonUtil.readObject(file);
		Set<String> names = jo.keySet();

		for (String name : names) {
			setSource(name, jo.getJSONObject(name));
		}
	}

	/**
	 * Removes and closes the data source with the specified name.
	 * @param name Data source name.
	 */
	public static void removeSource(String name) throws Exception {
		var source = dataSourceMap.remove(name);
		if (source != null) {
			source.close();
			if (source == defaultDataSource) {
				defaultDataSource = null;
			}
		}
	}

	/**
	 * Sets the data source with the specified configuration content to the data source map.
	 * @param name Data source name.
	 * @param configs Configuration object.
	 */
	public static void setSource(String name, JSONObject configs) throws Exception {
		BasicDataSource oldSource, newSource = new BasicDataSource();
		Object value;
		String str;

		// docs see: http://commons.apache.org/proper/commons-dbcp/configuration.html
		// basic
		value = JsonUtil.opt(configs, "username");
		if (value != null)
			newSource.setUsername(value.toString());
		value = JsonUtil.opt(configs, "password");
		if (value != null) {
			str = value.toString();
			if (str.startsWith("$$:"))
				str = Encrypter.decrypt(str.substring(3), Config.key);
			newSource.setPassword(str);
		}
		value = JsonUtil.opt(configs, "url");
		if (value != null) {
			str = value.toString();
			//$$ represents wb folder
			str = StringUtil.replaceFirst(str, "$$", Base.pathText);
			newSource.setUrl(str);
		}
		value = JsonUtil.opt(configs, "driverClassName");
		if (value != null)
			newSource.setDriverClassName(value.toString());
		value = JsonUtil.opt(configs, "connectionProperties");
		if (value != null)
			newSource.setConnectionProperties(value.toString());

		// connection
		value = JsonUtil.opt(configs, "defaultAutoCommit");
		if (value != null)
			newSource.setDefaultAutoCommit(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "defaultReadOnly");
		if (value != null)
			newSource.setDefaultReadOnly(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "defaultTransactionIsolation");
		if (value != null)
			newSource.setDefaultTransactionIsolation(Integer.parseInt(value.toString()));
		value = JsonUtil.opt(configs, "defaultCatalog");
		if (value != null)
			newSource.setDefaultCatalog(value.toString());
		value = JsonUtil.opt(configs, "cacheState");
		if (value != null)
			newSource.setCacheState(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "defaultQueryTimeout");
		if (value != null)
			newSource.setDefaultQueryTimeout(Integer.parseInt(value.toString()));
		value = JsonUtil.opt(configs, "autoCommitOnReturn");
		if (value != null)
			newSource.setAutoCommitOnReturn(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "rollbackOnReturn");
		if (value != null)
			newSource.setRollbackOnReturn(Boolean.parseBoolean(value.toString()));

		// pool
		value = JsonUtil.opt(configs, "initialSize");
		if (value != null)
			newSource.setInitialSize(Integer.parseInt(value.toString()));
		value = JsonUtil.opt(configs, "maxTotal");
		if (value != null)
			newSource.setMaxTotal(Integer.parseInt(value.toString()));
		value = JsonUtil.opt(configs, "maxIdle");
		if (value != null)
			newSource.setMaxIdle(Integer.parseInt(value.toString()));
		value = JsonUtil.opt(configs, "minIdle");
		if (value != null)
			newSource.setMinIdle(Integer.parseInt(value.toString()));
		value = JsonUtil.opt(configs, "maxWaitMillis");
		if (value != null)
			newSource.setMaxWaitMillis(Long.parseLong(value.toString()));

		// validation
		value = JsonUtil.opt(configs, "validationQuery");
		if (value != null)
			newSource.setValidationQuery(value.toString());
		value = JsonUtil.opt(configs, "validationQueryTimeout");
		if (value != null)
			newSource.setValidationQueryTimeout(Integer.parseInt(value.toString()));
		value = JsonUtil.opt(configs, "testOnCreate");
		if (value != null)
			newSource.setTestOnCreate(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "testOnBorrow");
		if (value != null)
			newSource.setTestOnBorrow(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "testOnReturn");
		if (value != null)
			newSource.setTestOnReturn(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "testWhileIdle");
		if (value != null)
			newSource.setTestWhileIdle(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "timeBetweenEvictionRunsMillis");
		if (value != null)
			newSource.setTimeBetweenEvictionRunsMillis(Long.parseLong(value.toString()));
		value = JsonUtil.opt(configs, "numTestsPerEvictionRun");
		if (value != null)
			newSource.setNumTestsPerEvictionRun(Integer.parseInt(value.toString()));
		value = JsonUtil.opt(configs, "minEvictableIdleTimeMillis");
		if (value != null)
			newSource.setMinEvictableIdleTimeMillis(Long.parseLong(value.toString()));
		value = JsonUtil.opt(configs, "softMinEvictableIdleTimeMillis");
		if (value != null)
			newSource.setSoftMinEvictableIdleTimeMillis(Long.parseLong(value.toString()));
		value = JsonUtil.opt(configs, "maxConnLifetimeMillis");
		if (value != null)
			newSource.setMaxConnLifetimeMillis(Long.parseLong(value.toString()));
		value = JsonUtil.opt(configs, "logExpiredConnections");
		if (value != null)
			newSource.setLogExpiredConnections(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "connectionInitSqls");
		if (value != null)
			newSource.setConnectionInitSqls(Arrays.asList(value.toString().split(";")));
		value = JsonUtil.opt(configs, "lifo");
		if (value != null)
			newSource.setLifo(Boolean.parseBoolean(value.toString()));

		// others
		value = JsonUtil.opt(configs, "poolPreparedStatements");
		if (value != null)
			newSource.setPoolPreparedStatements(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "maxOpenPreparedStatements");
		if (value != null)
			newSource.setMaxOpenPreparedStatements(Integer.parseInt(value.toString()));
		value = JsonUtil.opt(configs, "accessToUnderlyingConnectionAllowed");
		if (value != null)
			newSource.setAccessToUnderlyingConnectionAllowed(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "removeAbandonedOnMaintenance");
		if (value != null)
			newSource.setRemoveAbandonedOnMaintenance(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "removeAbandonedOnBorrow");
		if (value != null)
			newSource.setRemoveAbandonedOnBorrow(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "removeAbandonedTimeout");
		if (value != null)
			newSource.setRemoveAbandonedTimeout(Integer.parseInt(value.toString()));
		value = JsonUtil.opt(configs, "logAbandoned");
		if (value != null)
			newSource.setLogAbandoned(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "abandonedUsageTracking");
		if (value != null)
			newSource.setAbandonedUsageTracking(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "fastFailValidation");
		if (value != null)
			newSource.setFastFailValidation(Boolean.parseBoolean(value.toString()));
		value = JsonUtil.opt(configs, "disconnectionSqlCodes");
		if (value != null)
			newSource.setDisconnectionSqlCodes(Arrays.asList(value.toString().split(";")));
		value = JsonUtil.opt(configs, "jmxName");
		if (value != null)
			newSource.setJmxName(value.toString());
		oldSource = dataSourceMap.put(name, newSource);
		if (oldSource != null) {
			try {
				oldSource.close();
			} catch (Exception e) {
				LogUtil.except(e);
			}
		}
	}

	/**
	 * Gets the data source of the specified name.
	 * @param name Data source name.
	 * @return Data source.
	 */
	public static BasicDataSource getSource(String name) throws Exception {
		return dataSourceMap.get(name);
	}

	/**
	 * Gets a new database connection of the specified name in the database connection pool.
	 * @param name Data source name.
	 * @return Database connection.
	 */
	public static Connection getConnection(String name) throws Exception {
		if (StringUtil.isEmpty(name) || Config.defaultSource.equals(name)) {
			return defaultDataSource.getConnection();
		} else {
			BasicDataSource ds = dataSourceMap.get(name);
			if (ds == null)
				throw new RuntimeException("Data source \"" + name + "\" not found.");
			return ds.getConnection();
		}
	}

	/**
	 * Gets the database connection to the default data source in the database connection pool.
	 * @return Database connection.
	 */
	public static Connection getConnection() throws Exception {
		return defaultDataSource.getConnection();
	}

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() {
		try {
			String osName = System.getProperty("os.name").toLowerCase();
			String logFile = osName.contains("win") ? "NUL" : "/dev/null";
			System.setProperty("derby.stream.error.file", logFile);
			closeAll();
			createDataSource(new File(Base.systemPath, "db/source.json"));
			defaultDataSource = dataSourceMap.get(Config.defaultSource);
		} catch (Throwable e) {
			throw new RuntimeException(e);
		}
	}

	/**
	 * Close all resources.
	 */
	public static synchronized void closeAll() {
		if (dataSourceMap != null && !dataSourceMap.isEmpty()) {
			for (var ds : dataSourceMap.values()) {
				if (ds != null) {
					try {
						ds.close();
					} catch (Exception e) {
						LogUtil.except(e);
					}
				}
			}
			dataSourceMap.clear();
		}
		defaultDataSource = null;
	}
}
