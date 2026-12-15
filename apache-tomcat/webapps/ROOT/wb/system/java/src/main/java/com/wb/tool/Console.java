package com.wb.tool;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.layout.PatternLayout;

import com.wb.util.SysUtil;
import com.wb.util.WSUtil;

/**
 * Console output capture utility that redirects System.out and System.err,
 * with caching functionality to send output to client when threshold is reached or newline is encountered.
 */
public class Console {
	private static PrintStream originalOut;
	private static PrintStream originalErr;
	private static CaptureOS captureStream;
	private static PrintStream capturePrint;
	private static int consoleCount = 0;
	private static Charset charset;
	private static JavaLoggingHandler javaLoggingHandler;
	private static Log4j2Appender log4j2Appender;

	/**
	 * Starts capturing console output (System.out and System.err)
	 */
	public static synchronized void startCapture() {
		if (consoleCount == 0) {
			originalOut = System.out;
			originalErr = System.err;
			captureStream = new CaptureOS(originalOut);
			try {
				charset = (Charset) PrintStream.class.getMethod("charset").invoke(originalOut);
			} catch (Throwable e) {
				charset = StandardCharsets.UTF_8;
			}
			capturePrint = new PrintStream(captureStream, true, charset);
			startCaptureLog();
			System.setOut(capturePrint);
			System.setErr(capturePrint);
		}
		consoleCount++;
	}

	/**
	 * Stops capture and restores the original console output streams
	 */
	public static synchronized void stopCapture() {
		consoleCount--;
		if (consoleCount == 0) {
			stopCaptureLog();
			SysUtil.close(capturePrint);
			System.setOut(originalOut);
			System.setErr(originalErr);
			captureStream = null;
			capturePrint = null;
		}
	}

	/**
	 * Checks if console output is currently being captured
	 * @return true if capturing is active, false otherwise
	 */
	public static boolean isCapturing() {
		return consoleCount > 0;
	}

	/**
	 * Start capture logs.
	 */
	private static void startCaptureLog() {
		// java log
		javaLoggingHandler = new JavaLoggingHandler();
		javaLoggingHandler.setLevel(Level.ALL);
		Logger.getLogger("").addHandler(javaLoggingHandler);

		// log4j
		log4j2Appender = new Log4j2Appender("LogCapturerAppender", null, PatternLayout.createDefaultLayout(),
				true, Property.EMPTY_ARRAY);
		log4j2Appender.start();
		org.apache.logging.log4j.core.Logger rootLogger = (org.apache.logging.log4j.core.Logger) LogManager
				.getRootLogger();
		rootLogger.addAppender(log4j2Appender);
	}

	/**
	 * Stop capture logs.
	 */
	private static void stopCaptureLog() {
		// remove java log
		if (javaLoggingHandler != null) {
			Logger.getLogger("").removeHandler(javaLoggingHandler);
			javaLoggingHandler = null;
		}

		// remove log4j
		if (log4j2Appender != null) {
			log4j2Appender.stop();
			org.apache.logging.log4j.core.Logger rootLogger = (org.apache.logging.log4j.core.Logger) LogManager
					.getRootLogger();
			rootLogger.removeAppender(log4j2Appender);
			log4j2Appender = null;
		}
	}

	/**
	 * Custom OutputStream implementation that captures output with caching functionality
	 */
	private static class CaptureOS extends OutputStream {
		private OutputStream originalStream;

		/**
		 * Constructs a CaptureOS with specified parameters
		 * @param originalStream the original output stream to mirror
		 * @param threshold the buffer size threshold for flushing
		 */
		public CaptureOS(OutputStream originalStream) {
			this.originalStream = originalStream;
		}

		/**
		 * Writes a byte to the stream, adding to buffer and flushing when threshold or newline is reached
		 * @param b the byte to write
		 * @throws IOException if an I/O error occurs
		 */
		public void write(int b) throws IOException {
			if (originalStream != null)
				originalStream.write(b);
			byte[] singleByte = new byte[1];
			singleByte[0] = (byte) b;
			sendText(new String(singleByte, charset));
		}

		/**
		* Writes a byte array to the stream
		* @param b the data to write
		* @throws IOException if an I/O error occurs
		*/
		public void write(byte[] b) throws IOException {
			write(b, 0, b.length);
		}

		/**
		 * Writes a portion of a byte array to the stream
		 * @param b the data to write
		 * @param off the start offset in the data
		 * @param len the number of bytes to write
		 * @throws IOException if an I/O error occurs
		 */
		public void write(byte[] b, int off, int len) throws IOException {
			if (originalStream != null)
				originalStream.write(b, off, len);
			sendText(new String(b, off, len, charset));
		}

		/**
		 * Writes a portion of a byte array to the stream
		 * @param b the data to write
		 * @param off the start offset in the data
		 * @param len the number of bytes to write
		 * @throws IOException if an I/O error occurs
		 */
		public void simpleWrite(byte[] b, int off, int len) throws IOException {
			sendText(new String(b, off, len, charset));
		}

		/**
		 * Flushes the stream, ensuring any buffered data is processed
		 * @throws IOException if an I/O error occurs
		 */
		public void flush() throws IOException {
			if (originalStream != null)
				originalStream.flush();
		}

		/**
		 * Closes the stream and releases resources
		 * @throws IOException if an I/O error occurs
		 */
		public void close() throws IOException {
			if (originalStream != null) {
				try {
					originalStream.flush();
				} catch (Throwable e) {
				}
				originalStream = null;
			}
		}

		/**
		 * Send text to the client.
		 * @param text the text to send.
		 */
		private void sendText(String text) {
			if (!text.isEmpty()) {
				try {
					WSUtil.send("$console", text);
				} catch (Throwable e) {
				}
			}
		}
	}

	/**
	 * Java Logging handler
	 */
	private static class JavaLoggingHandler extends Handler {
		private Formatter defaultFormatter = new SimpleFormatter();

		public void publish(LogRecord record) {
			byte[] bytes;
			String logMessage = defaultFormatter.format(record);
			try {
				bytes = logMessage.getBytes(charset);
				captureStream.simpleWrite(bytes, 0, bytes.length);
			} catch (IOException e) {
			}
		}

		public void flush() {
		}

		public void close() {
		}
	}

	/**
	 * Log4j2 Appender
	 */
	private static class Log4j2Appender extends AbstractAppender {
		protected Log4j2Appender(String name, org.apache.logging.log4j.core.Filter filter,
				org.apache.logging.log4j.core.Layout<?> layout, boolean ignoreExceptions,
				Property[] properties) {
			super(name, filter, layout, ignoreExceptions, properties);
		}

		public void append(LogEvent event) {
			byte[] logBytes = getLayout().toByteArray(event);
			try {
				captureStream.simpleWrite(logBytes, 0, logBytes.length);
			} catch (IOException e) {
			}
		}
	}
}