package com.wb.office;

import java.io.InputStream;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.json.JSONArray;

import com.wb.util.ExcelUtil;
import com.wb.util.SysUtil;

/**
 * Excel sheet wrapper, Perform read and write operations on Excel sheets.
 */
public class ExcelSheet {
	/**
	 * Read data from the first sheet of an excel InputStream.
	 * @param is Excel InputStream.
	 * @return read data.
	 */
	public static JSONArray readData(InputStream is) throws Exception {
		return readData(is, 0);
	}

	/**
	 * Read data from the first sheet of an excel InputStream from the specified row index.
	 * @param is Excel InputStream.
	 * @param firstRow The first row index to read, base on 0.
	 * @return read data.
	 */
	public static JSONArray readData(InputStream is, int firstRow) throws Exception {
		Workbook book = null;

		try {
			book = ExcelUtil.readWorkbook(is);
			var sr = new ExcelSheet(book.getSheetAt(0));
			return sr.read(0, firstRow, -1, -1);
		} finally {
			SysUtil.close(is);
			if (book != null)
				book.close();
		}
	}

	/** The Excel sheet. */
	private Sheet sheet;

	/**
	 * Constructs an {@code ExcelSheet} with the specified sheet.
	 * @param sheet The sheet to be wrap.
	 */
	public ExcelSheet(Sheet sheet) {
		this.sheet = sheet;
	}

	/**
	 * Write table data to the sheet. The first row for writing data must be created, and the subsequent
	 * rows will copy the style of the first row.
	 * @param data The table data to write to the sheet.
	 * @param columnIndex The column index of the first cell.
	 * @param rowIndex The row index of the first cell.
	 */
	public void write(JSONArray data, int columnIndex, int rowIndex) {
		int i, j = data.length(), k, l;
		Row row;
		JSONArray ja;
		Cell cell;
		CellStyle styles[] = null;

		for (i = 0; i < j; i++) {
			ja = (JSONArray) data.opt(i);
			l = ja.length();
			row = sheet.getRow(rowIndex + i);
			if (i == 0) {
				styles = new CellStyle[l];
				for (k = 0; k < l; k++) {
					styles[k] = row.getCell(k).getCellStyle();
				}
			} else {
				for (k = 0; k < l; k++) {
					cell = row.createCell(columnIndex + k);
					cell.setCellStyle(styles[k]);
				}
			}
			for (k = 0; k < l; k++) {
				ExcelUtil.setCellValue(row.getCell(k), ja.opt(k));
			}
		}
	}

	/**
	 * Read data from all rows and all columns.
	 * @return The read data.
	 */
	public JSONArray read() {
		return read(0, 0, -1, -1);
	}

	/**
	 * Read data from start column/row to end column/row.
	 * @param fromColumn From column index base on 0.
	 * @param fromRow From row index base on 0.
	 * @param toColumn To column index base on 0. -1 means the last column.
	 * @param toRow To row index base on 0. -1 means the last row.
	 * @return The read data.
	 */
	public JSONArray read(int fromColumn, int fromRow, int toColumn, int toRow) {
		JSONArray ja = new JSONArray(), rec;
		int i, j, rawToColumn;
		Row row;
		Cell cell;
		Object value;

		rawToColumn = toColumn;
		if (toRow == -1)
			toRow = sheet.getLastRowNum() + 1;
		j = toColumn;
		for (i = fromRow; i < toRow; i++) {
			rec = new JSONArray();
			ja.put(rec);
			row = sheet.getRow(i);
			if (rawToColumn == -1)
				toColumn = row.getLastCellNum();
			for (j = fromColumn; j < toColumn; j++) {
				cell = row.getCell(j);
				value = ExcelUtil.getCellValue(cell);
				rec.put(value);
			}
		}
		return ja;
	}
}
