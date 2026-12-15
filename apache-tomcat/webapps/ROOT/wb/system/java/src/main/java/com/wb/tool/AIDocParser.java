package com.wb.tool;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Shape;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFPictureData;
import org.apache.poi.xslf.usermodel.XSLFPictureShape;
import org.apache.poi.xslf.usermodel.XSLFShape;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTextShape;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFPicture;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFPicture;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

import com.wb.common.Config;

/**
 * A universal AI document parser that converts Word, Excel, PDF, PPT, TXT, and image files
 * into a unified {@link DocumentParseResult}.
 * <p>
 * This class is independent of any specific AI API format and can be seamlessly
 * invoked from GraalVM JavaScript to assemble prompts.
 */
public class AIDocParser {
	/**
	 * Represents the unified result of a document parsing operation.
	 */
	public static class DocumentParseResult {

		/** Extracted text content, potentially containing image placeholders in the format [IMG:name]. */
		public final String text;

		/** List of extracted or rendered images associated with the document. */
		public final List<ImageEntry> images;

		/**
		 * Constructs a successful parse result.
		 *
		 * @param text   the extracted text content
		 * @param images the list of extracted images; may be null
		 */
		public DocumentParseResult(String text, List<ImageEntry> images) {
			this.text = text;
			this.images = images != null ? images : Collections.emptyList();
		}

		/**
		 * Constructs a failed parse result.
		 *
		 * @param errorMessage the error message describing the failure
		 */
		public DocumentParseResult(String errorMessage) {
			this.text = "";
			this.images = Collections.emptyList();
		}
	}

	/**
	 * Represents an individual image entry extracted from a document.
	 */
	public static class ImageEntry {

		/** Unique identifier for the image, e.g., "pdf_page_1_p3.jpg". */
		public final String name;

		/** Base64-encoded JPEG data without the "data:" URI prefix. */
		public final String base64Jpg;

		/** Descriptive label for the image within the text context. */
		public final String label;

		/**
		 * Constructs an image entry.
		 *
		 * @param name      unique image identifier
		 * @param base64Jpg Base64-encoded JPEG content
		 * @param label     descriptive label for the image
		 */
		public ImageEntry(String name, String base64Jpg, String label) {
			this.name = name;
			this.base64Jpg = base64Jpg;
			this.label = label;
		}
	}

	/**
	 * Parses a document based on its type and raw content.
	 *
	 * @param type     the file type: word, excel, pdf, ppt, pptx, txt, png, jpg, or jpeg
	 * @param data     the file content as a byte array or Base64-encoded string
	 * @param docIndex the document index used to generate unique image names
	 * @return a {@link DocumentParseResult} containing extracted text and images, or an error.
	 */
	public static DocumentParseResult parse(String type, Object data, int docIndex) throws Exception {
		byte[] bytes = toBytes(data);
		switch (type.toLowerCase()) {
		case "word":
			return parseWord(bytes, docIndex);
		case "excel":
			return parseExcel(bytes, docIndex);
		case "pdf":
			return parsePdf(bytes, docIndex);
		case "ppt":
		case "pptx":
			return parsePptx(bytes, docIndex);
		case "png":
		case "jpg":
		case "jpeg":
			return parseImage(bytes, type, docIndex);
		default:
			return parseTxt(bytes);
		}
	}

	/**
	 * Parses a Word (.docx) document, extracting paragraphs, tables, and embedded images.
	 *
	 * @param bytes the raw file content
	 * @param idx   the document index for unique naming
	 * @return the parse result
	 * @throws Exception if parsing fails
	 */
	private static DocumentParseResult parseWord(byte[] bytes, int idx) throws Exception {
		try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(bytes))) {
			StringBuilder sb = new StringBuilder();
			List<ImageEntry> images = new ArrayList<>();
			int imgSeq = 0;

			for (IBodyElement elem : doc.getBodyElements()) {
				if (elem instanceof XWPFParagraph) {
					XWPFParagraph para = (XWPFParagraph) elem;
					sb.append(para.getText()).append("\n");
					for (XWPFRun run : para.getRuns()) {
						for (XWPFPicture pic : run.getEmbeddedPictures()) {
							imgSeq++;
							String name = "word_img_" + idx + "_" + imgSeq + ".jpg";
							String b64 = toBase64Jpg(pic.getPictureData().getData());
							images.add(new ImageEntry(name, b64, "Word Image"));
							sb.append("\n[IMG:").append(name).append("]\n");
						}
					}
				} else if (elem instanceof XWPFTable) {
					XWPFTable table = (XWPFTable) elem;
					for (XWPFTableRow row : table.getRows()) {
						List<String> cells = new ArrayList<>();
						for (XWPFTableCell cell : row.getTableCells()) {
							cells.add(cell.getText().trim().replace("|", "\\|"));
						}
						sb.append("| ").append(String.join(" | ", cells)).append(" |\n");
					}
					sb.append("\n");
				}
			}
			return new DocumentParseResult(sb.toString(), images);
		}
	}

	/**
	 * Parses an Excel (.xlsx) document, extracting sheet data as markdown tables and embedded images.
	 *
	 * @param bytes the raw file content
	 * @param idx   the document index for unique naming
	 * @return the parse result
	 * @throws Exception if parsing fails
	 */
	private static DocumentParseResult parseExcel(byte[] bytes, int idx) throws Exception {
		try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
			StringBuilder sb = new StringBuilder();
			List<ImageEntry> images = new ArrayList<>();
			int imgSeq = 0;

			for (int s = 0; s < wb.getNumberOfSheets(); s++) {
				Sheet sheet = wb.getSheetAt(s);
				sb.append("## Sheet: ").append(sheet.getSheetName()).append("\n\n");

				for (Row row : sheet) {
					List<String> vals = new ArrayList<>();
					for (Cell cell : row) {
						vals.add(getCellValueAsString(cell));
					}
					if (!vals.isEmpty()) {
						sb.append("| ").append(String.join(" | ", vals)).append(" |\n");
					}
				}

				XSSFDrawing drawing = (XSSFDrawing) sheet.getDrawingPatriarch();
				if (drawing != null) {
					for (Shape shape : drawing.getShapes()) {
						if (shape instanceof XSSFPicture) {
							imgSeq++;
							XSSFPicture pic = (XSSFPicture) shape;
							String name = "excel_img_" + idx + "_" + imgSeq + ".jpg";
							String b64 = toBase64Jpg(pic.getPictureData().getData());
							images.add(new ImageEntry(name, b64, "Excel Image"));
							sb.append("\n[IMG:").append(name).append("]\n\n");
						}
					}
				}
			}
			sb.append("\n");
			return new DocumentParseResult(sb.toString(), images);
		}
	}

	/**
	 * Parses a PDF document, extracting text per page and rendering each page as an image.
	 * Processing is limited to {@link #MAX_PDF_PAGES} to prevent excessive memory usage.
	 *
	 * @param bytes the raw file content
	 * @param idx   the document index for unique naming
	 * @return the parse result
	 * @throws Exception if parsing fails
	 */
	private static DocumentParseResult parsePdf(byte[] bytes, int idx) throws Exception {
		int maxPdfPages = Config.getInt("sys.ai.maxPdfPages");
		float pdfRenderDpi = (float) Config.getDouble("sys.ai.pdfRenderDpi");
		try (PDDocument doc = Loader.loadPDF(bytes)) {
			PDFTextStripper stripper = new PDFTextStripper();
			PDFRenderer renderer = new PDFRenderer(doc);
			int totalPages = Math.min(doc.getNumberOfPages(), maxPdfPages);

			StringBuilder sb = new StringBuilder();
			List<ImageEntry> images = new ArrayList<>();

			for (int p = 0; p < totalPages; p++) {
				int pageNum = p + 1;
				String imgName = "pdf_page_" + idx + "_p" + pageNum + ".jpg";

				stripper.setStartPage(pageNum);
				stripper.setEndPage(pageNum);
				String pageText = stripper.getText(doc).trim();

				BufferedImage bi = renderer.renderImageWithDPI(p, pdfRenderDpi);
				String b64 = bufferedImageToBase64Jpg(bi, 0.75f);
				images.add(new ImageEntry(imgName, b64, "PDF Page " + pageNum));

				sb.append("--- Page ").append(pageNum).append(" ---\n");
				sb.append("[IMG:").append(imgName).append("]\n");
				sb.append(pageText).append("\n\n");
			}

			if (doc.getNumberOfPages() > maxPdfPages) {
				sb.append("[PDF total ").append(doc.getNumberOfPages()).append(" pages, show ")
						.append(maxPdfPages).append(" pages]\n");
			}
			return new DocumentParseResult(sb.toString(), images);
		}
	}

	/**
	 * Parses a PowerPoint (.pptx) document, extracting text and embedded images per slide,
	 * and rendering each slide as an image for visual context.
	 * Processing is limited to {@link #MAX_PPT_SLIDES} to prevent excessive memory usage.
	 *
	 * @param bytes the raw file content
	 * @param idx   the document index for unique naming
	 * @return the parse result
	 * @throws Exception if parsing fails
	 */
	private static DocumentParseResult parsePptx(byte[] bytes, int idx) throws Exception {
		int maxPptSlides = Config.getInt("sys.ai.maxPptSlides");
		try (XMLSlideShow ppt = new XMLSlideShow(new ByteArrayInputStream(bytes))) {
			StringBuilder sb = new StringBuilder();
			List<ImageEntry> images = new ArrayList<>();
			int imgSeq = 0;

			List<XSLFSlide> slides = ppt.getSlides();
			int totalSlides = Math.min(slides.size(), maxPptSlides);
			java.awt.Dimension pageSize = ppt.getPageSize();

			for (int s = 0; s < totalSlides; s++) {
				XSLFSlide slide = slides.get(s);
				int slideNum = s + 1;
				String slideImgName = "ppt_slide_" + idx + "_s" + slideNum + ".jpg";

				sb.append("--- Slide ").append(slideNum).append(" ---\n");

				// Extract text and embedded images from shapes
				for (XSLFShape shape : slide.getShapes()) {
					if (shape instanceof XSLFTextShape) {
						String text = ((XSLFTextShape) shape).getText().trim();
						if (!text.isEmpty()) {
							sb.append(text).append("\n");
						}
					} else if (shape instanceof XSLFPictureShape) {
						imgSeq++;
						XSLFPictureData picData = ((XSLFPictureShape) shape).getPictureData();
						String name = "ppt_img_" + idx + "_" + imgSeq + ".jpg";
						String b64 = toBase64Jpg(picData.getData());
						images.add(new ImageEntry(name, b64, "PPT Image"));
						sb.append("[IMG:").append(name).append("]\n");
					}
				}

				// Render entire slide as image for visual layout understanding
				BufferedImage bi = new BufferedImage(pageSize.width, pageSize.height,
						BufferedImage.TYPE_INT_RGB);
				java.awt.Graphics2D g = bi.createGraphics();
				g.setColor(java.awt.Color.WHITE);
				g.fillRect(0, 0, pageSize.width, pageSize.height);
				slide.draw(g);
				g.dispose();

				String slideB64 = bufferedImageToBase64Jpg(bi, 0.75f);
				images.add(new ImageEntry(slideImgName, slideB64, "PPT Slide " + slideNum));
				sb.append("[IMG:").append(slideImgName).append("]\n\n");
			}

			if (slides.size() > maxPptSlides) {
				sb.append("[PPT total ").append(slides.size()).append(" slides, show ").append(maxPptSlides)
						.append(" slides]\n");
			}
			return new DocumentParseResult(sb.toString(), images);
		}
	}

	/**
	 * Parses a plain text file using UTF-8 encoding.
	 *
	 * @param bytes the raw file content
	 * @return the parse result containing the full text
	 */
	private static DocumentParseResult parseTxt(byte[] bytes) {
		String text = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
		return new DocumentParseResult(text, Collections.emptyList());
	}

	/**
	 * Parses a standalone image file (PNG, JPG, JPEG) and wraps it as a document result.
	 *
	 * @param bytes the raw image content
	 * @param type  the image file extension
	 * @param idx   the document index for unique naming
	 * @return the parse result with the image referenced via placeholder
	 */
	private static DocumentParseResult parseImage(byte[] bytes, String type, int idx) {
		String ext = type.equalsIgnoreCase("jpg") ? "jpeg" : type.toLowerCase();
		String name = "image_" + idx + "." + ext;
		String b64 = Base64.getEncoder().encodeToString(bytes);
		ImageEntry entry = new ImageEntry(name, b64, "Uploaded Image");
		return new DocumentParseResult("[IMG:" + name + "]", Collections.singletonList(entry));
	}

	/**
	 * Converts input data to a byte array. Accepts either a raw byte array or a Base64-encoded string.
	 *
	 * @param data the input data
	 * @return the decoded byte array
	 * @throws IllegalArgumentException if data is neither byte[] nor String
	 */
	private static byte[] toBytes(Object data) {
		if (data instanceof byte[]) {
			return (byte[]) data;
		}
		if (data instanceof String) {
			return Base64.getDecoder().decode((String) data);
		}
		throw new IllegalArgumentException("data must be byte[] or Base64 String");
	}

	/**
	 * Converts raw image bytes to a Base64-encoded JPEG string.
	 * Attempts to decode and re-encode as JPEG for size optimization;
	 * falls back to direct Base64 encoding if conversion fails.
	 *
	 * @param rawData the raw image bytes
	 * @return Base64-encoded JPEG string
	 * @throws IOException if encoding fails
	 */
	private static String toBase64Jpg(byte[] rawData) throws IOException {
		try {
			BufferedImage bi = ImageIO.read(new ByteArrayInputStream(rawData));
			if (bi != null) {
				return bufferedImageToBase64Jpg(bi, 0.75f);
			}
		} catch (Exception ignored) {
		}
		return Base64.getEncoder().encodeToString(rawData);
	}

	/**
	 * Encodes a {@link BufferedImage} as a Base64 JPEG string with white background.
	 * Handles transparency by compositing onto a white canvas before encoding.
	 *
	 * @param bi      the buffered image to encode
	 * @param quality JPEG compression quality (0.0f to 1.0f)
	 * @return Base64-encoded JPEG string
	 * @throws IOException if writing fails
	 */
	private static String bufferedImageToBase64Jpg(BufferedImage bi, float quality) throws IOException {
		// Composite onto white background to handle PNG transparency
		BufferedImage rgb = new BufferedImage(bi.getWidth(), bi.getHeight(), BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = rgb.createGraphics();
		g.setColor(java.awt.Color.WHITE);
		g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
		g.drawImage(bi, 0, 0, null);
		g.dispose();

		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		javax.imageio.ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
		javax.imageio.ImageWriteParam param = writer.getDefaultWriteParam();
		param.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);
		param.setCompressionQuality(quality);
		writer.setOutput(ImageIO.createImageOutputStream(baos));
		writer.write(null, new javax.imageio.IIOImage(rgb, null, null), param);
		writer.dispose();
		return Base64.getEncoder().encodeToString(baos.toByteArray());
	}

	/**
	 * Extracts the display value of an Excel cell as a string.
	 * Handles STRING, NUMERIC (including dates), BOOLEAN, and FORMULA cell types.
	 * Pipe characters are escaped for safe markdown table rendering.
	 *
	 * @param cell the Excel cell to read
	 * @return the string representation of the cell value
	 */
	private static String getCellValueAsString(Cell cell) {
		if (cell == null) {
			return "";
		}
		String val;
		switch (cell.getCellType()) {
		case STRING:
			val = cell.getStringCellValue();
			break;
		case NUMERIC:
			val = DateUtil.isCellDateFormatted(cell) ? cell.getLocalDateTimeCellValue().toString()
					: String.valueOf(cell.getNumericCellValue());
			break;
		case BOOLEAN:
			val = String.valueOf(cell.getBooleanCellValue());
			break;
		case FORMULA:
			try {
				val = cell.getStringCellValue();
			} catch (Exception e) {
				val = String.valueOf(cell.getNumericCellValue());
			}
			break;
		default:
			val = "";
			break;
		}
		return val.replace("|", "\\|");
	}
}