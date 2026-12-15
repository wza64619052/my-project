package com.wb.tool;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Module runtime data.
 */
public class ModuleRuntime {
	/**
	 * Call times.
	 */
	public AtomicLong times = new AtomicLong(0);

	/**
	 * Call duration.
	 */
	public AtomicLong duration = new AtomicLong(0);

	/**
	 * Last access time;
	 */
	public volatile long lastAccess;
}
