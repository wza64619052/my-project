package com.wb.office;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFFooter;
import org.apache.poi.xwpf.usermodel.XWPFHeader;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.json.JSONObject;

import com.wb.util.StringUtil;

/**
 * Core Word document handler.
 * Encapsulates XWPFDocument and provides placeholder replacement logic.
 */
public class WordDocument implements AutoCloseable {
	/** POI native document object */
	private final XWPFDocument document;

	/**
	 * Load document from file path.
	 * @param file template file.
	 * @throws IOException if file read fails
	 */
	public WordDocument(File file) throws IOException {
		try (InputStream is = new FileInputStream(file)) {
			this.document = new XWPFDocument(is);
		}
	}

	/**
	 * Load document from input stream.
	 * @param inputStream template input stream
	 * @throws IOException if stream read fails
	 */
	public WordDocument(InputStream inputStream) throws IOException {
		this.document = new XWPFDocument(inputStream);
	}

	/**
	 * Replace all placeholders in the document with values from params.
	 * Covers body paragraphs, tables, headers and footers.
	 * @param params parameters object.
	 */
	public void replaceParams(JSONObject params) {
		if (params == null || params.isEmpty()) {
			return;
		}
		// Process body paragraphs
		for (XWPFParagraph paragraph : document.getParagraphs()) {
			replaceParagraph(paragraph, params);
		}

		// Process body tables
		for (XWPFTable table : document.getTables()) {
			processTable(table, params);
		}

		// Process headers (paragraphs + inner tables)
		for (XWPFHeader header : document.getHeaderList()) {
			for (XWPFParagraph paragraph : header.getParagraphs()) {
				replaceParagraph(paragraph, params);
			}
			for (XWPFTable table : header.getTables()) {
				processTable(table, params);
			}
		}

		// Process footers (paragraphs + inner tables)
		for (XWPFFooter footer : document.getFooterList()) {
			for (XWPFParagraph paragraph : footer.getParagraphs()) {
				replaceParagraph(paragraph, params);
			}
			for (XWPFTable table : footer.getTables()) {
				processTable(table, params);
			}
		}
	}

	@Override
	public void close() throws IOException {
		document.close();
	}

	/**
	 * Get internal POI document object for advanced operation.
	 * @return XWPFDocument instance
	 */
	public XWPFDocument getDocument() {
		return document;
	}

	/**
	 * Write document to file.
	 * @param outputfile output file
	 * @throws IOException if write fails
	 */
	public void write(File outputfile) throws IOException {
		try (OutputStream os = new FileOutputStream(outputfile)) {
			write(os);
		}
	}

	/**
	 * Write document to output stream.
	 * @param outputStream target output stream
	 * @throws IOException if write fails
	 */
	public void write(OutputStream outputStream) throws IOException {
		document.write(outputStream);
		outputStream.flush();
	}

	/**
	 * Process all cells in a table.
	 */
	private void processTable(XWPFTable table, JSONObject params) {
		for (XWPFTableRow row : table.getRows()) {
			for (XWPFTableCell cell : row.getTableCells()) {
				for (XWPFParagraph paragraph : cell.getParagraphs()) {
					replaceParagraph(paragraph, params);
				}
			}
		}
	}

	/**
	 * Replace placeholders in a single paragraph.
	 * Merges all runs to handle split placeholders, preserves first run formatting.
	 */
	private void replaceParagraph(XWPFParagraph paragraph, JSONObject params) {
		List<XWPFRun> runs = paragraph.getRuns();
		if (runs == null || runs.isEmpty()) {
			return;
		}
		String text, newText;

		for (XWPFRun run : runs) {
			text = run.getText(0);
			if (StringUtil.isEmpty(text))
				continue;
			newText = StringUtil.replaceParams(text, params);
			if (!text.equals(newText)) {
				run.setText(newText, 0);
			}
		}
	}
}