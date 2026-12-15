package com.wb.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.util.Date;
import java.util.Properties;

import org.quartz.CronScheduleBuilder;
import org.quartz.Job;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.ScheduleBuilder;
import org.quartz.Scheduler;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.quartz.TriggerKey;
import org.quartz.impl.StdSchedulerFactory;

import com.wb.common.Config;
import com.wb.job.ScriptJob;
import com.wb.tool.DataSource;

/**
 * Job utilities.
 */
public class JobUtil {
	/**
	 * The job scheduler.
	 */
	private static Scheduler scheduler;
	/**
	 * Default group name.
	 */
	private static final String groupName = "Wb";

	/**
	 * Reload all valid job from the database table into the schedule engine.
	 * see {@link #reloadJobs(String[], Connection)}
	 */
	public static void reloadAllJob() throws Exception {
		reloadJobs(null, null);
	}

	/**
	 * Reload the specified job from the database table into the schedule engine.
	 * see {@link #reloadJobs(String[], Connection)}
	 */
	public static void reloadJob(String id, Connection conn) throws Exception {
		reloadJobs(new String[] { id }, conn);
	}

	/**
	 * Reload the specified job from the database table into the schedule engine.
	 * see {@link #reloadJobs(String[], Connection)}
	 */
	public static void reloadJob(String id) throws Exception {
		reloadJob(id, null);
	}

	/**
	 * Reload the specified jobs from the database table into the schedule engine.
	 * @param idList The job id list. null means load all valid job.
	 * see {@link #reloadJobs(String[], Connection)}
	 */
	public static void reloadJobs(String[] idList) throws Exception {
		reloadJobs(idList, null);
	}

	/**
	 * Reload the specified jobs from the database table into the schedule engine.
	 * @param idList The job id list. null means load all valid job.
	 * @param conn The database connection, null indicates obtaining a new connection, 
	 * which will be automatically closed.
	 */
	public static void reloadJobs(String[] idList, Connection conn) throws Exception {
		if (scheduler == null || idList != null && idList.length == 0)
			return;
		boolean hasConn = conn != null;
		String sql;
		PreparedStatement st = null;
		ResultSet rs = null;
		ResultSetMetaData meta;
		int i, j, types[];

		if (!hasConn)
			conn = DataSource.getConnection();
		try {
			sql = "select * from wb_job where status=1";
			if (idList != null) {
				sql += " and sid in (?" + StringUtil.repeat(",?", idList.length - 1) + ")";
			}
			st = conn.prepareStatement(sql);
			if (idList != null) {
				j = idList.length;
				for (i = 0; i < j; i++) {
					st.setString(i + 1, idList[i]);
				}
			}
			rs = st.executeQuery();
			meta = rs.getMetaData();
			j = meta.getColumnCount();
			types = new int[j];
			for (i = 0; i < j; i++)
				types[i] = meta.getColumnType(i + 1);
			while (rs.next()) {
				createJob(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getInt(4), rs.getTimestamp(5),
						rs.getInt(6), rs.getInt(7), rs.getInt(8), rs.getString(9), rs.getInt(10) == 1,
						rs.getInt(11) == 1, rs.getTimestamp(12), rs.getTimestamp(13),
						(String) DbUtil.getObject(rs, 15, types[14]));
			}
		} finally {
			SysUtil.close(rs);
			SysUtil.close(st);
			if (!hasConn)
				SysUtil.close(conn);
		}
	}

	/**
	 * Create a new specified job. If there is a job with the same id, the job will be deleted and create
	 * a new one.
	 * @param jobId Job id.
	 * @param jobName Job name.
	 * @param intervalType The Running interval,  0:sec, 1:min: 2:hour, 3:day, 4:week, 5:month, 6:year, 7:cron. 
	 * @param intervalValue Number of interval
	 * @param triggerTime Trigger time at the specified interval.
	 * @param triggerWeekday Trigger week day, 1-7(sun-sat).
	 * @param triggerDay Trigger day in a month, the negative values means reverse.
	 * @param triggerMonth Trigger month in a month, 1-12.
	 * @param cron The cron express.
	 * @param concurrent Whether concurrent job is allowed.
	 * @param autoRemoved Whether auto removed this job when finished.
	 * @param beginDate Job begin date. null means start now.
	 * @param endDate Job end date. null means forever.
	 * @param jobClassName Job class name.
	 * @param serverScript The server Javascript to execute when job is running.  If this text starts with $,
	 * it represents a Java job class name.
	 */
	@SuppressWarnings("unchecked")
	public static void createJob(String jobId, String jobName, int intervalType, int intervalValue,
			Date triggerTime, int triggerWeekday, int triggerDay, int triggerMonth, String cron,
			boolean concurrent, boolean autoRemoved, Date beginDate, Date endDate, String serverScript)
			throws Exception {
		if (scheduler == null)
			return;
		JobBuilder jobBuilder;
		JobDetail job;
		TriggerBuilder<Trigger> triggerBuilder;
		Trigger trigger;
		ScheduleBuilder<?> scheduleBuilder = null;
		boolean isJavaClass = serverScript.startsWith("$");
		String triggerDayExp, triggerMonthExp, triggerTimeStr;
		JobKey jobKey;

		jobKey = new JobKey(jobId, groupName);
		if (scheduler.checkExists(jobKey))
			scheduler.deleteJob(jobKey);
		jobBuilder = JobBuilder
				.newJob(isJavaClass ? (Class<? extends Job>) Class.forName(serverScript.substring(1))
						: ScriptJob.class);
		jobBuilder.withIdentity(jobKey);
		jobBuilder.usingJobData("wb.id", jobId);
		jobBuilder.usingJobData("wb.name", jobName);
		if (!isJavaClass)
			jobBuilder.usingJobData("wb.script", serverScript);
		jobBuilder.usingJobData("wb.concurrent", concurrent);
		jobBuilder.usingJobData("wb.autoRemoved", autoRemoved);
		job = jobBuilder.build();
		triggerBuilder = TriggerBuilder.newTrigger();
		if (beginDate == null)
			triggerBuilder.startNow();
		else
			triggerBuilder.startAt(beginDate);
		if (endDate != null)
			triggerBuilder.endAt(endDate);
		triggerTimeStr = triggerTime == null ? null : DateUtil.format(triggerTime, "s m H");
		switch (intervalType) {
		case 0:
			scheduleBuilder = createSimpleSchedule(intervalValue * 1000);
			break;
		case 1:
			scheduleBuilder = createSimpleSchedule(intervalValue * 60000);
			break;
		case 2:
			scheduleBuilder = createSimpleSchedule(intervalValue * 3600000);
			break;
		case 3:
			//day
			scheduleBuilder = CronScheduleBuilder.cronSchedule(triggerTimeStr + " ? * *");
			break;
		case 4:
			//week
			scheduleBuilder = CronScheduleBuilder.cronSchedule(triggerTimeStr + " ? * " + triggerWeekday);
			break;
		case 5:
		case 6:
			//5 month, 6 year
			if (triggerDay < 0) {
				if (triggerDay == -1)
					triggerDayExp = "L";
				else
					triggerDayExp = "L" + (triggerDay + 1);
			} else {
				triggerDayExp = Integer.toString(triggerDay);
			}
			if (intervalType == 6)
				triggerMonthExp = Integer.toString(triggerMonth);
			else
				triggerMonthExp = "*";
			scheduleBuilder = CronScheduleBuilder
					.cronSchedule(triggerTimeStr + " " + triggerDayExp + " " + triggerMonthExp + " ?");
			break;
		case 7:
			scheduleBuilder = CronScheduleBuilder.cronSchedule(cron);
			break;
		}
		triggerBuilder.withIdentity(jobId, groupName);
		trigger = triggerBuilder.withSchedule(scheduleBuilder).build();
		scheduler.scheduleJob(job, trigger);
	}

	/**
	 * Create a simple schedule with the specified interval.
	 * @param millicSec Interval in millisecond.
	 * @return The schedule builder.
	 */
	private static ScheduleBuilder<?> createSimpleSchedule(int millicSec) {
		return SimpleScheduleBuilder.simpleSchedule().withIntervalInMilliseconds(millicSec).repeatForever();
	}

	/**
	 * Start up the scheduler engine.
	 */
	public static void startEngine() throws Exception {
		if (scheduler != null)
			return;
		int threadCount = Config.getInt("sys.task.threadCount");

		StdSchedulerFactory factory = new StdSchedulerFactory();
		if (threadCount != -1) {
			Properties props = new Properties();
			props.put("org.quartz.threadPool.threadCount", Integer.toString(threadCount));
			factory.initialize(props);
		}
		scheduler = factory.getScheduler();
		scheduler.start();
		reloadAllJob();
	}

	/**
	 * Start up the scheduler engine without throw exception.
	 */
	public static void startEngineSilent() {
		try {
			startEngine();
		} catch (Throwable e) {
			LogUtil.except(e);
		}
	}

	/**
	 * Shutdown the scheduler engine.
	 */
	public static void shutdownEngine() throws Exception {
		if (scheduler != null && !scheduler.isShutdown()) {
			try {
				scheduler.shutdown(false);
			} finally {
				scheduler = null;
			}
		}
	}

	/**
	 * Stop and remove the specified job in the database.
	 * @param jobId Job id.
	 */
	public static void removeJob(String jobId) {
		Connection conn = null;
		PreparedStatement st = null;
		JobKey jobKey;

		try {
			conn = DataSource.getConnection();
			if (scheduler != null) {
				jobKey = new JobKey(jobId, groupName);
				if (scheduler.checkExists(jobKey))
					scheduler.deleteJob(jobKey);
			}
			st = conn.prepareStatement("delete from wb_job where sid=?");
			st.setString(1, jobId);
			st.executeUpdate();
		} catch (Throwable e) {
			throw new RuntimeException(e);
		} finally {
			SysUtil.close(st);
			SysUtil.close(conn);
		}
	}

	/**
	 * Stop the specified job.
	 * @param jobId Job id.
	 */
	public static void stopJob(String jobId) throws Exception {
		if (scheduler != null) {
			JobKey jobKey = new JobKey(jobId, groupName);
			if (scheduler.checkExists(jobKey))
				scheduler.deleteJob(jobKey);
		}
	}

	/**
	 * Find the trigger snap-shot associated with the specified job id.
	 * @param jobId Job id.
	 * @return The trigger. Returns null if not found.
	 */
	public static Trigger findTrigger(String jobId) throws Exception {
		if (scheduler == null)
			return null;
		return scheduler.getTrigger(new TriggerKey(jobId, groupName));
	}

	/**
	 * Determine whether the scheduler engine is startup.
	 * @return true is startup, false otherwise.
	 */
	public static boolean isStartup() {
		return scheduler != null;
	}
}