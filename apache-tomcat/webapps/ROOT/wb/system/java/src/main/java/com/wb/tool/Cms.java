package com.wb.tool;

import java.util.concurrent.ConcurrentHashMap;

/**
 * CMS data buffer.
 */
public class Cms {
	/** The cached map. */
	public static ConcurrentHashMap<String, CmsData> buffer = new ConcurrentHashMap<String, CmsData>();
}
