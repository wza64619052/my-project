package com.wb.office;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Iterator;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FontUnderline;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.json.JSONArray;
import org.json.JSONObject;

import com.wb.common.Config;
import com.wb.util.ExcelUtil;
import com.wb.util.StringUtil;

public class ExcelForm {
	/**
	 * Get HTML script from Excel file.
	 * @param excelFile Excel Excel template file.
	 * @param sheetName Sheet name. null means the first sheet.
	 * @return HTML script.
	 */
	public static String getHtml(File excelFile, String sheetName) throws Exception {
		return getHtml(null, excelFile, sheetName, null, null);
	}

	/**
	 * Get HTML script from Excel stream.
	* @param inputStream Excel Excel template file input stream.
	 * @param sheetName Sheet name. null means the first sheet.
	 * @return HTML script.
	 */
	public static String getHtml(InputStream inputStream, String sheetName) throws Exception {
		return getHtml(null, inputStream, sheetName, null, null);
	}

	/**
	 * Get HTML script from Excel file.
	 * @param params The parameters object used to fill in the sheet.
	 * @param excelFile Excel Excel template file.
	 * @param sheetName Sheet name. null means the first sheet.
	 * @param excelFormAlign Excel form alignment. Valid value is "left", "center" or "right".
	 * @param fillRowConfigs Fill rows configs.
	 * @return HTML script.
	 */
	public static String getHtml(JSONObject params, File excelFile, String sheetName, String excelFormAlign,
			JSONArray fillRowConfigs) throws Exception {
		FileInputStream is = new FileInputStream(excelFile);
		try {
			return getHtml(params, is, sheetName, excelFormAlign, fillRowConfigs);
		} finally {
			is.close();
		}
	}

	/**
	 * Get HTML script from Excel file.
	 * @param params The parameters object used to fill in the sheet.
	 * @param inputStream Excel Excel template file input stream.
	 * @param sheetName Sheet name. null means the first sheet.
	 * @param excelFormAlign Excel form alignment. Valid value is "left", "center" or "right".
	 * @param fillRowConfigs Fill rows configs.
	 * @return HTML script.
	 */
	public static String getHtml(JSONObject params, InputStream inputStream, String sheetName,
			String excelFormAlign, JSONArray fillRowConfigs) throws Exception {
		Workbook book;
		XSSFSheet sheet;
		XSSFRow row;
		XSSFCell cell;
		XSSFCellStyle style;
		Iterator<Row> rows;
		Iterator<Cell> cells;
		String value, alignHtml;
		StringBuilder tableHtml = new StringBuilder(), rowsHtml = new StringBuilder();
		int i, lastCol, lastRow, defaultHeight, tableWidth, columnWidth, columnIndex, rowIndex, spanXY[],
				maxColumnIndex;
		boolean isNumericCell;
		Object mergeRegion[];

		book = ExcelUtil.readWorkbook(inputStream);
		try {
			if (sheetName == null)
				sheet = (XSSFSheet) book.getSheetAt(0);
			else
				sheet = (XSSFSheet) book.getSheet(sheetName);
			if (fillRowConfigs != null)
				ExcelUtil.fillRows(sheet, params, fillRowConfigs);
			maxColumnIndex = ExcelUtil.getMaxColumnIndex(sheet);
			defaultHeight = ExcelUtil.getPixelHeight(sheet.getDefaultRowHeight());
			mergeRegion = ExcelUtil.getMergeRegion(sheet);
			rows = sheet.rowIterator();
			lastRow = 0;
			while (rows.hasNext()) {
				row = (XSSFRow) rows.next();
				rowIndex = row.getRowNum();
				fillTR(rowsHtml, lastRow, rowIndex, defaultHeight, maxColumnIndex);
				lastRow = rowIndex + 1;
				cells = row.cellIterator();
				rowsHtml.append("<tr height=\"");
				rowsHtml.append(ExcelUtil.getPixelHeight(row.getHeight()));
				rowsHtml.append("px\">");
				lastCol = 0;
				while (cells.hasNext()) {
					cell = (XSSFCell) cells.next();
					columnIndex = cell.getColumnIndex();
					spanXY = getSpanXY(mergeRegion, columnIndex, rowIndex);
					fillTD(rowsHtml, lastCol, columnIndex);
					lastCol = columnIndex + 1;
					if (spanXY[0] == -1)
						continue;
					style = cell.getCellStyle();
					if (spanXY[0] > 1)
						lastCol += spanXY[0];
					rowsHtml.append("<td");
					if (spanXY[0] > 1) {
						rowsHtml.append(" colspan=\"");
						rowsHtml.append(spanXY[0]);
						rowsHtml.append("\"");
					}
					if (spanXY[1] > 1) {
						rowsHtml.append(" rowspan=\"");
						rowsHtml.append(spanXY[1]);
						rowsHtml.append("\"");
					}
					rowsHtml.append(" style=\"overflow:hidden;white-space:pre-wrap;");
					isNumericCell = ExcelUtil.isNumericCell(cell);
					if (style != null) {
						if (spanXY[0] > 1 || spanXY[1] > 1)
							rowsHtml.append(toHTMLStyle(style,
									sheet.getRow(rowIndex + spanXY[1] - 1)
											.getCell(columnIndex + spanXY[0] - 1).getCellStyle(),
									isNumericCell));
						else
							rowsHtml.append(toHTMLStyle(style, style, isNumericCell));
					}
					rowsHtml.append("\">");
					value = ExcelUtil.getDisplayText(cell);
					if (!isNumericCell) {
						value = StringUtil.replaceParams(value, params);
						if (value.startsWith("{") && value.endsWith("}")) {
							if (value.indexOf(':') == -1) {
								value = "<div obj=\"" + value.substring(1, value.length() - 1).trim()
										+ "\"></div>";
							} else {
								value = "<div obj=" + StringUtil.quote(value) + "></div>";
							}
						} else {
							if (value.startsWith("\\{"))
								value = value.substring(1);
						}
					}
					rowsHtml.append(value);
					rowsHtml.append("</td>");
				}
				fillTD(rowsHtml, lastCol, maxColumnIndex);
				rowsHtml.append("</tr>");
			}
			tableWidth = 0;
			tableHtml.append("<tr style=\"height:0;\">");
			for (i = 0; i < maxColumnIndex; i++) {
				columnWidth = ExcelUtil.getPixelWidth(sheet.getColumnWidth(i));
				tableHtml.append("<td style=\"border:none;padding:0;width:");
				tableHtml.append(columnWidth);
				tableHtml.append("px;\"></td>");
				tableWidth += columnWidth;
			}
			tableHtml.append("</tr>");
			if ("left".equals(excelFormAlign))
				alignHtml = "margin-left:0;margin-right:auto;";
			else if ("right".equals(excelFormAlign))
				alignHtml = "margin-left:auto;margin-right:0;";
			else
				alignHtml = "margin-left:auto;margin-right:auto;";
			tableHtml.insert(0, "<div style=\"padding:10px;width:" + (tableWidth + 20) + "px;"
					+ (Config.plainColor ? "" : "background:#fff;")
					+ "\"><table class=\"w-x-form\" style=\"height:1px;margin-top:0;margin-bottom:0;"
					+ alignHtml
					+ "table-layout:fixed;border-collapse:collapse;\" cellspacing=\"0\" cellpadding=\"5\" width=\""
					+ Integer.toString(tableWidth) + "px\">");
			tableHtml.append(rowsHtml);
			tableHtml.append("</table></div>");
		} finally {
			book.close();
		}
		return tableHtml.toString();
	}

	/**
	 * Add empty cells to maintain the correct position for subsequent cells.
	 * @param html Html output buffer.
	 * @param fromIndex From index.
	 * @param toIndex To index.
	 */
	private static void fillTD(StringBuilder html, int fromIndex, int toIndex) {
		int i;

		for (i = fromIndex; i < toIndex; i++) {
			html.append("<td></td>");
		}
	}

	/**
	 * Add empty rows to maintain the correct position for subsequent rows.
	 * @param html Html output buffer.
	 * @param fromIndex From index.
	 * @param toIndex To index.
	 * @param defaultRowHeight Default row height.
	 * @param maxColumnIndex Max column index.
	 */
	private static void fillTR(StringBuilder html, int fromIndex, int toIndex, int defaultRowHeight,
			int maxColumnIndex) {
		int i;

		for (i = fromIndex; i < toIndex; i++) {
			html.append("<tr height=\"");
			html.append(defaultRowHeight);
			html.append("px\"><td colspan=\"");
			html.append(maxColumnIndex);
			html.append("\"></tr>");
		}
	}

	/**
	 * Returns different information based on whether the cells specified by the row and column numbers
	 * are within the merged cell range. If it is in the first cell of the merge area, return the 
	 * [colspan, rowspan] information of that cell. If located in another merge area, return [-1, -1].
	 * If not in the merge area, return [-2, -2].
	 * @param mergeRegion Merge region data.
	 * @param columnIndex Column index.
	 * @param rowIndex Row index.
	 * @return Merged data.
	 */
	private static int[] getSpanXY(Object[] mergeRegion, int columnIndex, int rowIndex) {
		int info[], result[] = { -2, -2 };
		for (Object obj : mergeRegion) {
			info = (int[]) obj;

			if (columnIndex == info[0] && rowIndex == info[1]) {
				result[0] = info[2] - info[0] + 1;
				result[1] = info[3] - info[1] + 1;
				return result;
			}
			if (!(columnIndex < info[0] || columnIndex > info[2] || rowIndex < info[1]
					|| rowIndex > info[3])) {
				result[0] = -1;
				result[1] = -1;
			}
		}
		return result;
	}

	/**
	 * Convert Excel cell style to HTML style.
	 * @param style Cell style.
	 * @param lastStyle The last cell style.
	 * @param isNumber Whether is a number cell.
	 * @return HTML style.
	 */
	private static String toHTMLStyle(XSSFCellStyle style, XSSFCellStyle lastStyle, boolean isNumber) {
		StringBuilder buf = new StringBuilder();
		var font = style.getFont();
		XSSFColor color;
		String rgb, value;

		value = toHtmlAlign(style.getAlignment(), isNumber ? "right" : "left");
		if (!"left".equals(value)) {
			buf.append("text-align:");
			buf.append(value);
			buf.append(';');
		}
		value = toHtmlVerticalAlign(style.getVerticalAlignment(), "middle");
		// fixed poi bug
		if (Config.bottomToMiddle && "bottom".equals(value))
			value = "middle";
		if (!"middle".equals(value)) {
			buf.append("vertical-align:");
			buf.append(value);
			buf.append(';');
		}
		buf.append("font-family:");
		buf.append(font.getFontName());
		buf.append(";font-size:");
		buf.append(font.getFontHeightInPoints());
		buf.append("pt;");
		if (font.getBold())
			buf.append("font-weight:bold;");
		if (!Config.plainColor) {
			rgb = getRGBColor(font.getXSSFColor());
			if (rgb != null) {
				buf.append("color:");
				buf.append(rgb);
				buf.append(';');
			}
			color = style.getFillForegroundXSSFColor();
			if (color != null) {
				rgb = getRGBColor(color);
				if (rgb != null) {
					buf.append("background-color:");
					buf.append(rgb);
					buf.append(';');
				}
			}
		}
		if (font.getItalic())
			buf.append("font-style:italic;");
		if (font.getStrikeout())
			buf.append("text-decoration:line-through;");
		else if (FontUnderline.valueOf(font.getUnderline()) != FontUnderline.NONE)
			buf.append("text-decoration:underline;");
		buf.append("border-top:");
		buf.append(getBorderStyle(style.getBorderTop(), style.getTopBorderXSSFColor()));
		buf.append(";border-right:");
		buf.append(getBorderStyle(lastStyle.getBorderRight(), lastStyle.getRightBorderXSSFColor()));
		buf.append(";border-bottom:");
		buf.append(getBorderStyle(lastStyle.getBorderBottom(), lastStyle.getBottomBorderXSSFColor()));
		buf.append(";border-left:");
		buf.append(getBorderStyle(style.getBorderLeft(), style.getLeftBorderXSSFColor()));
		buf.append(';');
		return buf.toString();
	}

	/**
	 * Get the horizontal alignment value of Excel cell to the corresponding HTML horizontal alignment string.
	 * @param align Excel align.
	 * @param defaultAlign Default html align.
	 * @return HTML align.
	 */
	private static String toHtmlAlign(HorizontalAlignment align, String defaultAlign) {
		switch (align) {
		case LEFT:
			return "left";
		case CENTER:
			return "center";
		case RIGHT:
			return "right";
		case JUSTIFY:
			return "justify";
		default:
			return defaultAlign;
		}
	}

	/**
	 * Get the vertical alignment value of Excel cell to the corresponding HTML vertical alignment string.
	 * @param align Excel align.
	 * @param defaultAlign Default html align.
	 * @return HTML align.
	 */
	private static String toHtmlVerticalAlign(VerticalAlignment align, String defaultAlign) {
		switch (align) {
		case TOP:
			return "top";
		case CENTER:
			return "middle";
		case BOTTOM:
			return "bottom";
		default:
			return defaultAlign;
		}
	}

	/**
	 * Convert Excel color to RGB format color string.
	 * @param color Excel color
	 * @return RGB color string. Returns null if not available.
	 */
	private static String getRGBColor(XSSFColor color) {
		if (color == null)
			return null;
		int red, green, blue;
		byte[] xrgb = color.getRGBWithTint();

		if (xrgb == null)
			return null;
		red = (xrgb[0] < 0) ? (xrgb[0] + 256) : xrgb[0];
		green = (xrgb[1] < 0) ? (xrgb[1] + 256) : xrgb[1];
		blue = (xrgb[2] < 0) ? (xrgb[2] + 256) : xrgb[2];
		return String.format("#%02x%02x%02x", red, green, blue);
	}

	/**
	 * Get HTML border style from Excel border style.
	 * @param border Excel border style.
	 * @param color Excel Border color.
	 * @return HTML border style.
	 */
	private static String getBorderStyle(BorderStyle border, XSSFColor color) {
		String width, style, rgb;

		switch (border) {
		case DOTTED:
		case HAIR:
			width = "thin";
			style = "dotted";
			break;
		case DASH_DOT:
		case DASH_DOT_DOT:
		case SLANTED_DASH_DOT:
		case DASHED:
			width = "thin";
			style = "dashed";
			break;
		case DOUBLE:
			width = "thin";
			style = "double";
			break;
		case MEDIUM:
			width = "medium";
			style = "solid";
			break;
		case MEDIUM_DASH_DOT:
		case MEDIUM_DASH_DOT_DOT:
		case MEDIUM_DASHED:
			width = "medium";
			style = "dashed";
			break;
		case NONE:
			return "none";
		case THICK:
			width = "thick";
			style = "solid";
			break;
		default:
			width = "thin";
			style = "solid";
		}
		if (Config.plainColor) {
			return String.format("%s %s", width, style);
		} else {
			rgb = getRGBColor(color);
			if (rgb == null)
				rgb = "black";
			return String.format("%s %s %s !important", width, style, rgb);
		}
	}
}