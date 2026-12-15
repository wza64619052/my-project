package com.wb.util;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.SequenceInputStream;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.catalina.connector.ClientAbortException;
import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.commons.fileupload.servlet.ServletFileUpload;
import org.apache.commons.io.IOUtils;
import org.json.JSONArray;
import org.json.JSONObject;

import com.wb.common.Config;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Web utilities.
 */
public class WebUtil {
	/**
	 * Http client.
	 */
	private static final HttpClient HTTPClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(10)).version(HttpClient.Version.HTTP_2)
			.followRedirects(HttpClient.Redirect.NORMAL).build();

	/**
	 * Http Client map.
	 */
	private static final ConcurrentHashMap<String, HttpClient> clientMap = new ConcurrentHashMap<>();

	/**
	 * Executes an HTTP request with the specified parameters. All params/data InputStream will be auto closed.
	 *
	 * @param url The target URL.
	 * @param params A map of query or form parameters. If value is bytes[] or InputStream, key is name or name|filename.
	 * @return The result text.
	 */
	public static String submit(String url, JSONObject params) throws Exception {
		var map = WebUtil.submit(url, null, params, null, null, 0, false, 1, null, null, 0, null);
		return new String((byte[]) map.opt("result"), StandardCharsets.UTF_8);
	}

	/**
	 * Executes an HTTP request with the specified parameters. All params/data InputStream will be auto closed.
	 *
	 * @param url The target URL.
	 * @param method The HTTP method. Default to auto detect, "POST" if params/data not empty。
	 * @param params A map of query or form parameters. If value is bytes[] or InputStream, key is name or name|filename.
	 * @param data The request body.
	 * @param headers A map of HTTP headers.
	 * @param timeout The request timeout in milliseconds. <=0 never timeout.
	 * @param form Whether to submit parameters using "multipart/form-data" encoding. Force to `true` if `params`
	 * contains InputStream/byte[]. When this parameter is specified, the `data` parameter becomes invalid.
	 * @param responseType Response type: 0: discard response data, 1: bytes, 2: InputStream.
	 * @param charsetText The character encoding for sending text. Defaults to "utf-8".
	 * @param host HOST address.
	 * @param port Port number.
	 * @param proxyType Proxy type.
	 * @return The result JSONObject {result: bytes/InputStream, code, headers: header map, cookie: cookie text}.
	 */
	public static JSONObject submit(String url, String method, JSONObject params, Object data,
			JSONObject headers, int timeout, boolean form, int responseType, String charsetText, String host,
			int port, String proxyType) throws Exception {
		SysUtil.checkNull(url, "null URL");
		HttpRequest.Builder builder = HttpRequest.newBuilder();
		var result = new JSONObject();
		Object value, obj;
		HttpClient httpClient;
		String boundary = null;
		List<InputStream> streamsToClose = new ArrayList<>();
		boolean dataIsInputStream, isInputStream;
		String strValue;
		JSONArray ja;
		int i, j;
		Charset charset;

		dataIsInputStream = data instanceof InputStream;
		if (dataIsInputStream)
			streamsToClose.add((InputStream) data);
		if (params != null) {
			for (var key : params.keySet()) {
				value = JsonUtil.opt(params, key);
				isInputStream = value instanceof InputStream;
				if (isInputStream)
					streamsToClose.add((InputStream) value);
				if (isInputStream || value instanceof byte[]) {
					form = true;
				}
				if (value instanceof JSONArray) {
					ja = (JSONArray) value;
					j = ja.length();
					for (i = 0; i < j; i++) {
						obj = ja.opt(i);
						isInputStream = obj instanceof InputStream;
						if (isInputStream)
							streamsToClose.add((InputStream) obj);
						if (isInputStream || obj instanceof byte[]) {
							form = true;
						}
					}
				}
			}
		}
		try {
			if (charsetText == null)
				charset = StandardCharsets.UTF_8;
			else
				charset = Charset.forName(charsetText);
			if (StringUtil.isEmpty(host))
				httpClient = HTTPClient;
			else
				httpClient = getProxyClient(host, port, proxyType);
			if (StringUtil.isEmpty(method)) {
				if (params != null && !params.isEmpty() || data != null)
					method = "POST";
				else
					method = "GET";
			}
			if (headers != null) {
				for (var key : headers.keySet()) {
					strValue = headers.optString(key, null);
					if (strValue != null) {
						builder.header(key, strValue);
					}
				}
			}
			if (timeout > 0)
				builder.timeout(Duration.ofMillis(timeout));
			if (headers == null || !JsonUtil.hasKey(headers, "Content-Type")) {
				String contentType;
				if (form) {
					boundary = "B___" + SysUtil.getId();
					contentType = "multipart/form-data; boundary=" + boundary;
				} else if (data instanceof byte[] || dataIsInputStream) {
					contentType = "application/octet-stream";
				} else if (data instanceof JSONObject || data instanceof JSONArray) {
					contentType = "application/json; charset=" + charset.name();
				} else {
					if (data == null)
						contentType = "application/x-www-form-urlencoded; charset=" + charset.name();
					else
						contentType = "text/plain; charset=" + charset.name();
				}
				builder.header("Content-Type", contentType);
			}
			if (!form && "GET".equals(method)) {
				builder.uri(getURI(url, params, charset));
				builder.GET();
			} else {
				BodyPublisher bodyPublisher;
				boolean uploadParams = false;

				if (form) {
					bodyPublisher = buildMultipartBody(params, boundary, charset);
				} else {
					bodyPublisher = BodyPublishers.noBody();
					if (data instanceof byte[]) {
						bodyPublisher = BodyPublishers.ofByteArray((byte[]) data);
					} else if (data instanceof InputStream) {
						InputStream in = (InputStream) data;
						bodyPublisher = HttpRequest.BodyPublishers.ofInputStream(() -> in);
					} else {
						if (data == null) {
							if (params != null && !params.isEmpty()) {
								uploadParams = true;
								bodyPublisher = BodyPublishers.ofString(buildQueryString(params, charset));
							}
						} else {
							bodyPublisher = BodyPublishers.ofString(data.toString(), charset);
						}
					}
				}
				if (uploadParams)
					builder.uri(URI.create(url));
				else
					builder.uri(getURI(url, params, charset));
				builder.method(method, bodyPublisher);
			}
			if (responseType == 0) {
				HttpResponse<Void> response = httpClient.send(builder.build(),
						HttpResponse.BodyHandlers.discarding());
				result.put("code", response.statusCode());
			} else {
				List<String> cookies;
				Object resp, code;
				Map<String, List<String>> header;
				if (responseType == 1) {
					HttpResponse<byte[]> response = httpClient.send(builder.build(),
							HttpResponse.BodyHandlers.ofByteArray());
					resp = response.body();
					code = response.statusCode();
					header = response.headers().map();
					cookies = response.headers().allValues("Set-Cookie");
				} else {
					HttpResponse<InputStream> response = httpClient.send(builder.build(),
							HttpResponse.BodyHandlers.ofInputStream());
					resp = response.body();
					code = response.statusCode();
					header = response.headers().map();
					cookies = response.headers().allValues("Set-Cookie");
				}
				result.put("result", resp);
				result.put("code", code);
				result.put("header", new JSONObject(header));
				result.put("cookie", String.join("; ", cookies));
			}
		} finally {
			for (var is : streamsToClose) {
				SysUtil.close(is); // silent close
			}
		}
		return result;
	}

	/**
	 * Get proxy Http Client.
	 * @param host HOST address.
	 * @param port Port number.
	 * @param proxyType Proxy type.
	 * @return Http Client.
	 */
	private static HttpClient getProxyClient(String host, int port, String proxyType) {
		String finalType = StringUtil.select(proxyType, "HTTP").toUpperCase();
		String cacheKey = host + ":" + port + ":" + finalType;

		if (clientMap.size() > 100) {
			var client = clientMap.get(cacheKey);
			if (client == null)
				return createProxyClient(host, port, finalType);
			else
				return client;
		}
		return clientMap.computeIfAbsent(cacheKey, key -> {
			return createProxyClient(host, port, finalType);
		});
	}

	/**
	 * Create proxy Http Client.
	 * @param host HOST address.
	 * @param port Port number.
	 * @param proxyType Proxy type.
	 * @return Http Client.
	 */
	private static HttpClient createProxyClient(String host, int port, String proxyType) {
		Proxy.Type type = Proxy.Type.valueOf(proxyType);
		InetSocketAddress proxyAddress = new InetSocketAddress(host, port);
		final Proxy.Type finalType = type;
		ProxySelector proxySelector = new ProxySelector() {
			public List<Proxy> select(URI uri) {
				return Collections.singletonList(new Proxy(finalType, proxyAddress));
			}

			public void connectFailed(URI uri, SocketAddress sa, IOException e) {
				LogUtil.except(e);
			}
		};
		return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
				.version(HttpClient.Version.HTTP_2).followRedirects(HttpClient.Redirect.NORMAL)
				.proxy(proxySelector).build();
	}

	/**
	 * Builds the request URI by appending encoded query parameters to the base URL.
	 *
	 * @param url The base URL string.
	 * @param params The map of parameters to be appended as query strings.
	 * @return The query URL String.
	 */
	private static String buildQueryString(JSONObject params, Charset charset) {
		if (params == null || params.isEmpty()) {
			return "";
		}
		StringBuilder sb = new StringBuilder();
		String v;
		boolean isFirst = true;

		for (var k : params.keySet()) {
			if (isFirst)
				isFirst = false;
			else
				sb.append('&');
			v = params.optString(k);
			sb.append(URLEncoder.encode(k, charset).replace("+", "%20")).append("=")
					.append(URLEncoder.encode(v, charset).replace("+", "%20"));
		}
		return sb.toString();
	}

	/**
	 * Get URI by url and params.
	 *
	 * @param url The base URL string.
	 * @param params The map of parameters to be appended as query strings.
	 * @param charset The charset.
	 * @return The constructed URI object.
	 */
	private static URI getURI(String url, JSONObject params, Charset charset) {
		if (params == null || params.isEmpty())
			return URI.create(url);
		return URI.create(url + (url.contains("?") ? "&" : "?") + buildQueryString(params, charset));
	}

	/**
	 * Builds a multipart/form-data request body.
	 * @param params The map of parameters to be included in the body.
	 * @param boundary The boundary string for the multipart content.
	 * @return The body publisher object.
	 */
	private static BodyPublisher buildMultipartBody(JSONObject params, String boundary, Charset charset) {
		List<InputStream> parts = new ArrayList<>();
		Object value;
		JSONArray ja;
		int i, j, k = 0;
		boolean hasSlash;
		String[] names = null;

		for (var key : params.keySet()) {
			value = JsonUtil.opt(params, key);
			if (value instanceof JSONArray) {
				ja = (JSONArray) value;
				j = ja.length();
				hasSlash = key.contains("|");
				if (hasSlash) {
					names = StringUtil.split(key, "|");
					k = names.length - 1;
					key = names[0];
				}
				for (i = 0; i < j; i++) {
					appendPart(parts, key, hasSlash && i < k ? names[i + 1] : key, ja.opt(i), boundary,
							charset);
				}
			} else {
				appendPart(parts, StringUtil.getNamePart(key, '|'), StringUtil.getValuePart(key, '|'), value,
						boundary, charset);
			}
		}
		parts.add(new ByteArrayInputStream(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8)));
		Enumeration<InputStream> enumeration = Collections.enumeration(parts);
		InputStream combinedStream = new SequenceInputStream(enumeration);
		return BodyPublishers.ofInputStream(() -> combinedStream);
	}

	/**
	 * Appends a single multipart part to the parts list. Handles InputStream, byte[],
	 * and text values. For binary types the key may contain a pipe-separated filename
	 * in the format "name|filename".
	 *
	 * @param parts The list of input streams representing body parts.
	 * @param key The field name.
	 * @param filename The filename.
	 * @param value The part value: InputStream, byte[], or text object.
	 * @param boundary The multipart boundary string.
	 * @param charset The character encoding used for text parts.
	 */
	private static void appendPart(List<InputStream> parts, String key, String filename, Object value,
			String boundary, Charset charset) {
		String prefix = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"";
		boolean isStream = value instanceof InputStream;
		if (isStream || value instanceof byte[]) {
			prefix += key + "\"; filename=\"" + filename + "\"\r\n\r\n";
			parts.add(new ByteArrayInputStream(prefix.getBytes(StandardCharsets.UTF_8)));
			if (isStream)
				parts.add((InputStream) value);
			else
				parts.add(new ByteArrayInputStream((byte[]) value));
			parts.add(new ByteArrayInputStream("\r\n".getBytes(StandardCharsets.UTF_8)));
		} else {
			prefix += key + "\"\r\nContent-Type: text/plain; charset=" + charset.name() + "\r\n\r\n";
			parts.add(new ByteArrayInputStream(prefix.getBytes(StandardCharsets.UTF_8)));
			if (value == null)
				value = "";
			parts.add(new ByteArrayInputStream((value.toString() + "\r\n").getBytes(charset)));
		}
	}

	/**
	 * Sends the specified object data to the response and flush it immediately. If the object is text,
	 * the default content type will be set to text/html;
	 * @param response The response object.
	 * @param object The object to be sent.
	 */
	public static void send(HttpServletResponse response, Object object) throws IOException {
		if (response.isCommitted())
			return;
		try {
			OutputStream os = response.getOutputStream();
			boolean nullType = response.getContentType() == null;

			if (object instanceof InputStream) {
				if (nullType)
					response.setContentType("application/octet-stream");
				IOUtils.copy((InputStream) object, os);
			} else {
				// none stream
				byte[] bytes;

				if (object instanceof byte[]) {
					bytes = (byte[]) object;
					if (nullType)
						response.setContentType("application/octet-stream");
				} else {
					String text;
					if (object == null)
						text = "null";
					else
						text = object.toString();
					bytes = text.getBytes(StandardCharsets.UTF_8);
					if (nullType)
						response.setContentType("text/html;charset=utf-8");
				}
				response.setContentLength(bytes.length);
				os.write(bytes);
			}
			response.flushBuffer();
		} catch (ClientAbortException e) {
			// Ignore client abort exception
		}
	}

	/**
	 * Adds a cookie to the specified response object.
	 * @param response The response object.
	 * @param name Cookie name.
	 * @param value Cookie value.
	 * @param expiry TThe length of the timeout in seconds. -1 means deleted after the client
	 * is closed, and 0 means deleted.
	 * @return Cookie object.
	 */
	public static Cookie addCookie(HttpServletResponse response, String name, String value, int expiry) {
		Cookie cookie = new Cookie(name, value);

		cookie.setMaxAge(expiry);
		response.addCookie(cookie);
		return cookie;
	}

	/**
	 * Get the value of the specified name in the HttpServletRequest and its associated HttpSession.
	 * The priority is : HttpSession attribute, HttpServletRequest attribute, and HttpServletRequest parameter.
	 * returns null if none exist.
	 * @param request The request object.
	 * @param name The name.
	 * @return The value obtained.
	 */
	public static Object get(HttpServletRequest request, String name) {
		HttpSession session = request.getSession(false);
		Object value;

		if (session == null || (value = getAttribute(session, name)) == null) {
			value = request.getAttribute(name);
			if (value == null)
				return request.getParameter(name);
			else
				return value;
		} else
			return value;
	}

	/**
	 * Get session attribute value.
	 * @param session http session.
	 * @param name attribute name.
	 * @return attribute value.
	 */
	public static Object getAttribute(HttpSession session, String name) {
		try {
			return session.getAttribute(name);
		} catch (Throwable e) {
			return null;
		}
	}

	/**
	 * Get the string value of the specified name in the HttpServletRequest and its associated HttpSession.
	 * The priority is : HttpSession attribute, HttpServletRequest attribute, and HttpServletRequest parameter.
	 * returns null if none exist.
	 * @param request The request object.
	 * @param name The name.
	 * @return The string value obtained.
	 */
	public static String getString(HttpServletRequest request, String name) {
		Object object = get(request, name);
		return object == null ? null : object.toString();
	}

	/**
	 * Encode the file name into a browser-recognized string that uses a browser-specific encoding.
	 * @param request The request object.
	 * @param filename The file name.
	 * @return The encoded file name.
	 */
	public static String encodeFilename(HttpServletRequest request, String filename) throws IOException {
		return "filename=\""
				+ new String(filename.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1) + "\"";
	}

	/**
	 * Get all values in the HttpServletRequest and its associated HttpSession.
	 * The priority is : HttpSession attribute, HttpServletRequest attribute, and HttpServletRequest parameter.
	 * @param request The request object.
	 * @return The JSONObject which contains all values.
	 */
	public static JSONObject get(HttpServletRequest request) {
		String name, values[];
		HttpSession session;
		var json = new JSONObject();
		var params = request.getParameterMap().entrySet();
		var requestAttrs = request.getAttributeNames();

		// request parameters
		for (var param : params) {
			values = param.getValue();
			json.put(param.getKey(), values.length == 1 ? values[0] : values);
		}
		// request attributes
		while (requestAttrs.hasMoreElements()) {
			name = requestAttrs.nextElement().toString();
			json.put(name, request.getAttribute(name));
		}
		// session attributes
		session = request.getSession(false);
		if (session != null) {
			Enumeration<?> sessionAttrs = session.getAttributeNames();
			while (sessionAttrs.hasMoreElements()) {
				name = sessionAttrs.nextElement().toString();
				if (!name.equals("sys.listener"))
					json.put(name, session.getAttribute(name));
			}
		}
		return json;
	}

	/**
	 * Replaces the values in the specified name using the _$name$_ syntax with values in request.
	 * @param text The text to be replaced.
	 * @param request The request object.
	 * @return Replaced text.
	 */
	public static String replaceParams(String text, HttpServletRequest request) {
		int start = 0, startPos = text.indexOf("_$", start), endPos = text.indexOf("$_", startPos + 2);

		if (startPos > -1 && endPos > -1) {
			String paramName, paramValue;
			StringBuilder buf = new StringBuilder(text.length());

			while (startPos > -1 && endPos > startPos) {
				paramName = text.substring(startPos + 2, endPos);
				paramValue = getString(request, paramName);
				buf.append(text.substring(start, startPos));
				if (paramValue != null)
					buf.append(paramValue);
				start = endPos + 2;
				startPos = text.indexOf("_$", start);
				endPos = text.indexOf("$_", startPos + 2);
			}
			buf.append(text.substring(start));
			return buf.toString();
		} else
			return text;
	}

	/**
	 * Determines whether the specified request is made by Ajax which contains "W-Requested-With".
	 * @param request The request object.
	 * @return The result.
	 */
	public static boolean fromAjax(HttpServletRequest request) {
		return "XMLHttpRequest".equals(request.getHeader("W-Requested-With"))
				|| "XMLHttpRequest".equals(get(request, "W-Requested-With"));
	}

	/**
	 * Gets the user id of the session associated with the request object.
	 * @param request The request object.
	 * @return The user id or null if not exist.
	 */
	public static String getUserid(HttpServletRequest request) {
		return getUserid(request.getSession(false));
	}

	/**
	 * Gets the user id of the session.
	 * @param request The session object.
	 * @return The user id or null if not exist.
	 */
	public static String getUserid(HttpSession session) {
		if (session == null)
			return null;
		else
			return (String) getAttribute(session, "sys.userid");
	}

	/**
	 * Determines whether the user is logged on.
	 * @param request The request object.
	 * @return The result.
	 */
	public static boolean isLogined(HttpServletRequest request) {
		return isLogined(request.getSession(false));
	}

	/**
	 * Determines whether the user is logged on.
	 * @param request The request object.
	 * @return The result.
	 */
	public static boolean isLogined(HttpSession session) {
		if (session == null)
			return false;
		try {
			return session.getAttribute("sys.userid") != null;
		} catch (Throwable e) {
			return false;
		}
	}

	/**
	 * Handle the parameters submitted by the file upload and get all parameters.
	 * @param request The request object.
	 * @return Uploaded parameters.
	 */
	@SuppressWarnings("unchecked")
	public static List<FileItem> setUploadFile(HttpServletRequest request) throws Exception {
		DiskFileItemFactory factory = new DiskFileItemFactory();
		ServletFileUpload upload = new ServletFileUpload(factory);
		List<FileItem> list;
		String fieldName;
		Object oldValue, newValue;
		HashMap<String, Object> fileMap;
		ArrayList<Object> valueList;

		if (Config.uploadMaxSize != -1)
			upload.setFileSizeMax(Config.uploadMaxSize);
		if (Config.uploadTotalMaxSize != -1)
			upload.setSizeMax(Config.uploadTotalMaxSize);
		if (Config.uploadBufferSize != 10240)
			factory.setSizeThreshold(Config.uploadBufferSize);
		list = upload.parseRequest(request);
		if (list == null || list.size() == 0)
			return null;
		try {
			for (var item : list) {
				fieldName = item.getFieldName();
				oldValue = request.getAttribute(fieldName);
				if (item.isFormField()) {
					newValue = item.getString("utf-8");
				} else {
					newValue = fileMap = new HashMap<String, Object>();
					fileMap.put("stream", item.getInputStream());
					fileMap.put("name", FileUtil.getFilename(item.getName()));
					fileMap.put("size", item.getSize());
				}
				if (oldValue == null) {
					request.setAttribute(fieldName, newValue);
				} else {
					if (oldValue instanceof ArrayList) {
						((ArrayList<Object>) oldValue).add(newValue);
					} else {
						valueList = new ArrayList<Object>();
						valueList.add(oldValue);
						valueList.add(newValue);
						request.setAttribute(fieldName, valueList);
					}
				}
			}
		} catch (Throwable e) {
			clearUploadFile(request, list);
			throw e;
		}
		return list;
	}

	/**
	 * Clear uploaded files.
	 * @param request The request object.
	 * @param list The uploaded items.
	 */
	public static void clearUploadFile(HttpServletRequest request, List<FileItem> list) {
		Object object;

		for (FileItem item : list) {
			if (!item.isFormField() && !item.isInMemory()) {
				object = request.getAttribute(item.getFieldName());
				if (object instanceof InputStream)
					IOUtils.closeQuietly((InputStream) object);
				item.delete();
			}
		}
	}
}
