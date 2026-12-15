package com.wb.util;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.util.Base64;
import java.util.List;

import javax.xml.namespace.QName;

import org.apache.poi.sl.usermodel.PictureData.PictureType;
import org.apache.poi.xwpf.usermodel.BodyElementType;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.UnderlinePatterns;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFFooter;
import org.apache.poi.xwpf.usermodel.XWPFHeader;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFPicture;
import org.apache.poi.xwpf.usermodel.XWPFPictureData;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFRun.FontCharRange;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.apache.xmlbeans.XmlCursor;
import org.json.JSONObject;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBackground;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTR;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSpacing;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTbl;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblGridCol;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTc;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHexColor;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STLineSpacingRule;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;

import com.wb.office.SimpleNumbering;
import com.wb.office.WordDocument;

/**
 * Static utility class for Word processing.
 */
public class WordUtil {
	/**
	 * Process template and export to file.
	 * @param file template file
	 * @param params placeholder key-value params
	 * @param outputFile output file
	 * @throws IOException if I/O error occurs
	 */
	public static void process(File file, JSONObject params, File outputFile) throws IOException {
		try (WordDocument doc = new WordDocument(file)) {
			doc.replaceParams(params);
			doc.write(outputFile);
		}
	}

	/**
	 * Process template and export to stream.
	 * @param file template file
	 * @param params placeholder key-value params
	 * @param outputStream target output stream
	 * @throws IOException if I/O error occurs
	 */
	public static void process(File file, JSONObject params, OutputStream outputStream) throws IOException {
		try (WordDocument doc = new WordDocument(file)) {
			doc.replaceParams(params);
			doc.write(outputStream);
		}
	}

	/**
	 * Process template and write to output stream.
	 * @param templateStream template input stream
	 * @param params placeholder key-value params
	 * @param outputFile output file
	 * @throws IOException if I/O error occurs
	 */
	public static void process(InputStream templateStream, JSONObject params, File outputFile)
			throws IOException {
		try (WordDocument doc = new WordDocument(templateStream)) {
			doc.replaceParams(params);
			doc.write(outputFile);
		}
	}

	/**
	 * Process template and write to output stream.
	 * @param templateStream template input stream
	 * @param params placeholder key-value params
	 * @param outputStream target output stream
	 * @throws IOException if I/O error occurs
	 */
	public static void process(InputStream templateStream, JSONObject params, OutputStream outputStream)
			throws IOException {
		try (WordDocument doc = new WordDocument(templateStream)) {
			doc.replaceParams(params);
			doc.write(outputStream);
		}
	}

	/**
	 * Convert template to HTML string with Base64 embedded images.
	 * @param file template file
	 * @param params placeholder key-value params
	 * @return complete HTML string
	 * @throws IOException if I/O error occurs
	 */
	public static String toHtml(File file, JSONObject params) throws IOException {
		try (WordDocument doc = new WordDocument(file)) {
			doc.replaceParams(params);
			return docToHtml(doc);
		}
	}

	/**
	 * Convert template to HTML string with Base64 embedded images.
	 * @param file template file
	 * @return complete HTML string
	 * @throws IOException if I/O error occurs
	 */
	public static String toHtml(File file) throws IOException {
		try (WordDocument doc = new WordDocument(file)) {
			return docToHtml(doc);
		}
	}

	/**
	 * Convert template to HTML string with Base64 embedded images (stream version).
	 * @param templateStream template input stream
	 * @param params placeholder key-value params
	 * @return complete HTML string
	 * @throws IOException if I/O error occurs
	 */
	public static String toHtml(InputStream templateStream, JSONObject params) throws IOException {
		try (WordDocument doc = new WordDocument(templateStream)) {
			doc.replaceParams(params);
			return docToHtml(doc);
		}
	}

	/**
	 * Convert template to HTML string with Base64 embedded images (stream version).
	 * @param templateStream template input stream
	 * @return complete HTML string
	 * @throws IOException if I/O error occurs
	 */
	public static String toHtml(InputStream templateStream) throws IOException {
		try (WordDocument doc = new WordDocument(templateStream)) {
			return docToHtml(doc);
		}
	}

	/**
	 * Convert document to HTML string.
	 * All embedded images are converted to Base64 and inlined in <img> tags.
	 * @param doc target WordDocument
	 * @return complete HTML string
	 */
	public static String docToHtml(WordDocument doc) {
		XWPFDocument document = doc.getDocument();
		StringBuilder html = new StringBuilder();
		SimpleNumbering numberingCtx = new SimpleNumbering(document);
		double paperTotalWidthPt = 595.25D;
		double paddingTopPt = 72.0D;
		double paddingBottomPt = 72.0D;
		double paddingLeftPt = 72.0D;
		double paddingRightPt = 72.0D;
		String pageBgColor = "#fff";
		String defaultTextColor = "#000";

		CTSectPr sectPr = document.getDocument().getBody().getSectPr();
		if (sectPr != null) {
			CTPageSz pgSz = sectPr.getPgSz();
			CTPageMar pgMar = sectPr.getPgMar();
			if (pgSz != null && pgMar != null) {
				if (pgSz.getW() != null) {
					paperTotalWidthPt = ((BigInteger) pgSz.getW()).longValue() / 20.0D;
				}
				if (pgMar.getTop() != null) {
					paddingTopPt = ((BigInteger) pgMar.getTop()).longValue() / 20.0D;
				}
				if (pgMar.getBottom() != null) {
					paddingBottomPt = ((BigInteger) pgMar.getBottom()).longValue() / 20.0D;
				}
				if (pgMar.getLeft() != null) {
					paddingLeftPt = ((BigInteger) pgMar.getLeft()).longValue() / 20.0D;
				}
				if (pgMar.getRight() != null) {
					paddingRightPt = ((BigInteger) pgMar.getRight()).longValue() / 20.0D;
				}
			}
		}
		CTBackground bg = document.getDocument().getBackground();
		if (bg != null && bg.getColor() != null) {
			Object colorObj = bg.getColor();
			if (colorObj instanceof STHexColor) {
				STHexColor hexColor = (STHexColor) colorObj;
				String colorStr = hexColor.getStringValue();
				if (colorStr != null && !colorStr.trim().isEmpty()) {
					pageBgColor = "#" + colorStr;
				}
			}
		}
		html.append("<div style=\"").append("background-color:").append(pageBgColor).append(";color:")
				.append(defaultTextColor).append(";").append("width:min(100%,")
				.append(String.format("%.2f", paperTotalWidthPt)).append("pt);").append("padding:")
				.append(String.format("%.2f", paddingTopPt)).append("pt ")
				.append(String.format("%.2f", paddingRightPt)).append("pt ")
				.append(String.format("%.2f", paddingBottomPt)).append("pt ")
				.append(String.format("%.2f", paddingLeftPt)).append("pt;")
				.append("margin:40px auto;box-sizing:border-box;\">");
		List<XWPFHeader> headerList = document.getHeaderList();
		List<IBodyElement> elems;
		for (XWPFHeader header : headerList) {
			elems = header.getBodyElements();
			for (IBodyElement elem : elems) {
				if (elem.getElementType() == BodyElementType.PARAGRAPH) {
					html.append(paragraphToHtml((XWPFParagraph) elem, numberingCtx));
				} else if (elem.getElementType() == BodyElementType.TABLE) {
					html.append(tableToHtml((XWPFTable) elem, numberingCtx));
				}
			}
		}
		List<IBodyElement> bodyElements = document.getBodyElements();
		XWPFParagraph paragraph;
		XWPFTable table;
		for (IBodyElement element : bodyElements) {
			if (element.getElementType() == BodyElementType.PARAGRAPH) {
				paragraph = (XWPFParagraph) element;
				html.append(paragraphToHtml(paragraph, numberingCtx));
			} else if (element.getElementType() == BodyElementType.TABLE) {
				table = (XWPFTable) element;
				html.append(tableToHtml(table, numberingCtx));
			}
		}
		List<XWPFFooter> footerList = document.getFooterList();
		for (XWPFFooter footer : footerList) {
			elems = footer.getBodyElements();
			for (IBodyElement elem : elems) {
				if (elem.getElementType() == BodyElementType.PARAGRAPH) {
					html.append(paragraphToHtml((XWPFParagraph) elem, numberingCtx));
				} else if (elem.getElementType() == BodyElementType.TABLE) {
					html.append(tableToHtml((XWPFTable) elem, numberingCtx));
				}
			}
		}
		html.append("</div>");
		return html.toString();
	}

	/**
	 * Convert paragraph to HTML <p> element with basic inline styling.
	 * @param numberingCtx Number context.
	 */
	private static String paragraphToHtml(XWPFParagraph paragraph, SimpleNumbering numberingCtx) {
		StringBuilder sb;
		StringBuilder pStyle;
		boolean hasContent;
		ParagraphAlignment alignment;
		String alignValue;
		CTSpacing spacing;
		CTBorder bottomBorder;
		List<XWPFRun> runs;

		sb = new StringBuilder();
		pStyle = new StringBuilder();
		hasContent = false;
		// Paragraph horizontal alignment
		alignment = paragraph.getAlignment();
		alignValue = alignment != null ? alignment.name().toLowerCase() : "left";
		pStyle.append("text-align:").append(alignValue).append(";");
		int firstLineIndent = paragraph.getIndentationFirstLine();
		if (firstLineIndent > 0) {
			pStyle.append("text-indent:2em;");
		}
		// Native Word paragraph spacing (before / after / line height)
		spacing = paragraph.getCTP().getPPr() != null ? paragraph.getCTP().getPPr().getSpacing() : null;
		if (spacing != null) {
			// Top margin (space before paragraph), unit: twip -> px (96 DPI)
			if (spacing.getBefore() != null) {
				double marginTop;
				marginTop = ((BigInteger) spacing.getBefore()).longValue() / 15.0;
				pStyle.append("margin-top:").append(marginTop).append("px;");
			}
			// Bottom margin (space after paragraph)
			if (spacing.getAfter() != null) {
				double marginBottom;
				marginBottom = ((BigInteger) spacing.getAfter()).longValue() / 15.0;
				pStyle.append("margin-bottom:").append(marginBottom).append("px;");
			}
			// Line height rule
			if (spacing.getLine() != null) {
				if (spacing.getLineRule() == STLineSpacingRule.AUTO) {
					// Multiple line height, unit: 1/240 line -> multiplier
					double lineHeight;
					lineHeight = ((BigInteger) spacing.getLine()).longValue() / 240.0;
					if (lineHeight < 0.8) {
						lineHeight = 1.5;
					}
					pStyle.append("line-height:").append(lineHeight).append(";");
				} else {
					// Exact fixed line height, unit: twip -> px
					double lineHeight;
					lineHeight = ((BigInteger) spacing.getLine()).longValue() / 15.0;
					if (lineHeight < 12) {
						lineHeight = 12;
					}
					pStyle.append("line-height:").append(lineHeight).append("px;");
				}
			} else {
				// Explicit single line height fallback when spacing exists but no line value
				pStyle.append("line-height:2;");
			}
		} else {
			// Default: match Word single line height + zero paragraph spacing
			pStyle.append("margin:0;line-height:2;");
		}

		// Paragraph bottom border (for fill lines and title dividers)
		if (paragraph.getCTP().getPPr() != null && paragraph.getCTP().getPPr().getPBdr() != null) {
			bottomBorder = paragraph.getCTP().getPPr().getPBdr().getBottom();
			if (bottomBorder != null && bottomBorder.getVal() != STBorder.NONE) {
				String borderColor;
				double borderWidth;

				borderColor = bottomBorder.getColor() != null ? "#" + bottomBorder.getColor() : "#000000";
				borderWidth = bottomBorder.getSz() != null ? bottomBorder.getSz().longValue() / 8.0 : 1.0;
				pStyle.append("border-bottom:").append(borderWidth).append("px solid ").append(borderColor)
						.append(";");
			}
		}
		sb.append("<p style=\"").append(pStyle).append("\">");
		String numPrefix = numberingCtx.getPrefix(paragraph);
		if (!numPrefix.isBlank()) {
			sb.append("<span>").append(StringUtil.toHTML(numPrefix)).append("</span>");
		}
		String text;
		CTR ctr;
		List<XWPFPicture> pictures;
		QName qName;
		// Render all runs in paragraph
		runs = paragraph.getRuns();
		if (runs != null) {
			for (XWPFRun run : runs) {
				ctr = run.getCTR();
				if (ctr != null) {
					try (XmlCursor cursor = ctr.newCursor()) {
						cursor.selectPath("./*");
						while (cursor.hasNextSelection()) {
							cursor.toNextSelection();
							qName = cursor.getName();
							if (qName != null && "tab".equals(qName.getLocalPart())) {
								sb.append(
										"&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;");
							}
						}
					}
				}
				text = run.getText(0);
				if (text != null && !text.isEmpty()) {
					sb.append(runToStyledSpan(text, run));
					hasContent = true;
				}
				pictures = run.getEmbeddedPictures();
				if (pictures != null && !pictures.isEmpty()) {
					for (XWPFPicture pic : pictures) {
						sb.append(pictureToBase64Img(pic));
					}
					hasContent = true;
				}
			}
		}
		// Placeholder for empty paragraph to preserve blank line height
		if (!hasContent) {
			sb.append("&nbsp;");
		}
		sb.append("</p>");
		return sb.toString();
	}

	/**
	 * Wrap text with run formatting as inline CSS styles.
	 */
	private static String runToStyledSpan(String text, XWPFRun run) {
		text = StringUtil.toHTML(text);
		StringBuilder style = new StringBuilder();

		// Bold & italic
		if (run.isBold()) {
			style.append("font-weight:bold;");
		}
		if (run.isItalic()) {
			style.append("font-style:italic;");
		}
		if (run.getUnderline() != null && run.getUnderline() != UnderlinePatterns.NONE) {
			style.append("text-decoration:underline;");
		}
		// Font size: get effective size with fallback
		Double fontSize = getEffectiveFontSize(run);
		if (fontSize != null)
			style.append("font-size:").append(fontSize).append("pt;");

		String fontFamily = getEffectiveFontFamily(run);
		if (fontFamily != null && !fontFamily.isBlank()) {
			style.append("font-family:'").append(fontFamily).append("';");
		}
		// Font color
		String color = run.getColor();
		if (color != null && !color.isEmpty()) {
			style.append("color:#").append(color).append(";");
		}
		if (style.length() == 0) {
			return text;
		}
		return "<span style=\"" + style + "\">" + text + "</span>";
	}

	/**
	 * Get effective font family.
	 */
	private static String getEffectiveFontFamily(XWPFRun run) {
		String eastAsiaFont = run.getFontFamily(FontCharRange.eastAsia);
		if (eastAsiaFont != null && !eastAsiaFont.isBlank()) {
			return eastAsiaFont;
		}
		// Fallback to western / default font
		String ansiFont = run.getFontFamily(FontCharRange.hAnsi);
		if (ansiFont != null && !ansiFont.isBlank()) {
			return ansiFont;
		}
		return run.getFontFamily();
	}

	/**
	 * Get effective font size in points (pt).
	 * Fallback to document default size when run has no explicit size.
	 */
	private static Double getEffectiveFontSize(XWPFRun run) {
		Double size = run.getFontSizeAsDouble();
		// getFontSizeAsDouble returns standard points directly
		if (size != null && size != -1.0) {
			return size;
		}
		return null;
	}

	/**
	 * Convert embedded picture to Base64 <img> tag.
	 */
	private static String pictureToBase64Img(XWPFPicture picture) {
		XWPFPictureData data = picture.getPictureData();
		if (data == null) {
			return "";
		}
		String base64 = Base64.getEncoder().encodeToString(data.getData());
		String contentType = getImageMimeType(data.getPictureType());
		return "<img src=\"data:" + contentType + ";base64," + base64 + "\" style=\"max-width:100%;\" />";
	}

	/**
	 * Get MIME type for image format.
	 */
	private static String getImageMimeType(int pictureType) {
		try {
			PictureType type = PictureType.forNativeID(pictureType);
			return type.contentType;
		} catch (IllegalArgumentException e) {
			return "image/png";
		}
	}

	/**
	 * Convert table to HTML <table> element.
	 * @param numberingCtx numbering context.
	 */
	private static String tableToHtml(XWPFTable table, SimpleNumbering numberingCtx) {
		StringBuilder sb = new StringBuilder();

		sb.append("<table cellspacing=\"0\" cellpadding=\"0\" ")
				.append("style=\"border-collapse:collapse;margin:10px 0;width:100%;table-layout:fixed;\">");
		CTTbl ctTbl = table.getCTTbl();
		List<CTTblGridCol> gridColList = null;
		long totalTwips = 0;
		if (ctTbl.getTblGrid() != null) {
			gridColList = ctTbl.getTblGrid().getGridColList();
			for (CTTblGridCol gridCol : gridColList) {
				totalTwips += ((BigInteger) gridCol.getW()).longValue();
			}
		}
		long colTwips;
		double pct;

		if (gridColList != null && totalTwips > 0) {
			sb.append("<colgroup>");
			for (CTTblGridCol gridCol : gridColList) {
				colTwips = ((BigInteger) gridCol.getW()).longValue();
				pct = (colTwips * 100.0D) / totalTwips;
				sb.append("<col style=\"width:").append(String.format("%.2f", pct)).append("%;\">");
			}
			sb.append("</colgroup>");
		}
		CTTc ctTc;
		CTTcPr tcPr;
		int colSpan, rowSpan;
		STMerge.Enum vMerge;

		for (XWPFTableRow row : table.getRows()) {
			sb.append("<tr>");
			for (XWPFTableCell cell : row.getTableCells()) {
				ctTc = cell.getCTTc();
				tcPr = ctTc.getTcPr();
				colSpan = 1;
				rowSpan = 1;
				if (tcPr != null) {
					if (tcPr.isSetGridSpan()) {
						colSpan = tcPr.getGridSpan().getVal().intValue();
					}
					if (tcPr.isSetVMerge()) {
						vMerge = tcPr.getVMerge().getVal();
						if (STMerge.CONTINUE.equals(vMerge)) {
							continue;
						}
						if (STMerge.RESTART.equals(vMerge)) {
							rowSpan = 2;
						}
					}
				}
				sb.append("<td style=\"border:1px solid #333;padding:6px;vertical-align:middle;\"");
				if (colSpan > 1) {
					sb.append(" colspan=\"").append(colSpan).append("\"");
				}
				if (rowSpan > 1) {
					sb.append(" rowspan=\"").append(rowSpan).append("\"");
				}
				sb.append(">");
				for (XWPFParagraph p : cell.getParagraphs()) {
					sb.append(paragraphToHtml(p, numberingCtx));
				}
				sb.append("</td>");
			}
			sb.append("</tr>");
		}
		sb.append("</table>");
		return sb.toString();
	}
}
