package com.wb.job;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.quartz.Job;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

import com.wb.graal.Executor;
import com.wb.util.DateUtil;
import com.wb.util.JobUtil;
import com.wb.util.LogUtil;

/**
 * Job for executing server script.
 */
public class ScriptJob implements Job {
	/**
	 * No concurrent running jobs set.
	 */
	private static final Set<String> runningJobs = ConcurrentHashMap.newKeySet();

	/**
	 * Job execute handler.
	 */
	public void execute(JobExecutionContext context) throws JobExecutionException {
		JobDataMap dataMap = context.getJobDetail().getJobDataMap();
		boolean notConcurrent = !dataMap.getBoolean("wb.concurrent");
		String jobId = dataMap.getString("wb.id");
		long start;
		String jobName = null;
		String[] params = { "dataMap" };
		Object[] values = { dataMap };

		if (notConcurrent) {
			if (!runningJobs.add(jobId)) {
				return;
			}
		}
		try {
			start = System.currentTimeMillis();
			jobName = dataMap.getString("wb.name");
			LogUtil.info("Start job [" + jobName + "] at " + DateUtil.format(context.getFireTime()));
			Executor.run(dataMap.getString("wb.script"), params, values);
			LogUtil.info(
					"Finish job [" + jobName + "] in " + DateUtil.format(System.currentTimeMillis() - start));
		} catch (Throwable e) {
			LogUtil.except(e);
			// throw new JobExecutionException("Execute job [" + jobName + "] failed.", e);
		} finally {
			if (notConcurrent)
				runningJobs.remove(jobId);
			if (dataMap.getBoolean("wb.autoRemoved")) {
				JobUtil.removeJob(jobId);
			}
		}
	}
}