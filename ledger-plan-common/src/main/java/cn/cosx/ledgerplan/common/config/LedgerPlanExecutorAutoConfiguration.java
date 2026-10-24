package cn.cosx.ledgerplan.common.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 通用业务线程池，供各模块并行执行 IO 任务使用。
 */
@AutoConfiguration
public class LedgerPlanExecutorAutoConfiguration {

    @Bean(name = "ledgerPlanTaskExecutor")
    @ConditionalOnMissingBean(name = "ledgerPlanTaskExecutor")
    public ThreadPoolTaskExecutor ledgerPlanTaskExecutor() {
        int cpuCores = Runtime.getRuntime().availableProcessors();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(cpuCores);
        executor.setMaxPoolSize(cpuCores * 2);
        executor.setQueueCapacity(100);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("ledger-plan-task-");
        // 队列满时快速失败，由调用方转成「系统繁忙」，避免回落到 Tomcat 线程。
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor;
    }
}
