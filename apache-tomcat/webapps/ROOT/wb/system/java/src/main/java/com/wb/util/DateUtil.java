package com.wb.util;

import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

import com.wb.common.Config;

/**
 * Date utilities.
 */
public class DateUtil {
	/**
	 * The current time zone is based on 0. NULL means no set.
	 */
	public static String timeZone = getTimeZone();

	/**
	 * Format date.
	 * 
	 * @param date The date to be formatted
	 * @param format Date format.
	 * @return The formatted date or empty string if date is null.
	 */
	public static String format(Date date, String format) {
		if (date == null)
			return "";
		SimpleDateFormat dateFormat = new SimpleDateFormat(format);
		return dateFormat.format(date);
	}

	/**
	 * Format date by formatting "yyyy-MM-dd HH:mm:ss".
	 * @param date The date to be formatted
	 * @return The formatted date or empty string if date is null.
	 */
	public static String format(Date date) {
		return format(date, "yyyy-MM-dd HH:mm:ss");
	}

	/**
	 * Format date by formatting "yyyy-MM-dd".
	* @param date The date to be formatted
	 * @return The formatted date or empty string if date is null.
	 */
	public static String formatDate(Date date) {
		return format(date, "yyyy-MM-dd");
	}

	/**
	 * Converts a Timestamp represented by a long integer to a Timestamp object.
	 * @param time Timestamp value.
	 * @return Timestamp object.
	 */
	public static Timestamp getTimestamp(long time) {
		return new Timestamp(time);
	}

	/**
	 * Gets the Timestamp object for the current time.
	 * 
	 * @return Current Timestamp.
	 */
	public static Timestamp now() {
		return new Timestamp(System.currentTimeMillis());
	}

	/**
	 * Gets the days in the month on the specified date.
	 * @param date The date.
	 * @return The days in the month.
	 */
	public static int daysInMonth(Date date) {
		Calendar cal = Calendar.getInstance();
		cal.setTime(date);
		return cal.getActualMaximum(Calendar.DAY_OF_MONTH);
	}

	/**
	 * Gets the day of the specified date in the month.
	 * @param date The date.
	 * @return The day in the month.
	 */
	public static int dayOfMonth(Date date) {
		Calendar cal = Calendar.getInstance();
		cal.setTime(date);
		return cal.get(Calendar.DAY_OF_MONTH);
	}

	/**
	 * Gets the year value for the specified date.
	 * @param date The date.
	 * @return The year value.
	 */
	public static int yearOf(Date date) {
		Calendar cal = Calendar.getInstance();
		cal.setTime(date);
		return cal.get(Calendar.YEAR);
	}

	/**
	 * Gets the day of the specified date in the year.
	 * @param date The date.
	 * @return The day in the year.
	 */
	public static int dayOfYear(Date date) {
		Calendar cal = Calendar.getInstance();
		cal.setTime(date);
		return cal.get(Calendar.DAY_OF_YEAR);
	}

	/**
	 * Gets the day of the specified date of the week.
	 * @param date The date.
	 * @return The day of the week.
	 */
	public static int dayOfWeek(Date date) {
		Calendar cal = Calendar.getInstance();
		cal.setTime(date);
		return cal.get(Calendar.DAY_OF_WEEK);
	}

	/**
	 * Convert date to a string formatted by "yyyy-MM-dd HH:mm:ss.SSS".
	 * @param value The value to be converted
	 * @return The converted value or null if value is null.
	 */
	public static String dateToStr(Date value) {
		if (value == null)
			return null;
		Timestamp t = new Timestamp(value.getTime());
		return t.toString();
	}

	/**
	 * Convert string in the format "yyyy-MM-dd HH:mm:ss.SSS" to a date.
	 * @param value The value to be converted.
	 * @return The converted value or null if value is null.
	 */
	public static Date strToDate(String value) {
		if (StringUtil.isEmpty(value))
			return null;
		if (value.contains(":"))
			return Timestamp.valueOf(value);
		else
			return java.sql.Date.valueOf(value);
	}

	/**
	 * Adds the number of years to the specified date.
	 * @param date The date.
	 * @param years Added number of years.
	 * @return The result date.
	 */
	public static Date incYear(Date date, int years) {
		Calendar cal = Calendar.getInstance();
		cal.setTime(date);
		cal.add(Calendar.YEAR, years);
		return cal.getTime();
	}

	/**
	 * Adds the number of months to the specified date.
	 * @param date The date.
	 * @param months Added number of months.
	 * @return The result date.
	 */
	public static Date incMonth(Date date, int months) {
		Calendar cal = Calendar.getInstance();
		cal.setTime(date);
		cal.add(Calendar.MONTH, months);
		return cal.getTime();
	}

	/**
	 * Gets the hour portion value for the specified date.
	 * 
	 * @param date The date.
	 * @return Hours.
	 */
	public static int hourOfDay(Date date) {
		Calendar cal = Calendar.getInstance();
		cal.setTime(date);
		return cal.get(Calendar.HOUR_OF_DAY);
	}

	/**
	 * Format the specified number of milliseconds as "HH:mm:ss.SSS". Hour values are allowed to be
	 * displayed larger than 24 hours.
	 * @param milliSecs Millisecs.
	 * @return The formatted value.
	 */
	public static String format(long milliSecs) {
		long h = milliSecs / 3600000, hm = milliSecs % 3600000;
		long m = hm / 60000, mm = hm % 60000;
		long s = mm / 1000, sm = mm % 1000;
		return Long.toString(h) + ":" + Long.toString(m) + ":" + Long.toString(s)
				+ Float.toString((float) sm / 1000).substring(1);
	}

	/**
	 * Check whether string is in a valid standard date format.
	 * @return Returns true means date format, false otherwise.
	 */
	public static boolean isDate(String dateStr) {
		char ch;
		int i, len = dateStr.length();

		if (len < 19)
			return false;
		for (i = 0; i < len; i++) {
			ch = dateStr.charAt(i);
			switch (i) {
			case 4:
			case 7:
				if (ch != '-')
					return false;
				break;
			case 10:
				if (ch != ' ')
					return false;
				break;
			case 13:
			case 16:
				if (ch != ':')
					return false;
				break;
			case 19:
				if (ch != '.')
					return false;
				break;
			default:
				if (ch < '0' || ch > '9')
					return false;
			}
		}
		return true;
	}

	/**
	 * Adds the number of days to the specified date.
	 * @param date The date.
	 * @param days Added number of days.
	 * @return The result date.
	 */
	public static Date incDay(Date date, long days) {
		return new Date(date.getTime() + 86400000 * days);
	}

	/**
	 * Adds the number of seconds to the specified date.
	 * @param date The date.
	 * @param seconds Added number of seconds.
	 * @return The result date.
	 */
	public static Date incSecond(Date date, long seconds) {
		return new Date(date.getTime() + 1000 * seconds);
	}

	/**
	 * Calculate the number of days between two dates.
	 * @param beginDate Begin date.
	 * @param endDate End date.
	 * @return The days of removing decimals.
	 */
	public static int getElapsedDays(Date beginDate, Date endDate) {
		return (int) ((endDate.getTime() - beginDate.getTime()) / 86400000);
	}

	/**
	 * Get the current time zone.
	 * @return The offset value base on 0.
	 */
	private static String getTimeZone() {
		if (Config.adaptTimeZone) {
			try {
				return Integer.toString(TimeZone.getDefault().getRawOffset() / 3600000);
			} catch (Throwable e) {
				return null;
			}
		} else {
			return null;
		}
	}
}
