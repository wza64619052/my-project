package com.wb.graal;

import org.graalvm.polyglot.Context;

/**
 * Debugging context object.
 */
public class DebugContext {
	/**
	 * Debugging status: 0 disabled, 1 enabled.
	 */
	public int status;
	/**
	 * Debugging context.
	 */
	public Context context;
	/**
	 * Debugging path.
	 */
	public String debugPath;
	/**
	 * User id.
	 */
	public String userid;
}
