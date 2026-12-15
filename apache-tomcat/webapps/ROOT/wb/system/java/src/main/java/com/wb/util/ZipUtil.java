package com.wb.util;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;

/**
 * Zip utilities.
 */
public class ZipUtil {
	/**
	 * Compress the list of files into the input stream.
	 * @param source The files to be zipped.
	 * @param outputStream Zipped OutputStream.
	 * @param charset The filename charset.
	 */
	public static void zip(File source[], OutputStream outputStream, Charset charset) throws IOException {
		ZipOutputStream zipStream = new ZipOutputStream(outputStream, charset);
		try {
			for (File file : source)
				zip(file, zipStream, file.getName());
		} finally {
			zipStream.close();
		}
	}

	/**
	 * Compress the list of files into the input stream. The file name encoding is set by the variable
	 * "sys.locale.filenameCharset", default by the system.
	 * @param source The files to be zipped.
	 * @param outputStream Zipped OutputStream.
	 */
	public static void zip(File source[], OutputStream outputStream) throws IOException {
		zip(source, outputStream, SysUtil.filenameCharset);
	}

	/**
	 * Compress the list of files into the file. The file name encoding is set by the variable
	 * "sys.locale.filenameCharset", default by the system.
	 * @param source The files to be zipped.
	 * @param zipFile Zipped file.
	 */
	public static void zip(File source[], File zipFile) throws Exception {
		zip(source, new FileOutputStream(zipFile));
	}

	/**
	 * Compress file or directory to ZipOutputStream.
	 * @param source The files to be zipped.
	 * @param zipStream Zipped stream.
	 * @param base File base path.
	 */
	private static void zip(File source, ZipOutputStream zipStream, String base) throws IOException {
		ZipEntry entry;

		if (source.isDirectory()) {
			entry = new ZipEntry(base + '/');
			entry.setTime(source.lastModified());
			zipStream.putNextEntry(entry);
			if (!StringUtil.isEmpty(base))
				base += '/';
			File[] fileList = source.listFiles();
			if (fileList != null) {
				for (File file : fileList)
					zip(file, zipStream, base + file.getName());
			}
		} else {
			entry = new ZipEntry(base);
			entry.setTime(source.lastModified());
			zipStream.putNextEntry(entry);
			InputStream in = new BufferedInputStream(new FileInputStream(source));
			try {
				IOUtils.copy(in, zipStream);
			} finally {
				in.close();
			}
		}
	}

	/**
	 * Unzip the files from the stream to the specified directory.
	 * @param inputStream The stream to be unzipped.
	 * @param dest The directory.
	 * @param charset The filename charset.
	 * @return The root file/directory names list.
	 */
	public static ArrayList<String> unzip(InputStream inputStream, File dest, Charset charset)
			throws Exception {
		ZipEntry z;
		File file, realFile, pfile;
		String name;
		FileOutputStream out;
		var rootFiles = new ArrayList<String>();
		long time;
		ZipInputStream zipStream = new ZipInputStream(inputStream, charset);

		try {
			while ((z = zipStream.getNextEntry()) != null) {
				name = z.getName();
				if (z.isDirectory()) {
					name = name.substring(0, name.length() - 1);
					file = new File(dest, name);
					time = z.getTime();
					if (!file.exists()) {
						file.mkdir();
						file.setLastModified(time);
					}
					realFile = FileUtil.getRealFile(file);
					if (realFile != null) {
						if (!realFile.exists()) {
							realFile.mkdir();
							realFile.setLastModified(time);
						}
					}
				} else {
					file = new File(dest, name);
					if (!file.exists()) {
						pfile = file.getParentFile();
						if (pfile != null && !pfile.exists()) {
							pfile.mkdirs();
						}
						file.createNewFile();
					}
					out = new FileOutputStream(file);
					try {
						IOUtils.copy(zipStream, out);
					} finally {
						out.close();
					}
					file.setLastModified(z.getTime());
					realFile = FileUtil.getRealFile(file);
					if (realFile != null)
						FileUtils.copyFile(file, realFile);
				}
				name = StringUtil.getNamePart(name, name.contains("/") ? '/' : '\\');
				if (!rootFiles.contains(name))
					rootFiles.add(name);
			}
		} finally {
			zipStream.close();
		}
		return rootFiles;
	}

	/**
	 * Unzip the files from the stream to the specified directory. The file name encoding is set by the variable
	 * "sys.locale.filenameCharset", default by the system.
	 * @param inputStream The stream to be unzipped.
	 * @param dest The directory.
	 * @return The root file/directory names list.
	 */
	public static ArrayList<String> unzip(InputStream inputStream, File dest) throws Exception {
		return unzip(inputStream, dest, SysUtil.filenameCharset);
	}

	/**
	 * Unzip the files from the file to the specified directory.
	 * @param zipFile The file to be unzipped.
	 * @param dest The directory.
	 * @return The root file/directory names list.
	 */
	public static ArrayList<String> unzip(File zipFile, File dest) throws Exception {
		return unzip(new FileInputStream(zipFile), dest);
	}
}