package com.wb.util;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Date;
import java.util.Iterator;

import org.apache.commons.io.IOUtils;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.json.JSONArray;
import org.json.JSONObject;

import com.wb.common.Config;

public class ExcelUtil {
	/**
	 * Get column width from the pixels length.
	 * @param pixels Pixels size.
	 * @return The width of a column.
	 */
	public static int getColumnWidth(int pixels) {
		return Math.round(pixels * 35.5872f);
	}

	/**
	 * Get column width from the characters length.
	 * @param characters characters length.
	 * @return The width of a column.
	 */
	public static int getColumnWidthCh(int chars) {
		return 460 * chars + 323;
	}

	/**
	 * Get row height from the pixels length.
	 * @param pixels Pixels size.
	 * @return The height of a row.
	 */
	public static int getRowHeight(int pixels) {
		return Math.round(15.12f * pixels);
	}

	/**
	 * Get pixel width from Excel row width.
	 * @param width Excel row width.
	 * @return Pixel width.
	 */
	public static int getPixelWidth(int width) {
		return Math.round((width * 0.0281f));
	}

	/**
	 * Get pixel height from Excel row height.
	 * @param height Excel row height.
	 * @return Pixel height.
	 */
	public static int getPixelHeight(int height) {
		return Math.round(height / 15.12f);
	}

	/**
	 * Create the default title style from a workbook.
	 * @param wb The workbook.
	 */
	public static CellStyle createTitleStyle(Workbook wb) {
		var style = wb.createCellStyle();
		var font = wb.createFont();

		font.setFontHeight((short) 290);
		style.setFont(font);
		style.setVerticalAlignment(VerticalAlignment.CENTER);
		style.setAlignment(HorizontalAlignment.CENTER);
		// IndexedColors.LEMON_CHIFFON.getIndex()
		style.setFillForegroundColor((short) 26);
		style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
		return style;
	}

	/**
	 * Create the default cell style from a workbook.
	 * @param wb The workbook.
	 * @param align Cell alignment.
	 * @param wrap Whether to wrap the text.
	 * @param borderStyle How to display the border. The null value means no border.
	 */
	public static CellStyle createCellStyle(Workbook wb, HorizontalAlignment align, boolean wrap,
			String borderStyle) {
		var style = wb.createCellStyle();
		boolean showBorder;

		style.setVerticalAlignment(VerticalAlignment.CENTER);
		if (align != null)
			style.setAlignment(align);
		if (wrap)
			style.setWrapText(wrap);
		showBorder = "true".equals(borderStyle);
		if (showBorder || "horizontal".equals(borderStyle)) {
			style.setBorderTop(BorderStyle.THIN);
			style.setBorderBottom(BorderStyle.THIN);
		}
		if (showBorder || "vertical".equals(borderStyle)) {
			style.setBorderLeft(BorderStyle.THIN);
			style.setBorderRight(BorderStyle.THIN);
		}
		return style;
	}

	/**
	 * Create the default cell style from a workbook.
	 * @param wb The workbook.
	 * @param align Cell alignment.
	 * @param wrap Whether to wrap the text.
	 * @param borderStyle How to display the border.
	 */
	public static CellStyle createCellStyle(Workbook wb, String align, boolean wrap, String borderStyle) {
		return createCellStyle(wb, getAlign(align), wrap, borderStyle);
	}

	/**
	 * Create the default cell style from a workbook.
	 * @param wb The workbook.
	 * @param borderStyle How to display the border.
	 */
	public static CellStyle createCellStyle(Workbook wb, String borderStyle) {
		return createCellStyle(wb, (HorizontalAlignment) null, false, borderStyle);
	}

	/**
	 * Create the default cell style from a workbook.
	 * @param wb The workbook.
	 */
	public static CellStyle createCellStyle(Workbook wb) {
		return createCellStyle(wb, (HorizontalAlignment) null, false, null);
	}

	/**
	 * Create the default header style from a workbook.
	 * @param wb The workbook.
	 * @param align Cell alignment.
	 * @param wrap Whether to wrap the text.
	 */
	public static CellStyle createHeaderStyle(Workbook wb, HorizontalAlignment align, boolean wrap) {
		var style = createCellStyle(wb, align, wrap, "true");
		// IndexedColors.LEMON_CHIFFON.getIndex()
		style.setFillForegroundColor((short) 26);
		style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
		return style;
	}

	/**
	 * Create the default header style from a workbook.
	 * @param wb The workbook.
	 */
	public static CellStyle createHeaderStyle(Workbook wb) {
		return ExcelUtil.createHeaderStyle(wb, (HorizontalAlignment) null, false);
	}

	/**
	 * Create the default header style from a workbook.
	 * @param wb The workbook.
	 * @param align Cell alignment.
	 * @param wrap Whether to wrap the text.
	 */
	public static CellStyle createHeaderStyle(Workbook wb, String align, boolean wrap) {
		return createHeaderStyle(wb, getAlign(align), wrap);
	}

	/**
	 * Get HorizontalAlignment value from the text align.
	 * @param align Text align.
	 * @return HorizontalAlignment value. 
	 */
	public static HorizontalAlignment getAlign(String align) {
		switch (align) {
		case "left":
			return HorizontalAlignment.LEFT;
		case "center":
			return HorizontalAlignment.CENTER;
		case "right":
			return HorizontalAlignment.RIGHT;
		}
		return null;
	}

	/**
	 * Get value from the specified cell.
	 * @param cell The cell.
	 * @return The value. Returns null if the cell is empty.
	 */
	public static Object getCellValue(Cell cell) {
		if (cell == null)
			return null;
		switch (cell.getCellType()) {
		case FORMULA:
		case NUMERIC:
			if (DateUtil.isCellDateFormatted(cell))
				return cell.getDateCellValue();
			else
				return cell.getNumericCellValue();
		case STRING:
			return cell.getStringCellValue();
		case BOOLEAN:
			return cell.getBooleanCellValue();
		default:
			return null;
		}
	}

	/**
	 * Set value to the specified cell.
	 * @param cell The cell.
	 * @param value The value to write.
	 */
	public static void setCellValue(Cell cell, Object value) {
		if (value == null)
			cell.setCellValue("");
		else if (value instanceof Number)
			cell.setCellValue(((Number) value).doubleValue());
		else if (value instanceof Date)
			cell.setCellValue((Date) value);
		else if (value instanceof Boolean)
			cell.setCellValue((Boolean) value);
		else {
			var strVal = (String) value;
			if (com.wb.util.DateUtil.isDate(strVal))
				cell.setCellValue(com.wb.util.DateUtil.strToDate(strVal));
			else {
				if (strVal.indexOf('\n') != -1)
					cell.getCellStyle().setWrapText(true);
				cell.setCellValue(strVal);
			}
		}
	}

	/**
	 * Determine the format of the Excel file.
	 * @param data Excel file data.
	 * @return 1: xlsx, 2: xls, 0: unknown
	 */
	public static int getExcelFormat(byte data[]) {
		if (data == null || data.length <= 3) {
			return 0;
		}
		if (data[0] == 0x50 && data[1] == 0x4B && data[2] == 0x03 && data[3] == 0x04) {
			return 1;
		}
		if (data[0] == (byte) 0xD0 && data[1] == (byte) 0xCF && data[2] == 0x11 && data[3] == (byte) 0xE0) {
			return 2;
		}
		return 0;
	}

	/**
	 * Read an Excel workbook from InputStream.
	 * @param is InputStream data.
	 * @return Excel workbook.
	 */
	public static Workbook readWorkbook(InputStream is) throws Exception {
		Workbook book = null;
		var bos = new ByteArrayOutputStream();
		byte bytes[];
		int excelFormat;
		ByteArrayInputStream bis;

		IOUtils.copy(is, bos);
		bytes = bos.toByteArray();
		if (bytes.length == 0) {
			if (Config.SXSSFWorkbook)
				return new SXSSFWorkbook(10000);
			else
				return new XSSFWorkbook();
		}
		bis = new ByteArrayInputStream(bytes);
		excelFormat = getExcelFormat(bytes);
		if (excelFormat == 1) {
			var xbook = new XSSFWorkbook(bis);
			if (Config.SXSSFWorkbook && bytes.length > 5242880)
				book = new SXSSFWorkbook(xbook, 10000);
			else
				book = xbook;
		} else if (excelFormat == 2) {
			book = new HSSFWorkbook(bis);
		} else {
			throw new Exception("Invalid Excel format.");
		}
		return book;
	}

	/**
	 * Get the max column index number in Excel sheet.
	 * @param sheet Excel sheet.
	 * @return Column index.
	 */
	public static int getMaxColumnIndex(Sheet sheet) {
		XSSFRow row;
		Iterator<Row> rows;
		int index = 0;

		rows = sheet.rowIterator();
		while (rows.hasNext()) {
			row = (XSSFRow) rows.next();
			index = Math.max(index, row.getLastCellNum());
		}
		return index;
	}

	/**
	 * Get all merged cell data of the specified sheet.
	 * @param sheet Excel sheet.
	 * @return Merged cell data 
	 */
	public static Object[] getMergeRegion(Sheet sheet) {
		CellRangeAddress rangeAddress;
		int i, mergeCount, info[];
		Object mergeRegion[];

		mergeCount = sheet.getNumMergedRegions();
		mergeRegion = new Object[mergeCount];
		for (i = 0; i < mergeCount; i++) {
			rangeAddress = sheet.getMergedRegion(i);
			info = new int[4];
			info[0] = rangeAddress.getFirstColumn();
			info[1] = rangeAddress.getFirstRow();
			info[2] = rangeAddress.getLastColumn();
			info[3] = rangeAddress.getLastRow();
			mergeRegion[i] = info;
		}
		return mergeRegion;
	}

	/**
	 * Determine whether the specified cell is a number or formula cell. Date type cells use numerical storage,
	 * therefore they also belong to numerical cells.
	 * @param cell Excel cell.
	 * @return Returns true means number cell, returns false means otherwise.
	 */
	public static boolean isNumericCell(Cell cell) {
		var cellType = cell.getCellType();
		return cellType == CellType.FORMULA || cellType == CellType.NUMERIC;
	}

	/**
	 * Get the text used by cells for display.
	 * @param cell Excel cell.
	 * @return Display text.
	 */
	public static String getDisplayText(Cell cell) {
		Object object = getCellValue(cell);
		if (object == null)
			return "";
		else {
			if (object instanceof Boolean)
				return object.toString();
			else if (object instanceof Double) {
				double doubleVal = (Double) object;
				String value, format = cell.getCellStyle().getDataFormatString();
				value = StringUtil.formatNumber(doubleVal, toJavaFormat(format));
				if (doubleVal < 0 && format != null && format.indexOf(';') != -1
						&& format.indexOf("[Red]") != -1)
					value = "<span style=\"color:red;\">" + value + "</span>";
				return value;

			} else if (object instanceof Date)
				return com.wb.util.DateUtil.format((Date) object, "yyyy/M/d");
			else
				return object.toString();
		}
	}

	/**
	 * Convert Excel number format to Java number format.
	 * @param format excel Excel format.
	 * @return Java format.
	 */
	public static String toJavaFormat(String format) {
		if (format == null)
			return "0";
		if ("General".equals(format))
			return "0.##";
		String keys[] = { "\"", "_", "(", ")", "*", " ", "\\", "/" };
		int pos = format.indexOf(';');
		if (pos != -1)
			format = format.substring(0, pos);
		for (String key : keys) {
			format = StringUtil.replaceAll(format, key, "");
		}
		return format;
	}

	/**
	 * Fill data to the Excel template, and output it to the specified output stream.
	 * @param params Data parameter.
	 * @param excelFile Excel template file stream.
	 * @param outputStream Output stream.
	 * @param sheetName Sheet name. null means use all sheet.
	 * @param fillRowConfigs Fill rows configs.
	 */
	public static void importToExcel(JSONObject params, File excelFile, OutputStream outputStream,
			String sheetName, JSONArray fillRowConfigs) throws Exception {
		FileInputStream is = new FileInputStream(excelFile);
		try {
			importToExcel(params, is, outputStream, sheetName, fillRowConfigs);
		} finally {
			is.close();
		}
	}

	/**
	 * Fill data to the Excel template, and output it to the specified output stream.
	 * @param params Data parameter.
	 * @param inputStream Excel template file stream.
	 * @param outputStream Output stream.
	 * @param sheetName Sheet name. null means use all sheet.
	 * @param fillRowConfigs Fill rows configs.
	 */
	public static void importToExcel(JSONObject params, InputStream inputStream, OutputStream outputStream,
			String sheetName, JSONArray fillRowConfigs) throws Exception {
		Workbook book = null;
		int i, j;
		Sheet sheet;

		try {
			book = new XSSFWorkbook(inputStream);
			j = book.getNumberOfSheets();
			for (i = 0; i < j; i++) {
				sheet = book.getSheetAt(i);
				if (sheetName == null || sheetName.equals(sheet.getSheetName())) {
					fillValues(sheet, params);
					if (fillRowConfigs != null)
						fillRows(sheet, params, fillRowConfigs);
				}
			}
			book.write(outputStream);
		} finally {
			IOUtils.closeQuietly(book);
		}
	}

	/**
	 * Fill values to the the specified cells.
	 * @param sheet Excel sheet.
	 * @param params Data parameters.
	 */
	public static void fillValues(Sheet sheet, JSONObject params) throws Exception {
		Iterator<Row> rows;
		Iterator<Cell> cells;
		Row row;
		Cell cell;
		Object value;
		String name;

		rows = sheet.rowIterator();
		while (rows.hasNext()) {
			row = rows.next();
			cells = row.cellIterator();
			while (cells.hasNext()) {
				cell = cells.next();
				value = getCellValue(cell);
				if (value != null) {
					name = value.toString();
					if (name.startsWith("{") && name.endsWith("}")) {
						if (name.indexOf(':') == -1)
							name = name.substring(1, name.length() - 1);
						else
							name = new JSONObject(name).optString("cid");
						setCellValue(cell, JsonUtil.opt(params, name));
					} else if (name.contains("_$")) {
						setCellValue(cell, StringUtil.replaceParams(name, params));
					}
				}
			}
		}
	}

	/**
	 * Fill rows to the the specified cells.
	 * @param sheet Excel sheet.
	 * @param params Data parameters.
	 * @param configs Fill rows configs.
	 */
	public static void fillRows(Sheet sheet, JSONObject params, JSONArray configs) {
		int i, j = configs.length(), k, l, m, n, x, y, index;
		String fields[], sheetName = sheet.getSheetName(), configSheetName;
		JSONObject obj, mergeConfig;
		JSONArray mergeInfo, mergeRows, mergeCols, mergeItem, subItem, data;

		for (i = 0; i < j; i++) {
			obj = configs.optJSONObject(i);
			configSheetName = obj.optString("sheet");
			if (!StringUtil.isEmpty(configSheetName) && !configSheetName.equals(sheetName))
				continue;
			x = obj.optInt("x");
			y = obj.optInt("y");
			data = params.optJSONArray(obj.optString("name"));
			fields = createRows(sheet, x, y, data);
			if (data == null)
				continue;
			mergeConfig = new JSONObject();
			mergeRows = obj.optJSONArray("mergeRows");
			mergeCols = obj.optJSONArray("mergeCols");
			mergeInfo = new JSONArray();
			mergeConfig.put("mergeInfo", mergeInfo);
			if (mergeRows != null) {
				mergeConfig.put("mergeRows", true);
			}
			for (String field : fields) {
				mergeItem = new JSONArray();
				if (mergeRows != null)
					mergeItem.put(JsonUtil.indexOf(mergeRows, field) != -1);
				else
					mergeItem.put(false);
				mergeItem.put(JSONObject.NULL);
				mergeInfo.put(mergeItem);
			}
			if (mergeCols != null) {
				mergeConfig.put("mergeCols", true);
				l = mergeCols.length();
				for (k = 0; k < l; k++) {
					subItem = mergeCols.getJSONArray(k);
					n = subItem.length();
					for (m = 0; m < n; m++) {
						index = StringUtil.indexOf(fields, subItem.getString(m));
						if (index != -1)
							mergeInfo.getJSONArray(index).put(1, "g" + k);
					}
				}
			}
			mergeCells(sheet, mergeConfig, y, y + data.length(), x, x + fields.length);
		}
	}

	/**
	 * Merge cells in the sheet based on configuration data.
	 * @param sheet Excel sheet.
	 * @param config Configuration data.
	 * @param startRow Start row index.
	 * @param endRow End row index.
	 * @param startCol Start column index. 
	 * @param endCol End column index.
	 */
	public static void mergeCells(Sheet sheet, JSONObject config, int startRow, int endRow, int startCol,
			int endCol) {
		JSONArray mergeInfo = config.optJSONArray("mergeInfo");
		int i, j = mergeInfo.length(), rowIndex, colIndex, span;
		Row row;
		Cell cell;
		Object object;
		String value, prevValue, group, prevGroup, colGroup[];
		boolean isLast;

		if (config.optBoolean("mergeRows")) {
			for (i = 0; i < j; i++) {
				if (!mergeInfo.getJSONArray(i).getBoolean(0))
					continue;
				span = 0;
				prevValue = null;
				colIndex = i + startCol;
				for (rowIndex = startRow; rowIndex < endRow; rowIndex++) {
					row = sheet.getRow(rowIndex);
					cell = row.getCell(colIndex);
					object = getCellValue(cell);
					if (object == null)
						value = "";
					else
						value = object.toString();
					isLast = rowIndex == endRow - 1;
					if (prevValue != null && (!value.equals(prevValue) || isLast)) {
						if (isLast) {
							if (value.equals(prevValue))
								span++;
							else
								isLast = false;
						}
						if (span > 1) {
							if (isLast)
								sheet.addMergedRegion(new CellRangeAddress(rowIndex - span + 1, rowIndex,
										colIndex, colIndex));
							else
								sheet.addMergedRegion(new CellRangeAddress(rowIndex - span, rowIndex - 1,
										colIndex, colIndex));
						}
						span = 0;
					}
					prevValue = value;
					span++;
				}
			}
		}
		rowIndex = 0;
		if (config.optBoolean("mergeCols")) {
			colGroup = new String[j];
			for (i = 0; i < j; i++) {
				colGroup[i] = mergeInfo.getJSONArray(i).optString(1);
			}
			for (rowIndex = startRow; rowIndex < endRow; rowIndex++) {
				row = sheet.getRow(rowIndex);
				span = 0;
				prevValue = null;
				prevGroup = null;
				for (colIndex = startCol; colIndex < endCol; colIndex++) {
					cell = row.getCell(colIndex);
					object = getCellValue(cell);
					group = colGroup[colIndex - startCol];
					if (object == null)
						value = "";
					else
						value = object.toString();
					isLast = colIndex == endCol - 1;
					if (prevValue != null
							&& (!value.equals(prevValue) || !group.equals(prevGroup) || isLast)) {
						if (isLast) {
							if (value.equals(prevValue))
								span++;
							else
								isLast = false;
						}
						if (span > 1) {
							if (isLast && !group.isEmpty()
									&& notInMergeRegion(sheet, rowIndex, colIndex - span + 1, colIndex)) {
								sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex,
										colIndex - span + 1, colIndex));
							} else if (!prevGroup.isEmpty()
									&& notInMergeRegion(sheet, rowIndex, colIndex - span, colIndex - 1)) {
								sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex,
										colIndex - span, colIndex - 1));
							}
						}
						span = 0;
					}
					prevValue = value;
					prevGroup = group;
					span++;
				}
			}
		}
	}

	/**
	 * Check whether the specified cell is not in the merge area.
	 * @param sheet Excel sheet.
	 * @param rowIndex Row index.
	 * @param beginCol Begin column index.
	 * @param endCol End column index.
	 * @return The result.
	 */
	private static boolean notInMergeRegion(Sheet sheet, int rowIndex, int beginCol, int endCol) {
		int i, j = sheet.getNumMergedRegions(), col;
		CellRangeAddress range;

		for (i = 0; i < j; i++) {
			range = sheet.getMergedRegion(i);
			col = range.getFirstColumn();
			if (range.getFirstRow() <= rowIndex && range.getLastRow() >= rowIndex && col >= beginCol
					&& col <= endCol)
				return false;
		}
		return true;
	}

	/**
	 * Fill the data from the JSONArray object into the starting cell specified by x and y in the sheet.
	 * This method will insert a new row after the starting cell.
	 * @param sheet Excel sheet.
	 * @param x Column index.
	 * @param y Row index.
	 * @param recs Insert data array.
	 * @return Fill field names.
	 */
	public static String[] createRows(Sheet sheet, int x, int y, JSONArray recs) {
		int i, j, k, l, m, lastNum;
		short height;
		Row row;
		Cell cell;
		JSONObject rec;
		String fields[], value;
		CellStyle style[], rowStyle;
		Object objVal;

		row = sheet.getRow(y);
		rowStyle = row.getRowStyle();
		height = row.getHeight();
		lastNum = row.getLastCellNum();
		l = lastNum - x;
		fields = new String[l];
		style = new CellStyle[l];
		for (k = x; k < lastNum; k++) {
			cell = row.getCell(k);
			if (cell != null) {
				objVal = getCellValue(cell);
				m = k - x;
				value = objVal == null ? null : objVal.toString();
				fields[m] = StringUtil.isEmpty(value) ? null : value;
				style[m] = cell.getCellStyle();
			}
		}
		if (recs == null || recs.length() == 0) {
			removeRow(sheet, y);
			return fields;
		}
		j = recs.length();
		if (j != 1)
			sheet.shiftRows(y, sheet.getLastRowNum(), j - 1);
		for (i = 0; i < j; i++) {
			row = sheet.createRow(i + y);
			row.setRowStyle(rowStyle);
			row.setHeight(height);
			rec = recs.optJSONObject(i);
			if (rec == null) {
				continue;
			}
			for (k = 0; k < l; k++) {
				cell = row.createCell(k + x);
				cell.setCellStyle(style[k]);
				setCellValue(cell, JsonUtil.opt(rec, fields[k]));
			}
		}
		return fields;
	}

	/**
	 * Merges specified cells in the target Excel sheet.
	 * @param sheet the target sheet where cells will be merged.
	 * @param columns JSON array containing the column data for merging logic.
	 * @param startColumn the 0-based index of the starting column for merging.
	 * @param startRow the 0-based index of the starting row for merging.
	 */
	public static void mergeCells(Sheet sheet, JSONArray columns, int startColumn, int startRow) {
		JSONObject jo;
		int i, j = columns.length(), rowIndex, colIndex, span;
		int lastRowNum = sheet.getLastRowNum() + 1, lastColNum = startColumn + j;
		Row row;
		Cell cell;
		Object object;
		String value, prevValue, group, prevGroup, colGroup[] = new String[j];
		boolean isLast, hasMergeColumn = false;

		// Merge rows
		for (i = 0; i < j; i++) {
			jo = columns.getJSONObject(i);
			group = jo.optString("mergeColsGroup");
			colGroup[i] = group;
			if (!hasMergeColumn && !StringUtil.isEmpty(group)) {
				hasMergeColumn = true;
			}
			if (!jo.optBoolean("mergeRows", false))
				continue;
			span = 0;
			prevValue = null;
			colIndex = i + startColumn;
			for (rowIndex = startRow; rowIndex < lastRowNum; rowIndex++) {
				row = sheet.getRow(rowIndex);
				cell = row.getCell(colIndex);
				object = ExcelUtil.getCellValue(cell);
				if (object == null)
					value = "";
				else
					value = object.toString();
				isLast = rowIndex == lastRowNum - 1;
				if (prevValue != null && (!value.equals(prevValue) || isLast)) {
					if (isLast) {
						if (value.equals(prevValue))
							span++;
						else
							isLast = false;
					}
					if (span > 1) {
						if (isLast) {
							if (span == 2)
								sheet.addMergedRegion(new CellRangeAddress(rowIndex - span + 1, rowIndex,
										colIndex, colIndex));
							else
								sheet.addMergedRegion(new CellRangeAddress(rowIndex - span + 1, rowIndex - 1,
										colIndex, colIndex));
						} else
							sheet.addMergedRegion(
									new CellRangeAddress(rowIndex - span, rowIndex - 1, colIndex, colIndex));
					}
					span = 0;
				}
				prevValue = value;
				span++;
			}
		}
		// Merge columns
		if (hasMergeColumn) {
			for (rowIndex = startRow; rowIndex < lastRowNum; rowIndex++) {
				row = sheet.getRow(rowIndex);
				span = 0;
				prevValue = null;
				prevGroup = null;
				for (colIndex = startColumn; colIndex < lastColNum; colIndex++) {
					cell = row.getCell(colIndex);
					object = ExcelUtil.getCellValue(cell);
					group = colGroup[colIndex - startColumn];
					if (object == null)
						value = "";
					else
						value = object.toString();
					isLast = colIndex == lastColNum - 1;
					if (prevValue != null
							&& (!value.equals(prevValue) || !group.equals(prevGroup) || isLast)) {
						if (isLast) {
							if (value.equals(prevValue))
								span++;
							else
								isLast = false;
						}
						if (span > 1) {
							// Excel does not support merging cells that have already been merged, 
							// so no merging operation will be performed if the cells are already merged.
							if (isLast && !group.isEmpty()
									&& notInMergeRegion(sheet, rowIndex, colIndex - span + 1, colIndex)) {
								sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex,
										colIndex - span + 1, colIndex));
							} else if (!prevGroup.isEmpty()
									&& notInMergeRegion(sheet, rowIndex, colIndex - span, colIndex - 1)) {
								sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex,
										colIndex - span, colIndex - 1));
							}
						}
						span = 0;
					}
					prevValue = value;
					prevGroup = group;
					span++;
				}
			}
		}
	}

	/**
	 * Delete rows with specified index on the sheet and move the following rows up.
	 * @param sheet Excel sheet.
	 * @param rowIndex Row index.
	 */
	public static void removeRow(Sheet sheet, int rowIndex) {
		int lastRowNum = sheet.getLastRowNum(), i, mergeRegions;
		CellRangeAddress range;

		mergeRegions = sheet.getNumMergedRegions();
		for (i = mergeRegions - 1; i >= 0; i--) {
			range = sheet.getMergedRegion(i);
			if (range.getFirstRow() <= rowIndex && range.getLastRow() >= rowIndex) {
				sheet.removeMergedRegion(i);
			}
		}
		if (rowIndex >= 0 && rowIndex < lastRowNum) {
			sheet.shiftRows(rowIndex + 1, lastRowNum, -1);
		}
		if (rowIndex == lastRowNum) {
			Row removingRow = sheet.getRow(rowIndex);
			if (removingRow != null) {
				sheet.removeRow(removingRow);
			}
		}
	}
}
