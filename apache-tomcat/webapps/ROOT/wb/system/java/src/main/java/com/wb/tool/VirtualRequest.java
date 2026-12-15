package com.wb.tool;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.security.Principal;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.json.JSONObject;

import jakarta.servlet.AsyncContext;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletConnection;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpUpgradeHandler;
import jakarta.servlet.http.Part;

/**
 * Virtual HttpServletRequest object.
 */
public class VirtualRequest implements HttpServletRequest {
	/**
	 * Virtual request flag.
	 */
	public boolean isVirtual = true;
	/**
	 * Attribute map.
	 */
	private HashMap<String, Object> attributeMap;
	/**
	 * Parameter map.
	 */
	private HashMap<String, String[]> paramMap;
	/**
	 * Http session.
	 */
	private HttpSession session;

	public VirtualRequest() {
		attributeMap = new HashMap<String, Object>();
		paramMap = new HashMap<String, String[]>();
	}

	public VirtualRequest(HttpSession session) {
		this();
		this.session = session;
	}

	/**
	 * Set parameters.
	 * @param params Parameters object.
	 */
	public void setParams(JSONObject params) {
		if (params == null)
			return;
		var ks = params.keySet();
		for (String name : ks) {
			attributeMap.put(name, params.opt(name));
		}
	}

	public AsyncContext getAsyncContext() {
		return null;
	}

	public Object getAttribute(String name) {
		return attributeMap.get(name);
	}

	public Enumeration<String> getAttributeNames() {
		return Collections.enumeration(attributeMap.keySet());
	}

	public String getCharacterEncoding() {
		return "utf-8";
	}

	public int getContentLength() {
		return 0;
	}

	public long getContentLengthLong() {
		return 0;
	}

	public String getContentType() {
		return null;
	}

	public DispatcherType getDispatcherType() {
		return null;
	}

	public ServletInputStream getInputStream() throws IOException {
		return null;
	}

	public String getLocalAddr() {
		return null;
	}

	public String getLocalName() {
		return null;
	}

	public int getLocalPort() {
		return 0;
	}

	public Locale getLocale() {
		return null;
	}

	public Enumeration<Locale> getLocales() {
		return null;
	}

	public String getParameter(String name) {
		Object value = attributeMap.get(name);
		if (value == null)
			return null;
		else
			return value.toString();
	}

	public Map<String, String[]> getParameterMap() {
		return paramMap;
	}

	public Enumeration<String> getParameterNames() {
		return Collections.enumeration(paramMap.keySet());
	}

	public String[] getParameterValues(String arg0) {
		return null;
	}

	public String getProtocol() {
		return null;
	}

	public BufferedReader getReader() throws IOException {
		return null;
	}

	public String getRealPath(String arg0) {
		return null;
	}

	public String getRemoteAddr() {
		return "127.0.0.1";
	}

	public String getRemoteHost() {
		return "localhost";
	}

	public int getRemotePort() {
		return 0;
	}

	public RequestDispatcher getRequestDispatcher(String arg0) {
		return null;
	}

	public String getScheme() {
		return null;
	}

	public String getServerName() {
		return null;
	}

	public int getServerPort() {
		return 0;
	}

	public ServletContext getServletContext() {
		return null;
	}

	public boolean isAsyncStarted() {
		return false;
	}

	public boolean isAsyncSupported() {
		return false;
	}

	public boolean isSecure() {
		return false;
	}

	public void removeAttribute(String name) {
		attributeMap.remove(name);
	}

	public void setAttribute(String name, Object value) {
		attributeMap.put(name, value);
	}

	public void setCharacterEncoding(String arg0) throws UnsupportedEncodingException {
	}

	public AsyncContext startAsync() throws IllegalStateException {
		return null;
	}

	public AsyncContext startAsync(ServletRequest arg0, ServletResponse arg1) throws IllegalStateException {
		return null;
	}

	public boolean authenticate(HttpServletResponse arg0) throws IOException, ServletException {
		return false;
	}

	public String changeSessionId() {
		return null;
	}

	public String getAuthType() {
		return null;
	}

	public String getContextPath() {
		return null;
	}

	public Cookie[] getCookies() {
		return null;
	}

	public long getDateHeader(String arg0) {
		return 0;
	}

	public String getHeader(String arg0) {
		return null;
	}

	public Enumeration<String> getHeaderNames() {
		return null;
	}

	public Enumeration<String> getHeaders(String arg0) {
		return null;
	}

	public int getIntHeader(String arg0) {
		return 0;
	}

	public String getMethod() {
		return null;
	}

	public Part getPart(String arg0) throws IOException, ServletException {
		return null;
	}

	public Collection<Part> getParts() throws IOException, ServletException {
		return null;
	}

	public String getPathInfo() {
		return null;
	}

	public String getPathTranslated() {
		return null;
	}

	public String getQueryString() {
		return null;
	}

	public String getRemoteUser() {
		return null;
	}

	public String getRequestURI() {
		return null;
	}

	public StringBuffer getRequestURL() {
		return null;
	}

	public String getRequestedSessionId() {
		return null;
	}

	public String getServletPath() {
		return "";
	}

	public HttpSession getSession() {
		return session;
	}

	public HttpSession getSession(boolean arg0) {
		return session;
	}

	public Principal getUserPrincipal() {
		return null;
	}

	public boolean isRequestedSessionIdFromCookie() {
		return false;
	}

	public boolean isRequestedSessionIdFromURL() {
		return false;
	}

	public boolean isRequestedSessionIdFromUrl() {
		return false;
	}

	public boolean isRequestedSessionIdValid() {
		return false;
	}

	public boolean isUserInRole(String arg0) {
		return false;
	}

	public void login(String arg0, String arg1) throws ServletException {
	}

	public void logout() throws ServletException {
	}

	public <T extends HttpUpgradeHandler> T upgrade(Class<T> httpUpgradeHandlerClass)
			throws IOException, ServletException {
		return null;
	}

	public String getProtocolRequestId() {
		return null;
	}

	public String getRequestId() {
		return null;
	}

	public ServletConnection getServletConnection() {
		return null;
	}
}
