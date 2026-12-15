package com.wb.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.apache.commons.io.IOUtils;
import org.json.JSONObject;

/**
 * String utilities.
 */
public class StringUtil {
	/**
	 * Compares string1 to string2, ignoring case considerations, determine whether the two strings are equal. 
	 * @param string1 Compared string1.
	 * @param string2 Compared string2.
	 * @return The result. Returns true if both strings are null.
	 * @see com.wb.util.StringUtil#isEqual(String, String)
	 */
	public static boolean isSame(String string1, String string2) {
		if (string1 != null)
			return string1.equalsIgnoreCase(string2);
		else if (string2 != null)
			return string2.equalsIgnoreCase(string1);
		else
			return true;
	}

	/**
	 * Compares string1 to string2, case sensitive, determine whether the two strings are equal. 
	 * @param string1 Compared string1.
	 * @param string2 Compared string2.
	 * @return The result. Returns true if both strings are null.
	 * @see com.wb.util.StringUtil#isSame(String, String)
	 */
	public static boolean isEqual(String string1, String string2) {
		if (string1 != null)
			return string1.equals(string2);
		else if (string2 != null)
			return string2.equals(string1);
		else
			return true;
	}

	/**
	 * Splits a string by the specified delimiter and returns an array of separated strings.
	 * @param string A string to be separated.
	 * @param separator String separator.
	 * @return An array of separated strings.
	 * @see com.wb.util.StringUtil#split(String, char)
	 * @see java.lang.String#split(String)
	 */
	public static String[] split(String string, String separator) {
		return split(string, separator, false);
	}

	/**
	 * Splits a string by the specified delimiter and returns an array of separated strings.
	 * @param string A string to be separated.
	 * @param separator String separator.
	 * @param trim Whether to trim each separated string.
	 * @return An array of separated strings.
	 * @see com.wb.util.StringUtil#split(String, char, boolean)
	 * @see java.lang.String#split(String)
	 */
	public static String[] split(String string, String separator, boolean trim) {
		int pos = 0, oldPos = 0, index = 0, separatorLen = separator.length();
		ArrayList<Integer> posData = new ArrayList<Integer>();
		if (string == null)
			string = "";
		while ((pos = string.indexOf(separator, pos)) != -1) {
			posData.add(pos);
			pos += separatorLen;
		}
		posData.add(string.length());
		String[] result = new String[posData.size()];
		for (int p : posData) {
			if (trim)
				result[index] = string.substring(oldPos, p).trim();
			else
				result[index] = string.substring(oldPos, p);
			oldPos = p + separatorLen;
			index++;
		}
		return result;
	}

	/**
	 * Splits a string by the specified delimiter and returns an array of separated strings.
	 * @param string A string to be separated.
	 * @param separator Char separator.
	 * @return An array of separated strings.
	 * @see com.wb.util.StringUtil#split(String, String)
	 * @see java.lang.String#split(String)
	 */
	public static String[] split(String string, char separator) {
		return split(string, separator, false);
	}

	/**
	 * Splits a string by the specified delimiter and returns an array of separated strings.
	 * @param string A string to be separated.
	 * @param separator Char separator.
	 * @param trim Whether to trim each separated string.
	 * @return An array of separated strings.
	 * @see com.wb.util.StringUtil#split(String, String, boolean)
	 * @see java.lang.String#split(String)
	 */
	public static String[] split(String string, char separator, boolean trim) {
		int pos = 0, oldPos = 0, index = 0;
		ArrayList<Integer> posData = new ArrayList<Integer>();
		if (string == null)
			string = "";
		while ((pos = string.indexOf(separator, pos)) != -1) {
			posData.add(pos);
			pos++;
		}
		posData.add(string.length());
		String[] result = new String[posData.size()];
		for (int p : posData) {
			if (trim)
				result[index] = string.substring(oldPos, p).trim();
			else
				result[index] = string.substring(oldPos, p);
			oldPos = p + 1;
			index++;
		}
		return result;
	}

	/**
	 * Determines whether the specified string is empty, and an empty string means that the value is
	 * null or the length is 0.
	 * @param string The string to check.
	 * @return true is empty, false is not empty.
	 */
	public static boolean isEmpty(String string) {
		return string == null || string.length() == 0;
	}

	/**
	 * Gets the omitted text of the string, if the string is longer than the specified length,
	 * the "..." will be omitted to display, otherwise the original string will be returned directly.
	 * @param string The string to be omitted.
	 * @param length The max length.
	 * @return Omitted text.
	 */
	public static String ellipsis(String string, int length) {
		if (string.length() > length)
			return string.substring(0, length - 3) + "...";
		return string;
	}

	/**
	 * Replace all oldString with newString in a string.
	 * @param string The string to be replaced.
	 * @param oldString The old string.
	 * @param newString The new string.
	 * @return The replaced string.
	 * @see java.lang.String#replaceAll(String, String)
	 */
	public static String replaceAll(String string, String oldString, String newString) {
		return doReplace(string, oldString, newString, true);
	}

	/**
	 * Replace the first specified oldstring with newString in a string.
	 * @param string The string to be replaced.
	 * @param oldString The old string.
	 * @param newString The new string.
	 * @return The replaced string.
	 * @see java.lang.String#replaceFirst(String, String)
	 */
	public static String replaceFirst(String string, String oldString, String newString) {
		return doReplace(string, oldString, newString, false);
	}

	/**
	 * Replace the specified oldstring with newString in a string.
	 * @param string The string to be replaced.
	 * @param oldString The old string.
	 * @param newString The new string.
	 * @param isAll Whether to replace all.
	 * @return The replaced string.
	 */
	private static String doReplace(String string, String oldString, String newString, boolean isAll) {
		int index = string.indexOf(oldString);
		if (index == -1)
			return string;
		int start = 0, len = oldString.length();
		if (len == 0)
			return string;
		StringBuilder buffer = new StringBuilder(string.length());
		do {
			buffer.append(string.substring(start, index));
			buffer.append(newString);
			start = index + len;
			if (!isAll)
				break;
			index = string.indexOf(oldString, start);
		} while (index != -1);
		buffer.append(string.substring(start));
		return buffer.toString();
	}

	/**
	 * If the specified string is null, an empty string is returned; otherwise, the string itself is returned.
	 * @param string The string to opt.
	 * @return The result.
	 */
	public static String opt(String string) {
		return string == null ? "" : string;
	}

	/**
	 * Quote the specified string.
	 * @param string The string to quote.
	 * @return The quoted string.
	 */
	public static String quote(String string) {
		return quote(string, false);
	}

	/**
	 * Quote the specified string.
	 * @param string The string to quote.
	 * @param noQuote Whether not to add quotation marks.
	 * @return The quoted string.
	 */
	public static String quote(String string, boolean noQuote) {
		int i, len;
		if (string == null || (len = string.length()) == 0)
			return noQuote ? "" : "\"\"";
		char lastChar, curChar = 0;
		String str;
		StringBuilder sb = new StringBuilder(len + 10);

		if (!noQuote)
			sb.append('"');
		for (i = 0; i < len; i++) {
			lastChar = curChar;
			curChar = string.charAt(i);
			switch (curChar) {
			case '\\':
			case '"':
				sb.append('\\');
				sb.append(curChar);
				break;
			case '/':
				if (lastChar == '<')
					sb.append('\\');
				sb.append(curChar);
				break;
			case '\b':
				sb.append("\\b");
				break;
			case '\t':
				sb.append("\\t");
				break;
			case '\n':
				sb.append("\\n");
				break;
			case '\f':
				sb.append("\\f");
				break;
			case '\r':
				sb.append("\\r");
				break;
			default:
				if (curChar < ' ' || (curChar >= '\u0080' && curChar < '\u00a0')
						|| (curChar >= '\u2000' && curChar < '\u2100')) {
					sb.append("\\u");
					str = Integer.toHexString(curChar);
					sb.append("0000", 0, 4 - str.length());
					sb.append(str);
				} else
					sb.append(curChar);
			}
		}
		if (!noQuote)
			sb.append('"');
		return sb.toString();
	}

	/**
	 * Returns the first non-empty string, or an empty string if all are empty.
	 * @param string The string list to select.
	 * @return The result.
	 */
	public static String select(String... string) {
		for (String s : string)
			if (!isEmpty(s))
				return s;
		return "";
	}

	/**
	 * Gets the sub string before "=" in the string. If "=" is not found, the entire string is returned.
	 * @param string The string.
	 * @return The result.
	 */
	public static String getNamePart(String string) {
		return getNamePart(string, '=');
	}

	/**
	 * Gets the sub string after "=" in the string. If "=" is not found, the empty string is returned.
	 * @param string The string.
	 * @return The result.
	 */
	public static String getValuePart(String string) {
		return getValuePart(string, '=');
	}

	/**
	 * Gets the sub string before the specified separator in the string. If "=" is not found, the entire
	 * string is returned.
	 * @param string The string.
	 * @param separator The separator.
	 * @return The result.
	 */
	public static String getNamePart(String string, char separator) {
		if (string == null)
			return "";
		int index = string.indexOf(separator);

		if (index == -1)
			return string;
		else
			return string.substring(0, index);
	}

	/**
	* Checks if the given map contains the specified key, ignoring case.
	*
	* @param map the map to check, must not be null
	* @param key the key whose presence in this map is to be tested
	* @return {@code true} if this map contains a key that matches the 
	*         specified key ignoring case, {@code false} otherwise
	*/
	public static boolean hasKey(Map<String, ?> map, String key) {
		for (String k : map.keySet()) {
			if (k.equalsIgnoreCase(key)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Gets the sub string after the specified separator in the string. If "=" is not found, the empty
	 * string is returned.
	 * @param string The string.
	 * @param separator The separator.
	 * @return The result.
	 */
	public static String getValuePart(String string, char separator) {
		if (string == null)
			return "";
		int index = string.indexOf(separator);

		if (index == -1)
			return "";
		else
			return string.substring(index + 1);
	}

	/**
	 * Concatenates each string in the array, separated by the specified delimiter. If string is empty,
	 * this string is excluded.
	 * @param strings The string list to be concatenated.
	 * @param splitter The splitter.
	 * @return The concatenated string.
	 */
	public static String join(String[] strings, String splitter) {
		StringBuilder buf = new StringBuilder();
		boolean added = false;

		for (String s : strings) {
			if (StringUtil.isEmpty(s))
				continue;
			if (added)
				buf.append(splitter);
			else
				added = true;
			buf.append(s);
		}
		return buf.toString();
	}

	/**
	 * <p>Returns padding using the specified delimiter repeated
	 * to a given length.</p>
	 *
	 * <pre>
	 * StringUtil.repeat("ab", 0)  = ""
	 * StringUtil.repeat("ab", 3)  = "ababab"
	 * StringUtil.repeat("ab", -2) = ""
	 * </pre>
	 *
	 * @param string  String to repeat
	 * @param repeat  number of times to repeat char, negative treated as zero.
	 * @return String with repeated string.
	 */
	public static String repeat(String string, int repeat) {
		if (repeat < 1)
			return "";
		StringBuilder buf = new StringBuilder();
		int i;

		for (i = 0; i < repeat; i++) {
			buf.append(string);
		}
		return buf.toString();
	}

	/**
	 * Find the specified item in the list.
	 * @param list Searched list.
	 * @param item Find item.
	 * @return The index position 0 based, returns -1 if not found.
	 */
	public static int indexOf(String list[], String item) {
		int i = 0;
		for (var s : list) {
			if (item.equals(s))
				return i;
			i++;
		}
		return -1;
	}

	/**
	 * Parse a string value to the boolean value. Ignore case of 'false', '0', 'f' is false, otherwise
	 * is true.
	 * @param value A string value to be parsed.
	 * @return The boolean value.
	 */
	public static boolean parseBoolean(String value) {
		return !"false".equalsIgnoreCase(value) && !"0".equals(value) && !"f".equalsIgnoreCase(value);
	}

	/**
	 * Gets the nth occurrence of the specified substring in the string.
	 * @param str The string to search.
	 * @param subStr The sub string to search.
	 * @param n Sub string appear in order, with 1 for the first time, and negative numbers indicating
	 * reverse order. 0 will return -1 directly.
	 * @return The position, 0 indicates the first, -1 indicates not found.
	 */
	public static int timesIndexOf(String str, String subStr, int n) {
		if (n == 0)
			return -1;
		int i, pos, len = subStr.length();
		boolean negative = n < 0;

		n = Math.abs(n);
		if (negative)
			pos = str.length() + len - 1;
		else
			pos = -len;
		for (i = 0; i < n; i++) {
			if (negative)
				pos = str.lastIndexOf(subStr, pos - len);
			else
				pos = str.indexOf(subStr, pos + len);
			if (pos == -1)
				return pos;
		}
		if (pos < -1)
			pos = -1;
		return pos;
	}

	/**
	 * Converts a byte array to a string represented in base 16.
	 * @param bytes The byte array to convert.
	 * @return The converted string.
	 */
	public static String toHex(byte[] bytes) {
		String hex;
		StringBuilder builder = new StringBuilder();

		for (byte b : bytes) {
			hex = Integer.toHexString(b & 0xFF);
			if (hex.length() == 1)
				builder.append('0');
			builder.append(hex);
		}
		return builder.toString();
	}

	/**
	 * Format numbers in the specified format.
	 * @param value The number to be formatted.
	 * @return Formatted text.
	 */
	public static String formatNumber(double value, String format) {
		DecimalFormat df;

		df = new DecimalFormat(format);
		df.setRoundingMode(RoundingMode.HALF_UP);
		return df.format(value);
	}

	/**
	 * Encodes a field value according to RFC 4180 CSV format rules.
	 * @param value The value to encode.
	 * @return Encoded value.
	 */
	public static String encodeCSV(String value) {
		if (isEmpty(value)) {
			return "";
		}
		if (!(value.indexOf('"') > -1 || value.indexOf(',') > -1 || value.indexOf('\n') > -1
				|| value.indexOf('\r') > -1 || value.startsWith(" ") || value.endsWith(" "))) {
			return value;
		}
		int i, j = value.length();
		char c;
		StringBuilder sb = new StringBuilder(j + 2);

		sb.append('"');
		for (i = 0; i < j; i++) {
			c = value.charAt(i);
			if (c == '"') {
				sb.append("\"\"");
			} else {
				sb.append(c);
			}
		}
		sb.append('"');
		return sb.toString();
	}

	/**
	 * Decodes a field value according to RFC 4180 CSV format rules.
	 * @param value The value to decode.
	 * @return Decoded value.
	 */
	public static String decodeCSV(String value) {
		if (isEmpty(value)) {
			return "";
		}
		if (value.indexOf('"') == -1)
			return value;
		int i, len = value.length();
		char c;
		StringBuilder decoded = new StringBuilder(len - 2);

		len--;
		for (i = 1; i < len; i++) {
			c = value.charAt(i);
			if (c == '"' && value.charAt(i + 1) == '"') {
				i++;
			}
			decoded.append(c);
		}
		return decoded.toString();
	}

	/**
	 * Reads a complete CSV logical line and gets all field values from reader according to RFC 4180 CSV format rules.
	 * @param reader BufferedReader instance for CSV file reading.
	 * @return Decoded fields, or {@code null} to indicate end of data.
	 */
	public static List<String> readCsvLine(BufferedReader reader) throws IOException {
		StringBuilder field = new StringBuilder(32);
		String line;
		boolean inQuotes = false;
		int i, j;
		char c, delimiter = ',';
		List<String> fields = null;

		while ((line = reader.readLine()) != null) {
			if (fields == null)
				fields = new ArrayList<>(10);
			else
				field.append('\n');
			j = line.length();
			for (i = 0; i < j; i++) {
				c = line.charAt(i);
				if (c == '"') {
					if (inQuotes) {
						if (i + 1 < j && line.charAt(i + 1) == '"') {
							field.append(c);
							i++;
						} else {
							inQuotes = false;
						}
					} else {
						inQuotes = true;
					}
				} else if (c == delimiter && !inQuotes) {
					fields.add(field.toString());
					field.setLength(0);
				} else {
					field.append(c);
				}

			}
			if (!inQuotes) {
				return fields;
			}
		}
		return fields;
	}

	/**
	 * Converts the text of the specified string to a single-line string. Carriage returns, line feeds, 
	 * and tabs in the text are replaced with spaces.
	 * @param string The text to be converted.
	 * @return Converted single-line string.
	 */
	public static String toLine(String string) {
		int i, len = string.length();
		if (len == 0)
			return "";
		StringBuilder buffer = new StringBuilder();
		char c;
		for (i = 0; i < len; i++) {
			c = string.charAt(i);
			switch (c) {
			case '\n':
			case '\r':
			case '\t':
				buffer.append(' ');
				break;
			default:
				buffer.append(c);
			}
		}
		return buffer.toString();
	}

	/**
	 * Encode the stream with Base64, and the stream will be closed automatically.
	 * @param stream The stream to encode.
	 * @return Base64 string.
	 */
	public static String encodeBase64(InputStream stream) throws Exception {
		try (stream) {
			return new String(Base64.getEncoder().encode(IOUtils.toByteArray(stream)),
					StandardCharsets.UTF_8);
		}
	}

	/**
	 * Encode the bytes with Base64.
	 * @param bytes The bytes to encode.
	 * @return Base64 string.
	 */
	public static String encodeBase64(byte[] bytes) throws Exception {
		return new String(Base64.getEncoder().encode(bytes), StandardCharsets.UTF_8);
	}

	/**
	 * Encode text in "utf-8" to Base64.
	 * @param text The text to be encode.
	 * @return Baes64 string.
	 */
	public static String encodeBase64(String text) throws Exception {
		return new String(Base64.getEncoder().encode(text.getBytes(StandardCharsets.UTF_8)),
				StandardCharsets.UTF_8);
	}

	/**
	 * Decode Base64 text to bytes.
	 * @param text The text to decode.
	 * @return The bytes.
	 */
	public static byte[] decodeBase64(String text) throws Exception {
		return Base64.getDecoder().decode(text);
	}

	/**
	 * Decode Base64 text to string in "utf-8".
	 * @param text The text to decode.
	 * @return The string.
	 */
	public static String decodeBase64Text(String text) throws Exception {
		return new String(Base64.getDecoder().decode(text), StandardCharsets.UTF_8);
	}

	/**
	 * Method getBytes mapping for serverScript.
	 */
	public static byte[] getBytes(String str, String charset) throws Exception {
		return str.getBytes(charset);
	}

	/**
	 * Method codePointBefore mapping for serverScript.
	 */
	public static int codePointBefore(String str, int index) {
		return str.codePointBefore(index);
	}

	/**
	 * Method codePointCount mapping for serverScript.
	 */
	public static int codePointCount(String str, int beginIndex, int endIndex) {
		return str.codePointCount(beginIndex, endIndex);
	}

	/**
	 * Method chars mapping for serverScript.
	 */
	public static IntStream chars(String str) {
		return str.chars();
	}

	/**
	 * Method codePoints mapping for serverScript.
	 */
	public static IntStream codePoints(String str) {
		return str.codePoints();
	}

	/**
	 * Validates that a value is numeric.
	 * @param string The value.
	 * @param floatPoint Whether to allow the programmcal floating-point symbol ".".
	 * @return The result.
	 */
	public static boolean isNumber(String string, boolean floatPoint) {
		if (string == null)
			return false;
		int i, j = string.length();
		char ch;
		boolean hasDot = false, hasNum = false;

		if (j == 0)
			return false;
		for (i = 0; i < j; i++) {
			ch = string.charAt(i);
			if (floatPoint) {
				if (ch == '.') {
					if (hasDot)
						return false;
					else {
						hasDot = true;
						continue;
					}
				}
			}
			if (ch < '0' || ch > '9') {
				if (i != 0 || ch != '-')
					return false;
			} else if (!hasNum)
				hasNum = true;
		}
		return hasNum;
	}

	/**
	 * Determines whether the specified string is an programmcal integer.
	 * @param string The string.
	 * @return The result.
	 */
	public static boolean isInteger(String string) {
		return isNumber(string, false);
	}

	/**
	 * Determines whether the specified string is an programmcal integer or float.
	 * @param string The string.
	 * @return The result.
	 */
	public static boolean isFloat(String string) {
		return isNumber(string, true);
	}

	/**
	 * Replaces the value referenced in the _$name$_ syntax in the specified text.
	 * @param text The text to be replaced
	 * @param params Value params.
	 * @return The replaced text.
	 */
	public static String replaceParams(String text, Map<String, Object> params) {
		int start = 0, startPos = text.indexOf("_$", start), endPos = text.indexOf("$_", startPos + 2);

		if (startPos > -1 && endPos > -1) {
			String paramName;
			Object paramValue;
			StringBuilder buf = new StringBuilder(text.length());

			while (startPos > -1 && endPos > startPos) {
				paramName = text.substring(startPos + 2, endPos);
				paramValue = params.get(paramName);
				buf.append(text.substring(start, startPos));
				if (paramValue != null)
					buf.append(paramValue.toString());
				start = endPos + 2;
				startPos = text.indexOf("_$", start);
				endPos = text.indexOf("$_", startPos + 2);
			}
			buf.append(text.substring(start));
			return buf.toString();
		} else
			return text;
	}

	/**
	 * Replaces the value referenced in the _$name$_ syntax in the specified text.
	 * @param text The text to be replaced
	 * @param params Value params.
	 * @return The replaced text.
	 */
	public static String replaceParams(String text, JSONObject params) {
		int start = 0, startPos = text.indexOf("_$", start), endPos = text.indexOf("$_", startPos + 2);

		if (startPos > -1 && endPos > -1) {
			String paramName;
			Object paramValue;
			StringBuilder buf = new StringBuilder(text.length());

			while (startPos > -1 && endPos > startPos) {
				paramName = text.substring(startPos + 2, endPos);
				paramValue = params.opt(paramName);
				buf.append(text.substring(start, startPos));
				if (paramValue != null)
					buf.append(paramValue.toString());
				start = endPos + 2;
				startPos = text.indexOf("_$", start);
				endPos = text.indexOf("$_", startPos + 2);
			}
			buf.append(text.substring(start));
			return buf.toString();
		} else
			return text;
	}

	/**
	 * Convert the specified string to HTML script.
	 * @param text The text to be converted.
	 * @return The converted HTML script.
	 */
	public static String toHTML(String text) {
		int i, j = text.length();
		StringBuilder out = new StringBuilder(text.length());
		char c;

		for (i = 0; i < j; i++) {
			c = text.charAt(i);
			switch (c) {
			case ' ':
				if (i < j - 1 && text.charAt(i + 1) == ' ' || i > 1 && text.charAt(i - 1) == ' ')
					out.append("&nbsp;");
				else
					out.append(" ");
				break;
			case '"':
				out.append("&quot;");
				break;
			case '\'':
				out.append("&#39;");
				break;
			case '<':
				out.append("&lt;");
				break;
			case '>':
				out.append("&gt;");
				break;
			case '&':
				out.append("&amp;");
				break;
			case '\n':
				out.append("<br>");
				break;
			case '\r':
				break;
			case '\t':
				out.append("&nbsp;&nbsp;&nbsp;&nbsp;");
				break;
			default:
				out.append(c);
			}
		}
		return out.toString();
	}
}
