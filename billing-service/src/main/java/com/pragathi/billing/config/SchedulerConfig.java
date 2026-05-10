package com.pragathi.billing.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * Enables Spring's @Scheduled support for the billing service and configures
 * a dedicated thread pool so scheduled tasks never block the main request threads.
 *
 * Cron expressions are externalised in application.yml under:
 *   app.scheduler.overdue-check-cron   (default: daily at 06:00 UTC)
 */
@Configuration
@EnableScheduling
@EnableAsync
public class SchedulerConfig {

    /**
     * Dedicated scheduler thread pool.
     *
     * poolSize = 2  →  supports running two scheduled tasks concurrently
     *                  (overdue check + any future jobs) without contention.
     * waitForTasksToCompleteOnShutdown = true  →  ensures in-flight jobs
     *                  finish cleanly before the pod terminates (important
     *                  for Kubernetes rolling updates).
     */
    @Bean
    public TaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("billing-scheduler-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(30);
        scheduler.setErrorHandler(throwable ->
                org.slf4j.LoggerFactory.getLogger(SchedulerConfig.class)
                        .error("Unhandled error in scheduled task", throwable));
        scheduler.initialize();
        return scheduler;
    }
}
