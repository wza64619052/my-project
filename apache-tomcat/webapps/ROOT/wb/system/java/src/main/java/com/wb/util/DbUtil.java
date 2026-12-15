package com.wb.util;

import java.io.Reader;
import java.sql.Clob;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Types;

import org.apache.commons.io.IOUtils;

import com.wb.common.Config;

/**
 * Database utilities.
 */
public class DbUtil {
	/** Predefined SQL type and name list. */
	public static final Object[][] sqlTypes = { { "BIT", Types.BIT }, { "TINYINT", Types.TINYINT },
			{ "SMALLINT", Types.SMALLINT }, { "INTEGER", Types.INTEGER }, { "INT", Types.INTEGER },
			{ "BIGINT", Types.BIGINT }, { "FLOAT", Types.FLOAT }, { "REAL", Types.REAL },
			{ "DOUBLE", Types.DOUBLE }, { "NUMERIC", Types.NUMERIC }, { "DECIMAL", Types.DECIMAL },
			{ "CHAR", Types.CHAR }, { "VARCHAR", Types.VARCHAR }, { "LONGVARCHAR", Types.LONGVARCHAR },
			{ "DATE", Types.DATE }, { "TIME", Types.TIME }, { "TIMESTAMP", Types.TIMESTAMP },
			{ "BINARY", Types.BINARY }, { "VARBINARY", Types.VARBINARY },
			{ "LONGVARBINARY", Types.LONGVARBINARY }, { "NULL", Types.NULL }, { "OTHER", Types.OTHER },
			{ "JAVA_OBJECT", Types.JAVA_OBJECT }, { "OBJECT", Types.JAVA_OBJECT },
			{ "DISTINCT", Types.DISTINCT }, { "STRUCT", Types.STRUCT }, { "ARRAY", Types.ARRAY },
			{ "BLOB", Types.BLOB }, { "CLOB", Types.CLOB }, { "REF", Types.REF },
			{ "DATALINK", Types.DATALINK }, { "BOOLEAN", Types.BOOLEAN }, { "ROWID", Types.ROWID },
			{ "NCHAR", Types.NCHAR }, { "NVARCHAR", Types.NVARCHAR }, { "LONGNVARCHAR", Types.LONGNVARCHAR },
			{ "NCLOB", Types.NCLOB }, { "SQLXML", Types.SQLXML }, { "REF_CURSOR", Types.REF_CURSOR },
			{ "CURSOR", Types.REF_CURSOR }, { "TWT", Types.TIME_WITH_TIMEZONE },
			{ "TSWT", Types.TIMESTAMP_WITH_TIMEZONE } };

	/**
	 * Determines whether the specified field type can be used for the Where sql.
	 * @param type Field type.
	 * @param precision Field precision.
	 * @return true is available, false is not available.
	 */
	public static boolean fitWhereField(int type, int precision) {
		switch (type) {
		case Types.BIT:
		case Types.TINYINT:
		case Types.SMALLINT:
		case Types.INTEGER:
		case Types.BIGINT:
		case Types.BOOLEAN:
		case Types.TIME:
		case Types.TIME_WITH_TIMEZONE:
		case Types.DATE:
		case Types.TIMESTAMP:
		case Types.TIMESTAMP_WITH_TIMEZONE:
		case Types.NUMERIC:
		case Types.DECIMAL:
		case Types.FLOAT:
		case Types.DOUBLE:
		case Types.REAL:
			return true;
		case Types.CHAR:
		case Types.NCHAR:
		case Types.VARCHAR:
		case Types.NVARCHAR:
		case Types.LONGVARCHAR:
		case Types.LONGNVARCHAR:
			return precision < 500;
		}
		return false;
	}

	/**
	 * Gets the field type number based on the field type name. If the type name is an integer,
	 * the integer is returned directly.
	 * @param name Field type name.
	 * @return The field type number. If not found, an exception is thrown.
	 */
	public static Integer getFieldType(String name) {
		int i, j = sqlTypes.length;

		for (i = 0; i < j; i++)
			if (name.equalsIgnoreCase((String) sqlTypes[i][0]))
				return (Integer) (sqlTypes[i][1]);
		if (StringUtil.isInteger(name))
			return Integer.parseInt(name);
		throw new RuntimeException("Invalid field type \"" + name + "\".");
	}

	/**
	 * Get the field type name based on the field type number. If no name is found, type is returned.
	 * @param type The field type number.
	 * @return Field type name.
	 */
	public static String getTypeName(int type) {
		int i, j = sqlTypes.length;

		for (i = 0; i < j; i++)
			if (type == (Integer) sqlTypes[i][1])
				return ((String) (sqlTypes[i][0])).toLowerCase();
		return Integer.toString(type);
	}

	/**
	 * Gets the field name of the specified column for the resultset metadata. Field name case
	 * is converted according to the settings.
	 * @param meta The meta data.
	 * @param column The column index.
	 * @return The field name.
	 */
	public static String getFieldName(ResultSetMetaData meta, int column) throws Exception {
		return lowercase(meta.getColumnLabel(column));
	}

	/**
	 * Converts the specified name to lowercase according to the settings. Field names that starts
	 * with "#" will return directly the name after "#".
	 * @param name The name to converted.
	 * @return The converted name.
	 */
	public static String lowercase(String name) {
		if (name == null)
			return null;
		if (name.startsWith("#"))
			return name.substring(1);
		else if (Config.lowercase)
			return name.toLowerCase();
		else
			return name;
	}

	/**
	 * Determines whether the specified field type is numeric.
	 * @param type Field type.
	 * @return true numeric type, false non numeric type.
	 */
	public static boolean isNumericType(int type) {
		switch (type) {
		case Types.BIT:
		case Types.BOOLEAN:
		case Types.INTEGER:
		case Types.TINYINT:
		case Types.SMALLINT:
		case Types.BIGINT:
		case Types.REAL:
		case Types.FLOAT:
		case Types.DOUBLE:
		case Types.DECIMAL:
		case Types.NUMERIC:
			return true;
		default:
			return false;
		}
	}

	/**
	 * Gets the value of the ResultSet field for the specified index number.
	 * @param rs The ResultSet.
	 * @param index Field index. The index is 1 based.
	 * @return The field value.
	 */
	public static Object getObject(ResultSet rs, int index, int type) throws Exception {
		Object value;

		switch (type) {
		case Types.CHAR:
		case Types.VARCHAR:
			value = rs.getString(index);
			break;
		case Types.NCHAR:
		case Types.NVARCHAR:
			value = rs.getNString(index);
			break;
		case Types.INTEGER:
			value = rs.getInt(index);
			break;
		case Types.TINYINT:
			value = rs.getByte(index);
			break;
		case Types.SMALLINT:
			value = rs.getShort(index);
			break;
		case Types.BIGINT:
			value = rs.getLong(index);
			break;
		case Types.REAL:
		case Types.FLOAT:
			value = rs.getFloat(index);
			break;
		case Types.DOUBLE:
		case Types.DECIMAL:
		case Types.NUMERIC:
			value = rs.getDouble(index);
			break;
		case Types.TIMESTAMP:
			try {
				//getTimestamp may cause error
				value = rs.getTimestamp(index);
			} catch (Exception e) {
				value = DateUtil.strToDate(rs.getString(index));
			}
			break;
		case Types.DATE:
			value = rs.getDate(index);
			break;
		case Types.TIME:
			value = rs.getTime(index);
			break;
		case Types.BOOLEAN:
		case Types.BIT:
			value = rs.getBoolean(index);
			break;
		case Types.LONGVARCHAR:
			value = readText(rs.getCharacterStream(index));
			break;
		case Types.LONGNVARCHAR:
			value = readText(rs.getNCharacterStream(index));
			break;
		case Types.CLOB:
			value = readClob(rs.getClob(index));
			break;
		case Types.NCLOB:
			value = readClob(rs.getNClob(index));
			break;
		default:
			value = rs.getObject(index);
		}
		return rs.wasNull() ? null : value;
	}

	/**
	 * Read the string in Clob and close Clob.
	 * @param clob Clob value.
	 * @return String value or null.
	 */
	private static String readClob(Clob clob) throws Exception {
		if (clob == null)
			return null;
		return readText(clob.getCharacterStream());
	}

	/**
	 * Read the string in the reader and close the reader.
	 * @param reader String reader.
	 * @return String value or null.
	 */
	private static String readText(Reader reader) throws Exception {
		if (reader == null)
			return null;
		String value;
		try {
			value = IOUtils.toString(reader);
		} finally {
			reader.close();
		}
		return value;
	}
}