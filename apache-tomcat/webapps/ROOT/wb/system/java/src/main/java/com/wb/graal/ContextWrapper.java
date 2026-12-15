package com.wb.graal;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Value;

/**
 * Context wrapper.
 */
public class ContextWrapper {
	/** Execute context. */
	public Context context;
	/** Context bindings */
	public Value bindings;
	/** Globals variable */
	public Value globals;
	/** Init function. */
	public Value init;
	/** Clear function. */
	public Value clear;

	/**
	 * Create a new context wrapper.
	 * @param context Execution context.
	 */
	ContextWrapper(Context context) {
		this.context = context;
		bindings = context.getBindings("js");
		globals = bindings.getMember("Globals");
		init = globals.getMember("init");
		clear = globals.getMember("clear");
	}
}