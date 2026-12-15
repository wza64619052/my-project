package com.wb.util;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.CollationKey;
import java.text.Collator;
import java.util.Arrays;
import java.util.Comparator;

import org.apache.commons.io.FileUtils;

import com.wb.common.Base;
import com.wb.common.UrlBuffer;

/**
 * File utilities.
 */
public class FileUtil {
	/**
	 * Read text file data encoded in UTF-8.
	 * 
	 * @param file The file to be read.
	 * @param charset The content charset.
	 * @return File text.
	 */
	public static String readString(File file, Charset charset) throws IOException {
		return FileUtils.readFileToString(file, charset);
	}

	/**
	 * Read text file data encoded in UTF-8.
	 * 
	 * @param file The file to be read.
	 * @param charset The content charset.
	 * @return File text.
	 */
	public static String readString(File file, String charset) throws IOException {
		return FileUtils.readFileToString(file, charset);
	}

	/**
	 * Read text file data encoded in UTF-8.
	 * 
	 * @param file The file to be read.
	 * @return File text.
	 */
	public static String readString(File file) throws IOException {
		return readString(file, StandardCharsets.UTF_8);
	}

	/**
	 * Read text file data encoded in UTF-8.
	 * 
	 * @param path The file path to be read.
	 * @return File text.
	 */
	public static String readString(String path) throws IOException {
		return readString(new File(path));
	}

	/**
	 * Read text file data encoded in UTF-8 in wb folder.
	 * 
	 * @param relPath Relative path to wb folder.
	 * @return File text.
	 */
	public static String readRelString(String relPath) throws IOException {
		return readString(new File(Base.path, relPath));
	}

	/**
	 * Write the string to the file in UTF-8 encoding.
	 * 
	 * @param file The file to be write.
	 * @param content The content string.
	 * @param charset The content charset.
	 */
	public static void writeString(File file, String content, Charset charset) throws IOException {
		FileUtils.writeStringToFile(file, content, charset);
	}

	/**
	 * Write the string to the file in UTF-8 encoding.
	 * 
	 * @param file The file to be write.
	 * @param content The content string.
	 * @param charset The content charset.
	 */
	public static void writeString(File file, String content, String charset) throws IOException {
		FileUtils.writeStringToFile(file, content, charset);
	}

	/**
	 * Write the string to the file in UTF-8 encoding.
	 * 
	 * @param file The file to be write.
	 * @param content The content string.
	 */
	public static void writeString(File file, String content) throws IOException {
		writeString(file, content, StandardCharsets.UTF_8);
	}

	/**
	 * Write the string to the file in UTF-8 encoding.
	 * 
	 * @param path The file path to be write.
	 * @param content The content string.
	 */
	public static void writeString(String path, String content) throws IOException {
		writeString(new File(path), content);
	}

	/**
	 * Write the string to the file in UTF-8 encoding in wb folder.
	 * 
	 * @param relPath Relative path to wb folder.
	 * @param content The content string.
	 */
	public static void writeRelString(String relPath, String content) throws IOException {
		writeString(new File(Base.path, relPath), content);
	}

	/**
	 * Gets the file name portion of the file path.
	 * @param path File path.
	 * @return File name.
	 */
	public static String getFilename(String path) {
		if (StringUtil.isEmpty(path))
			return "";
		int p = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));

		if (p == -1)
			return path;
		else
			return path.substring(p + 1);
	}

	/**
	 * Gets the extension of the specified file name. The extension is the string after last ".".
	 * @param fileName File path.
	 * @return File extension.
	 */
	public static String getFileExt(String fileName) {
		if (fileName != null) {
			int i = fileName.lastIndexOf('.');
			if (i != -1)
				return fileName.substring(i + 1);
		}
		return "";
	}

	/**
	 * Remove the extension name portion of the file name.
	 * @param fileName File name or path.
	 * @return The name of the file after removing the extension, without the path.
	 */
	public static String removeExtension(String fileName) {
		String s = getFilename(fileName);
		int i = s.lastIndexOf('.');
		if (i != -1)
			return s.substring(0, i);
		else
			return s;
	}

	/**
	 * Gets the path portion of full path.
	 * @param path Full path.
	 * @return Path portion without file name.
	 */
	public static String getDirectory(String path) {
		var p = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));

		if (p == -1)
			return "";
		else
			return path.substring(0, p + 1);
	}

	/**
	 * Convert all separators "\"  to "/".
	 * @param path Path to be convert.
	 * @return Converted path.
	 */
	public static String getPath(String path) {
		return StringUtil.replaceAll(path, "\\", "/");
	}

	/**
	 * Gets the absolute full path of the specified file/directory, and the path separator is uniformly
	 * represented by "/".
	 * @param file File name or path.
	 * @return The formatted absolute path.
	 */
	public static String getPath(File file) throws Exception {
		return getPath(file.getCanonicalPath());
	}

	/**
	 * Get the relative path of child from parent.
	 * @param parent Parent path.
	 * @param child Child path.
	 * @return Relative path, returns null if child is not a descendant of parent.
	 */
	public static String getRelativePath(File parent, File child) throws Exception {
		String originChildPath = child.getCanonicalPath();
		String childPath = originChildPath + File.separatorChar;
		String parentPath = parent.getCanonicalPath() + File.separatorChar;

		if (childPath.startsWith(parentPath))
			return getPath(originChildPath.substring(parentPath.length()));
		else
			return null;
	}

	/**
	 * Get the relative path in the module folder. Returns null if the specified file is not a sub file of
	 * the module directory.
	 * @param file File or directory.
	 * @return The relative path.
	 */
	public static String getModulePath(File file) throws Exception {
		return getModulePath(FileUtil.getPath(file));
	}

	/**
	 * Get the relative path in the module folder. Returns null if the specified file is not a sub file of
	 * the module directory.
	 * @param path File path or directory path.
	 * @return The relative path.
	 */
	public static String getModulePath(String path) {
		if (path.startsWith(Base.modulePathText))
			return path.substring(Base.modulePathLen);
		else
			return null;
	}

	/**
	 * Get the relative path in the app folder. Returns null if the specified file is not a sub file of
	 * the app directory.
	 * @param file File or directory.
	 * @return The relative path.
	 */
	public static String getAppPath(File file) throws Exception {
		return getAppPath(FileUtil.getPath(file));
	}

	/**
	 * Get the relative path in the app folder. Returns null if the specified file is not a sub file of
	 * the app directory.
	 * @param path File path or directory path.
	 * @return The relative path.
	 */
	public static String getAppPath(String path) {
		if (path.startsWith(Base.pathText))
			return path.substring(Base.pathLen);
		else
			return null;
	}

	/**
	 * Sorts the files/directories in the specified file list by the specified category.The directory will be
	 * arranged before the file. Sorting will affect the order of files within files. 
	 * @param files The files to be sort.
	 * @param type Sort type, name: filename, size: file size, type: file category, date: modified date.
	 * @param desc Whether to sort descending.
	 * @return The sorted files it self.
	 */
	public static File[] sort(File[] files, String type, boolean desc) {
		Collator collator = Collator.getInstance();
		Arrays.sort(files, new Comparator<File>() {
			public int compare(File f1, File f2) {
				switch (type) {
				case "name":
					int result;
					String file1 = f1.getName();
					String file2 = f2.getName();
					CollationKey k1 = collator.getCollationKey(
							(f1.isDirectory() ? 0 : 1) + FileUtil.removeExtension(file1).toLowerCase());
					CollationKey k2 = collator.getCollationKey(
							(f2.isDirectory() ? 0 : 1) + FileUtil.removeExtension(file2).toLowerCase());
					if (desc)
						result = k2.compareTo(k1);
					else
						result = k1.compareTo(k2);
					if (result == 0) {
						CollationKey ke1 = collator.getCollationKey(
								(f1.isDirectory() ? 0 : 1) + FileUtil.getFileExt(file1).toLowerCase());
						CollationKey ke2 = collator.getCollationKey(
								(f2.isDirectory() ? 0 : 1) + FileUtil.getFileExt(file2).toLowerCase());
						if (desc)
							result = ke2.compareTo(ke1);
						else
							result = ke1.compareTo(ke2);
					}
					return result;
				case "size":
					Long l1 = f1.isDirectory() ? -1 : f1.length();
					Long l2 = f2.isDirectory() ? -1 : f2.length();
					if (desc)
						return l2.compareTo(l1);
					return l1.compareTo(l2);
				case "type":
					CollationKey t1 = collator.getCollationKey(
							f1.isDirectory() ? "0" : "1" + FileUtil.getFileExt(f1.getName()).toLowerCase());
					CollationKey t2 = collator.getCollationKey(
							f2.isDirectory() ? "0" : "1" + FileUtil.getFileExt(f2.getName()).toLowerCase());
					if (desc)
						return t2.compareTo(t1);
					return t1.compareTo(t2);
				case "date":
					Long d1 = f1.lastModified();
					Long d2 = f2.lastModified();
					boolean b1 = f1.isDirectory();
					boolean b2 = f2.isDirectory();

					if (b1 && !b2)
						d1 = Long.MIN_VALUE;
					if (b2 && !b1)
						d2 = Long.MIN_VALUE;
					if (desc)
						return d2.compareTo(d1);
					return d1.compareTo(d2);
				default:
					throw new RuntimeException("Invalid sort type \"" + type + "\".");
				}
			}
		});
		return files;
	}

	/**
	 * Determine whether child is a subdirectory of parent.
	 * @param parent Parent file.
	 * @param child Child file.
	 * @param includeSelf Whether to include itself.
	 * @return The result.
	 */
	public static boolean isAncestor(File parent, File child, boolean includeSelf) throws IOException {
		String parentPath = parent.getCanonicalPath();
		String childPath = child.getCanonicalPath();

		// Some OS root path starts with File.separatorChar
		if (!parentPath.endsWith(File.separatorChar + ""))
			parentPath += File.separatorChar;
		if (!childPath.endsWith(File.separatorChar + ""))
			childPath += File.separatorChar;
		return childPath.startsWith(parentPath) && (includeSelf || childPath.length() > parentPath.length());
	}

	/**
	 * Determine whether child is a subdirectory of parent, if parent equals to child then returns true.
	 * @param parent Parent file.
	 * @param child Child file.
	 * @return The result.
	 */
	public static boolean isAncestor(File parent, File child) throws IOException {
		return isAncestor(parent, child, true);
	}

	/**
	 * Normalize path.
	 * @param {String} path Path to normalize.
	 * @return {String} Normalize path.
	 */
	public static String normalize(String path) {
		// Paths.normalize();
		var items = StringUtil.split(path, '/');
		String item, result[];
		int i, j, k = 0;
		StringBuilder buf = new StringBuilder();

		j = items.length;
		result = new String[j];
		for (i = 0; i < j; i++) {
			item = items[i];
			if ("..".equals(item)) {
				if (k > 0)
					k--;
			} else if (!".".equals(item))
				result[k++] = item;
		}
		for (i = 0; i < k; i++) {
			if (i > 0)
				buf.append('/');
			buf.append(result[i]);
		}
		return buf.toString();
	}

	/**
	 * Get real file from synchronized file.
	 * 
	 * @param file Synchronized file.
	 * @return Real file or null if none was found.
	 */
	public static File getRealFile(File file) throws Exception {
		if (Base.realPath != null && isAncestor(Base.path, file)) {
			String filePath = getPath(file);
			if (filePath.length() < Base.pathLen)
				return Base.realPath;
			return new File(Base.realPath, filePath.substring(Base.pathLen));
		}
		return null;
	}

	/**
	 * Obtain the relative path of the xwl module file based on the module path, URL expression, or module shortcut.
	 * @param path Module path, URL expression, or module shortcut.
	 * @param base Current base path.
	 * @return Module file relative path.
	 */
	public static String getXwlPath(String path, String base) {
		if (StringUtil.isEmpty(path))
			return path;
		if (path.startsWith("/"))
			path = path.substring(1);
		if (path.startsWith("m?xwl="))
			path = path.substring(6) + ".xwl";
		if (!path.endsWith(".xwl")) {
			if (!path.contains("/")) {
				// url shortcut
				var file = UrlBuffer.getBuffer().get('/' + path);
				if (file != null)
					return file;
			}
			path += ".xwl";
		}
		if (path.contains("./")) {
			if (path.startsWith("./") || path.startsWith("../"))
				path = base + path;
			path = normalize(path);
			if (path.startsWith("wb/modules/"))
				path = path.substring(11);
		}
		return path;
	}

	/**
	 * Obtain the relative path of the xwl module file based on the module path, URL expression, or module shortcut.
	 * @param path Module path, URL expression, or module shortcut.
	 * @return Module file relative path.
	 */
	public static String getXwlPath(String path) {
		return getXwlPath(path, "");
	}
}
