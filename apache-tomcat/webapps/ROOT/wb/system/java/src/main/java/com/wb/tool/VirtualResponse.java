package com.wb.tool;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.zip.GZIPInputStream;

import org.apache.commons.io.IOUtils;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Virtual HttpServletResponse object.
 */
public class VirtualResponse implements HttpServletResponse {
	/**
	 * Virtual response flag.
	 */
	public boolean isVirtual = true;
	/** Header set */
	private HashSet<String> headerSet;
	/** Relative HttpServletResponse object. */
	private HttpServletResponse response;
	/** Bounded Writer. */
	private PrintWriter writer;
	/** Bounded ServletOutputStream. */
	private ServletOutputStream sos;
	/** Bounded ByteArrayOutputStream. */
	private ByteArrayOutputStream bos = new ByteArrayOutputStream();
	/** Whether it has already been committed. */
	private boolean submited = false;
	/** Locale. */
	private Locale locale;
	/** Content type. */
	private String contentType;
	/** Char encoding. */
	private String charEncoding;
	/** Status code. */
	private int statusCode = -1;
	/** Whether to use Writer. */
	private boolean usingWriter;
	/** Whether to use OutputStream. */
	private boolean usingOutputStream;

	public VirtualResponse(HttpServletResponse response) {
		this.response = response;
		headerSet = new HashSet<String>();
	}

	public VirtualResponse() {
		this(null);
	}

	/** Gets a byte array of output data. */
	public byte[] getBytes() {
		if (usingWriter)
			writer.flush();
		return bos.toByteArray();
	}

	/** Gets the status code, or returns -1 if the status code is not set. */
	public int getStatusCode() {
		return statusCode;
	}

	public void addCookie(Cookie cookie) {
	}

	public void addDateHeader(String name, long date) {
		headerSet.add(name);
	}

	public void addHeader(String name, String value) {
		headerSet.add(name);
	}

	public void addIntHeader(String name, int value) {
		headerSet.add(name);
	}

	public boolean containsHeader(String name) {
		return headerSet.contains(name);
	}

	public String encodeRedirectURL(String url) {
		if (response == null)
			return url;
		return response.encodeRedirectURL(url);
	}

	public String encodeRedirectUrl(String url) {
		if (response == null)
			return url;
		return response.encodeRedirectURL(url);
	}

	public String encodeURL(String url) {
		if (response == null)
			return url;
		return response.encodeURL(url);
	}

	public String encodeUrl(String url) {
		if (response == null)
			return url;
		return response.encodeURL(url);
	}

	public void sendError(int sc) throws IOException {
		statusCode = sc;
		if (response != null)
			response.sendError(sc);
	}

	public void sendError(int sc, String msg) throws IOException {
		statusCode = sc;
		if (response != null)
			response.sendError(sc, msg);
	}

	public void sendRedirect(String location) throws IOException {
	}

	public void sendRedirect(String location, boolean clearBuffer) throws IOException {
	}

	public void sendRedirect(String location, int sc) throws IOException {
	}

	public void sendRedirect(String s, int i, boolean b) throws IOException {

	}

	public void setDateHeader(String name, long date) {
		headerSet.add(name);
	}

	public void setHeader(String name, String value) {
		headerSet.add(name);
	}

	public void setIntHeader(String name, int value) {
		headerSet.add(name);
	}

	public void setStatus(int sc) {
		statusCode = sc;
		if (response != null)
			response.setStatus(sc);
	}

	public void setStatus(int sc, String sm) {
		statusCode = sc;
	}

	public void flushBuffer() throws IOException {
		submited = true;
	}

	public int getBufferSize() {
		return 8192;
	}

	public String getCharacterEncoding() {
		if (charEncoding == null && response != null)
			return response.getCharacterEncoding();
		else
			return charEncoding;
	}

	public String getContentType() {
		return contentType;
	}

	public Locale getLocale() {
		return locale;
	}

	public ServletOutputStream getOutputStream() throws IOException {
		if (usingWriter)
			throw new IllegalStateException("getWriter() has already been called for this response");
		if (sos != null)
			return sos;
		sos = new ServletOutputStream() {
			public void write(byte[] data, int offset, int length) {
				if (!submited)
					bos.write(data, offset, length);
			}

			public void write(int b) throws IOException {
				if (!submited)
					bos.write(b);
			}

			public boolean isReady() {
				return false;
			}

			public void setWriteListener(WriteListener listener) {

			}
		};
		usingOutputStream = true;
		return sos;
	}

	public PrintWriter getWriter() throws IOException {
		if (usingOutputStream)
			throw new IllegalStateException("getOutputStream() has already been called for this response");
		if (writer != null)
			return writer;
		writer = new PrintWriter(new OutputStreamWriter(getOutputStream(), StandardCharsets.UTF_8));
		usingWriter = true;
		return writer;
	}

	public boolean isCommitted() {
		return submited;
	}

	public void reset() {
		resetBuffer();
	}

	public void resetBuffer() {
		if (!submited)
			bos.reset();
	}

	public void setBufferSize(int size) {
	}

	public void setCharacterEncoding(String charset) {
		charEncoding = charset;
	}

	public void setCharacterEncoding(Charset encoding) {
		charEncoding = encoding.name();
	}

	public void setContentLength(int len) {
	}

	public void setContentType(String type) {
		contentType = type;
	}

	public void setLocale(Locale loc) {
		locale = loc;
	}

	public void setContentLengthLong(long arg0) {
	}

	public String getHeader(String arg0) {
		return null;
	}

	public Collection<String> getHeaderNames() {
		return null;
	}

	@Override
	public void setTrailerFields(Supplier<Map<String, String>> supplier) {
		HttpServletResponse.super.setTrailerFields(supplier);
	}

	@Override
	public Supplier<Map<String, String>> getTrailerFields() {
		return HttpServletResponse.super.getTrailerFields();
	}

	public Collection<String> getHeaders(String arg0) {
		return null;
	}

	public int getStatus() {
		return 0;
	}

	/**
	 * Gets the "utf-8" encoded string of the output.
	 * @return Output text.
	 */
	public String getText() throws Exception {
		byte data[] = getBytes();

		if (data.length > 2 && data[0] == (byte) 0x1F && data[1] == (byte) 0x8B) {
			// Use gzip
			InputStream is = new GZIPInputStream(new ByteArrayInputStream(data));
			String result;
			try {
				result = IOUtils.toString(is, StandardCharsets.UTF_8);
			} finally {
				is.close();
			}
			return result;
		} else
			return new String(data, StandardCharsets.UTF_8);
	}
}