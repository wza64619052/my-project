package com.wb.tool;

import java.util.concurrent.locks.ReentrantLock;

/**
 * Thread lock data.
 */
public class LockData {
	/**
	 * Lock object.
	 */
	public final ReentrantLock lock;
	/**
	 * Lock count.
	 */
	public volatile int count = 1;

	/**
	 * Create a lock data.
	 * @param fair Whether it is a fair lock. 
	 */
	public LockData(boolean fair) {
		lock = new ReentrantLock(fair);
	}
}
