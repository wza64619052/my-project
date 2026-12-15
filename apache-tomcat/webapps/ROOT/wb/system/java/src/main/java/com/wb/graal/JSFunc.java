package com.wb.graal;

import java.io.Closeable;
import java.io.IOException;

import org.graalvm.polyglot.Value;

import com.wb.tool.VirtualRequest;
import com.wb.tool.VirtualResponse;
import com.wb.util.StringUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * JavaScript function wrapper. Used to run any static JS function in Java.
 */
public class JSFunc implements Closeable {
	/** JS execute context */
	private ContextWrapper contextWrapper;
	/** JS function */
	private Value fn;
	/** Indicates whether some errors occurred during the method execution. */
	private boolean hasExcept;

	/**
	 * Create a new JS function with the specified name.
	 * @param functionName Static function name.
	 * @param request Sharing HttpServletRequest object.
	 * @param response Sharing HttpServletResponse object.
	 */
	public JSFunc(String functionName, HttpServletRequest request, HttpServletResponse response)
			throws Exception {
		contextWrapper = ContextPool.getAndEnter();
		try {
			String names[];
			contextWrapper.init.executeVoid("wb", request, response);
			names = StringUtil.split(functionName, ".");
			fn = contextWrapper.bindings;
			for (String name : names) {
				fn = fn.getMember(name);
				if (fn == null)
					break;
			}
			if (fn == null)
				throw new Exception("Function \"" + functionName + "\" does not exist.");
		} catch (Throwable e) {
			close();
			throw e;
		}
	}

	/**
	 * Create a new JS function with the specified name.
	 * @param functionName Static function name.
	 */
	public JSFunc(String functionName) throws Exception {
		this(functionName, new VirtualRequest(), new VirtualResponse());
	}

	/**
	 * Execute the current function with arguments.
	 * @return The value returned by the function.
	 */
	public String execute(Object... arguments) {
		Value result;
		hasExcept = true;
		result = fn.execute(arguments);
		hasExcept = false;
		if (result.isNull())
			return null;
		else
			return result.toString();
	}

	/**
	 * Close the function and free all resources.
	 */
	public void close() throws IOException {
		try {
			contextWrapper.clear.executeVoid(hasExcept);
		} finally {
			ContextPool.leaveAndClose(contextWrapper);
		}
	}
}
