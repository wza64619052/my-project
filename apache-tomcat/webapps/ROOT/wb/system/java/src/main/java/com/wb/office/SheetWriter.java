package com.wb.office;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.json.JSONArray;
import org.json.JSONObject;

import com.wb.common.Config;
import com.wb.util.DateUtil;
import com.wb.util.ExcelUtil;
import com.wb.util.JsonUtil;
import com.wb.util.StringUtil;

/**
 * Excel sheet writer, used to write the specified data to Excel sheet.
 */
public class SheetWriter {
	/** The sheet to write. */
	private Sheet sheet;
	/** The column index to start writing data. */
	private int startColumn;
	/** The row index to start writing data. */
	private int startRow;
	/** The columns model. */
	private JSONArray columns;
	/** The data to write. */
	private JSONArray data;
	/** The columns count */
	private int columnsCount;
	/** Title headers depth */
	private int headerDepth;
	/** Fields list */
	private JSONArray fields;
	/** Excel Workbook */
	private Workbook workbook;
	/** Fields length */
	private int fieldsLength;
	/** Grid border style */
	private String borderStyle;
	/** Whether to use column default style instead of cell style */
	private boolean useDefaultStyle;

	/**
	 * Create Excel sheet from the specified data and output it to the specified OutputStream.
	 * @param os Export Excel data to this stream.
	 * @param columns The columns model.
	 * @param data The data to write.
	 * @param freezeColumn The column index, freeze columns from 0 to it.
	 * @param title The title of the grid. The null or empty value means no title.
	 * @param borderStyle The grid border style. The null value means no border.
	 */
	public static void createExcel(OutputStream os, JSONArray columns, JSONArray data, int freezeColumn,
			String title, String borderStyle) throws Exception {
		Workbook book = null;

		if (Config.SXSSFWorkbook && data.length() > 10000)
			book = new SXSSFWorkbook(10000);
		else
			book = new XSSFWorkbook(); // HSSFWorkbook optional
		try {
			new SheetWriter(book.createSheet(), columns, data, freezeColumn, title, borderStyle, 0, 0, true,
					true);
			book.write(os);
		} finally {
			book.close();
		}
	}

	/**
	 * Write data to the specified cells of the sheet.
	 * @param sheet The sheet to write data.
	 * @param columns The columns model.
	 * @param data The data to write.
	 * @param borderStyle The grid border style. The null value means no border.
	 * @param startColumn Starting column index.
	 * @param startRow Starting row index.
	 */
	public static void writeData(Sheet sheet, JSONArray columns, JSONArray data, String borderStyle,
			int startColumn, int startRow) throws Exception {
		new SheetWriter(sheet, columns, data, -1, null, borderStyle, startColumn, startRow, false, false);
	}

	/**
	 * Create a new SheetWriter for writing the specified data to the sheet.
	 * @param sheet The sheet to write data.
	 * @param columns The columns model.
	 * @param data The data to write.
	 * @param freezeColumn The column index, freeze columns from 0 to it. -1 not freezing columns and headers.
	 * @param title The title of the grid. The null or empty value means no title.
	 * @param borderStyle The grid border style. The null value means no border.
	 * @param startColumn Starting column index.
	 * @param startRow Starting row index.
	 * @param createHeaders Whether to create headers.
	 * @param useDefaultStyle Whether to use column default style instead of cell style.
	 */
	public SheetWriter(Sheet sheet, JSONArray columns, JSONArray data, int freezeColumn, String title,
			String borderStyle, int startColumn, int startRow, boolean createHeaders, boolean useDefaultStyle)
			throws Exception {
		boolean hasTitle = !StringUtil.isEmpty(title);

		workbook = sheet.getWorkbook();
		this.sheet = sheet;
		this.columns = columns;
		this.data = data;
		this.borderStyle = borderStyle;
		this.startColumn = startColumn;
		this.startRow = startRow;
		this.useDefaultStyle = useDefaultStyle;
		if (hasTitle) {
			createTitle(title);
			this.startRow++;
		}
		if (createHeaders) {
			createHeaders();
			this.startRow += headerDepth;
		} else {
			processHeaders(new JSONArray());
		}
		if (hasTitle) {
			// wait for compute columns count in createHeader method
			sheet.addMergedRegion(
					new CellRangeAddress(startRow, startRow, startColumn, columnsCount + startColumn - 1));
		}
		if (freezeColumn > -1)
			sheet.createFreezePane(freezeColumn + startColumn, this.startRow, freezeColumn + startColumn,
					this.startRow);
		createDataRows();
		ExcelUtil.mergeCells(sheet, columns, startColumn, startRow);
	}

	/**
	 * Create rows for the data part.
	 */
	private void createDataRows() throws Exception {
		int i, j = data.length(), k, l = 0, fieldTypes[];
		JSONObject jo = null, fieldObject;
		JSONArray ja = null;
		String fieldNames[], fieldFormatText;
		SimpleDateFormat fieldFormat, fieldFormats[];
		Row row;
		Cell cell;
		Object value, object, fieldValues[];
		CellStyle style, styles[] = null;
		String format;
		Date dateValue;
		int intValue;
		double doubleValue;
		boolean boolValue, isObject;

		fieldNames = new String[fieldsLength];
		fieldFormats = new SimpleDateFormat[fieldsLength];
		fieldTypes = new int[fieldsLength];
		fieldValues = new Object[fieldsLength];
		if (!useDefaultStyle)
			styles = new CellStyle[fieldsLength];
		for (var field : fields) {
			fieldObject = ((JSONObject) field);
			fieldNames[l] = fieldObject.optString("fieldName");
			fieldTypes[l] = fieldObject.optInt("fieldType", -1);
			fieldFormatText = fieldObject.optString("fieldFormat");
			if (!StringUtil.isEmpty(fieldFormatText))
				fieldFormats[l] = new SimpleDateFormat(fieldFormatText);
			fieldValues[l] = fieldObject.opt("fieldValue");
			if (fieldObject.optBoolean("keyValue"))
				fieldNames[l] = fieldNames[l] + "$";
			style = ExcelUtil.createCellStyle(workbook, fieldObject.optString("align"),
					fieldObject.optBoolean("autoWrap"), borderStyle);
			format = fieldObject.optString("format");
			if (!StringUtil.isEmpty(format))
				style.setDataFormat(workbook.createDataFormat().getFormat(format));
			if (useDefaultStyle)
				sheet.setDefaultColumnStyle(l + startColumn, style);
			else
				styles[l] = style;
			l++;
		}
		for (i = 0; i < j; i++) {
			object = data.opt(i);
			isObject = object instanceof JSONObject;
			if (isObject)
				jo = (JSONObject) object;
			else
				ja = (JSONArray) object;
			row = sheet.createRow(startRow + i);
			for (k = 0; k < l; k++) {
				cell = row.createCell(k + startColumn);
				if (!useDefaultStyle)
					cell.setCellStyle(styles[k]);
				if (isObject)
					value = JsonUtil.opt(jo, fieldNames[k]);
				else
					value = JsonUtil.opt(ja, k);
				if (value == null)
					value = fieldValues[k];
				if (value == null) {
					// Make the overflow part automatically hidden
					cell.setCellValue("");
				} else {
					switch (fieldTypes[k]) {
					case 0:// date
						if (value instanceof Date) {
							dateValue = (Date) value;
						} else {
							fieldFormat = fieldFormats[k];
							if (fieldFormat == null)
								dateValue = DateUtil.strToDate(value.toString());
							else
								dateValue = fieldFormat.parse(value.toString());
						}
						// truncate milli seconds
						dateValue.setTime((long) Math.floor(dateValue.getTime() / 1000) * 1000);
						cell.setCellValue(dateValue);
						break;
					case 1:// int
						if (value instanceof Number) {
							intValue = ((Number) value).intValue();
						} else {
							intValue = Integer.parseInt(value.toString());
						}
						cell.setCellValue(intValue);
						break;
					case 2: // float => double
						if (value instanceof Number) {
							doubleValue = ((Number) value).doubleValue();
						} else {
							doubleValue = Double.parseDouble(value.toString());
						}
						cell.setCellValue(doubleValue);
						break;
					case 3: // bool
						if (value instanceof Boolean) {
							boolValue = (Boolean) value;
						} else {
							boolValue = StringUtil.parseBoolean(value.toString());
						}
						cell.setCellValue(boolValue);
						break;
					case 4: // string
						cell.setCellValue(value.toString());
						break;
					default:
						if (value instanceof String) {
							// priority
							cell.setCellValue(value.toString());
						} else if (value instanceof Number) {
							doubleValue = ((Number) value).doubleValue();
							cell.setCellValue(doubleValue);
						} else if (value instanceof Date) {
							cell.setCellValue((Date) value);
						} else if (value instanceof Boolean) {
							cell.setCellValue((Boolean) value);
						} else {
							cell.setCellValue(value.toString());
						}
					}
				}
			}
		}
	}

	/**
	 * Create grid title.
	 * @param title The grid title.
	 */
	private void createTitle(String title) {
		var row = sheet.createRow(startRow);
		var cell = row.createCell(startColumn);

		cell.setCellValue(title);
		cell.setCellStyle(ExcelUtil.createTitleStyle(workbook));
	}

	/**
	 * Create sheet columns header.
	 * @param headers Columns header array.
	 */
	private void createHeaders() {
		int i, j, x, y, colspan, rowspan;
		JSONObject header;
		JSONArray processedHeaders = new JSONArray();
		Cell cell, cells[][] = processHeaders(processedHeaders);
		CellStyle style;

		j = processedHeaders.length();
		for (i = 0; i < j; i++) {
			header = processedHeaders.getJSONObject(i);
			x = header.getInt("x");
			y = header.getInt("y");
			colspan = Math.max(header.getInt("colspan"), 0);
			rowspan = Math.max(header.getInt("rowspan"), 0);
			if (colspan > 0 || rowspan > 0) {
				sheet.addMergedRegion(new CellRangeAddress(y + startRow, y + startRow + rowspan,
						x + startColumn, x + startColumn + colspan));
			}
			cell = cells[x][y];
			style = ExcelUtil.createHeaderStyle(workbook,
					StringUtil.select(header.optString("titleAlign"),
							header.optBoolean("leaf") ? "left" : "center"),
					header.optBoolean("titleAutoWrap"));
			cell.setCellStyle(style);
			cell.setCellValue(header.optString("text"));
		}
	}

	/**
	 * Process columns header. Create cells matrix and mark x, y, colspan, rowspan props for each header.
	 * @param headers The processed header.
	 * @return The grid cells matrix.
	 */
	private Cell[][] processHeaders(JSONArray headers) {
		JSONArray leafs = new JSONArray();
		JSONObject node;
		int i, j, k, l, width;
		int flexWidth = Config.getInt("sys.office.flexColumnWidth");
		Row row;
		Cell cell, cells[][];

		markParents(leafs, columns, null, 0);
		j = leafs.length();
		for (i = 0; i < j; i++) {
			node = leafs.getJSONObject(i);
			if (node.has("width")) {
				width = node.getInt("width");
				if (width < 0)
					width = flexWidth * -width;
				sheet.setColumnWidth(i + startColumn, ExcelUtil.getColumnWidthCh(width));
			}
			node.put("leaf", true);
			node.put("rowspan", headerDepth - node.getInt("y"));
			do {
				node.put("colspan", node.getInt("colspan") + 1);
				if (!node.has("x")) {
					node.put("x", i);
					headers.put(node);
				}
			} while ((node = (JSONObject) node.opt("parent")) != null);
		}
		// let 1 based depth
		headerDepth++;
		cells = new Cell[j][headerDepth];
		for (k = 0; k < headerDepth; k++) {
			row = sheet.createRow(k + startRow);
			for (l = 0; l < j; l++) {
				cell = row.createCell(l + startColumn);
				// for border line style
				cell.setCellStyle(ExcelUtil.createHeaderStyle(workbook));
				cells[l][k] = cell;
			}
		}
		columnsCount = cells.length;
		fields = leafs;
		fieldsLength = fields.length();
		return cells;
	}

	/**
	 * Identify the parent of all nodes in the header and their node depths.
	 * @param leafs Child node list.
	 * @param headers Header list.
	 * @param parent Parent node.
	 * @param depth The node depth.
	 */
	private void markParents(JSONArray leafs, JSONArray headers, JSONObject parent, int depth) {
		int i, j = headers.length();
		JSONObject header;
		JSONArray items;

		headerDepth = Math.max(headerDepth, depth);
		for (i = 0; i < j; i++) {
			header = headers.getJSONObject(i);
			header.put("y", depth);
			header.put("colspan", -1);
			header.put("rowspan", -1);
			if (parent != null) {
				header.put("parent", parent);
				parent.put("child", header);
			}
			items = (JSONArray) header.opt("items");
			if (items != null)
				markParents(leafs, items, header, depth + 1);
			else
				leafs.put(header);
		}
	}
}