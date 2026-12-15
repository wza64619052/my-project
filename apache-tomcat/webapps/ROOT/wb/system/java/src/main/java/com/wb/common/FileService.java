package com.wb.common;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPOutputStream;

import org.apache.commons.io.IOUtils;

import com.wb.util.FileUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * WebBuilder files buffer, which caches files into memory and provides high-speed access services.
 */

public class FileService {
	/** Cache files into HashMap to improve file access performance. The key is a 
	 * relative path, and the value is an array composed of bytes and modification time. */
	private static final ConcurrentHashMap<String, Object[]> buffer = new ConcurrentHashMap<>();

	/**
	 * Provide efficient files access and accessibility services for clients.
	 * 
	 * @param path The relative path of the requested file.
	 * @param request HttpServletRequest Request object.
	 * @param response HttpServletResponse Response object.
	 * @return Whether the service file exists.
	 */
	public static boolean service(String path, HttpServletRequest request, HttpServletResponse response)
			throws IOException {
		File file;
		Object[] obj;
		byte[] bt;
		boolean uncheckModified = !Config.checkModified;
		long lastModified;
		String fileEtag, requestEtag;

		obj = Config.cacheEnabled ? buffer.get(path) : null;
		requestEtag = request.getHeader("If-None-Match");
		if (uncheckModified) {
			file = null;
			lastModified = -1;
		} else {
			file = new File(Base.path, path);
			lastModified = file.lastModified();
		}
		if (obj != null && (uncheckModified || lastModified == (Long) obj[1])) {
			if (uncheckModified)
				lastModified = (Long) obj[1];
			fileEtag = Long.toString(lastModified);
			if (fileEtag.equals(requestEtag)) {
				response.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
				return true;
			}
		} else {
			if (uncheckModified) {
				file = new File(Base.path, path);
				lastModified = file.lastModified();
			}
			// Check file exists
			if (lastModified == 0) {
				return false;
			}
			fileEtag = Long.toString(lastModified);
			if (fileEtag.equals(requestEtag)) {
				response.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
				return true;
			}
			obj = getBytes(file, lastModified, true);
			if (Config.cacheEnabled)
				buffer.put(path, obj);
		}
		if (Config.cacheMaxAge != -1) {
			if (Config.cacheMaxAge == 0)
				response.setHeader("Cache-Control", "no-cache, no-store, max-age=0, must-revalidate");
			else {
				response.setDateHeader("Last-Modified", new Date().getTime());
				response.setHeader("Cache-Control", "max-age=" + Config.cacheMaxAge);
			}
		}
		String contentType, fileExt;

		fileExt = FileUtil.getFileExt(path);
		switch (fileExt) {
		case "js":
		case "mjs":
			contentType = "application/javascript;charset=utf-8";
			break;
		case "css":
			contentType = "text/css;charset=utf-8";
			break;
		case "json":
			contentType = "application/json;charset=utf-8";
			break;
		case "htm":
		case "html":
			contentType = "text/html;charset=utf-8";
			break;
		default:
			contentType = Base.servletContext.getMimeType(path);
		}
		if (contentType != null)
			response.setContentType(contentType);
		bt = (byte[]) obj[0];
		if ((Boolean) obj[2])
			response.setHeader("Content-Encoding", "gzip");
		response.setHeader("Etag", fileEtag);
		response.setContentLength(bt.length);
		response.getOutputStream().write(bt);
		response.flushBuffer();
		return true;
	}

	/**
	 * Retrieve the file bytes of the specified path from the cache.
	 * @param path The relative path of the requested file.
	 * @return File bytes or null if none was found.
	 */
	public static byte[] getFileBytes(String path) throws IOException {
		File file;
		Object[] obj;
		boolean uncheckModified = !Config.checkModified;
		long lastModified;

		obj = Config.cacheEnabled ? buffer.get(path) : null;
		if (uncheckModified) {
			file = null;
			lastModified = -1;
		} else {
			file = new File(Base.path, path);
			lastModified = file.lastModified();
		}
		if (obj != null && (uncheckModified || lastModified == (Long) obj[1])) {
			return (byte[]) obj[0];
		} else {
			if (uncheckModified) {
				file = new File(Base.path, path);
				lastModified = file.lastModified();
			}
			// Check file exists
			if (lastModified == 0)
				return null;
			obj = getBytes(file, lastModified, false);
			if (Config.cacheEnabled)
				buffer.put(path, obj);
			return (byte[]) obj[0];
		}
	}

	/**
	 * Retrieve the file text of the specified path from the cache.
	 * @param path The relative path of the requested file.
	 * @return File text or null if none was found.
	 */
	public static String getFileText(String path) throws IOException {
		var bytes = getFileBytes(path);
		if (bytes == null)
			return null;
		else
			return new String(bytes, StandardCharsets.UTF_8);
	}

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() {
		buffer.clear();
	}

	/**
	 * Gets the byte array of the file.
	 * @param file The file object.
	 * @param lastModified Last modified.
	 * @param allowGzip Whether to allow gzip.
	 * @return List of objects composed of byte arrays and other data.
	 */
	private static Object[] getBytes(File file, long lastModified, boolean allowGzip) throws IOException {
		byte[] bytes;
		int length;
		boolean gzip;
		Object[] object;

		if (Config.useMinFile) {
			String filename = file.getName(), minFilename = null;

			if (filename.endsWith(".js"))
				minFilename = filename.substring(0, filename.length() - 3) + ".min.js";
			else if (filename.endsWith(".css"))
				minFilename = filename.substring(0, filename.length() - 4) + ".min.css";
			else if (filename.endsWith(".mjs"))
				minFilename = filename.substring(0, filename.length() - 4) + ".min.mjs";
			if (minFilename != null) {
				File minFile = new File(file.getParent(), minFilename);
				if (minFile.lastModified() >= file.lastModified())
					file = minFile;
			}
		}
		length = (int) file.length();
		gzip = allowGzip && length > Config.gzipSize && Config.gzipSize != -1;
		try (InputStream is = new BufferedInputStream(new FileInputStream(file))) {
			if (gzip) {
				var bos = new ByteArrayOutputStream();
				var gos = new GZIPOutputStream(bos);

				try (gos) {
					IOUtils.copy(is, gos);
				}
				bytes = bos.toByteArray();
			} else {
				bytes = new byte[length];
				IOUtils.read(is, bytes);
			}
		}
		object = new Object[3];
		object[0] = bytes;
		object[1] = lastModified;
		object[2] = gzip;
		return object;
	}
}