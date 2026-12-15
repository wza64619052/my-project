package com.wb.job;

import org.quartz.Job;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

import com.wb.util.DateUtil;
import com.wb.util.JobUtil;
import com.wb.util.LogUtil;

/**
 * Demo job.
 */
//@DisallowConcurrentExecution
public class DemoJob implements Job {
	/**
	 * Static lock.
	 */
	private static final Object lock = new Object();

	/**
	 * No concurrent running flag.
	 */
	private static boolean isRunning = false;

	/**
	 * Job execute handler.
	 */
	public void execute(JobExecutionContext context) throws JobExecutionException {
		JobDataMap dataMap = context.getJobDetail().getJobDataMap();
		boolean notConcurrent = !dataMap.getBoolean("wb.concurrent");
		long start;
		String jobName = null;

		if (notConcurrent) {
			synchronized (lock) {
				if (isRunning)
					return;
				isRunning = true;
			}
		}
		try {
			start = System.currentTimeMillis();
			jobName = dataMap.getString("wb.name");
			LogUtil.info("Start job [" + jobName + "] at " + DateUtil.format(context.getFireTime()));
			LogUtil.info("Do something...");
			LogUtil.info(
					"Finish job [" + jobName + "] in " + DateUtil.format(System.currentTimeMillis() - start));
		} catch (Throwable e) {
			LogUtil.except(e);
			// throw new JobExecutionException("Execute job [" + jobName + "] failed.", e);
		} finally {
			if (notConcurrent)
				isRunning = false;
			if (dataMap.getBoolean("wb.autoRemoved")) {
				JobUtil.removeJob(dataMap.getString("wb.id"));
			}
		}
	}
}