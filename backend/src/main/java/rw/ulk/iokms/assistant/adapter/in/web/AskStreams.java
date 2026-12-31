package rw.ulk.iokms.assistant.adapter.in.web;

import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;

/**
 * The threads that stream answers. A local model on a CPU can take a minute per answer, so each
 * answer gets a cheap virtual thread instead of holding a request thread. Spring owns the executor,
 * so answers still running at shutdown get a moment to finish.
 */
@Configuration(proxyBeanMethods = false)
class AskStreams {

  static final String NAME = "askStreamExecutor";
  static final Duration FINISH_AT_SHUTDOWN = Duration.ofSeconds(10);

  @Bean(name = NAME)
  TaskExecutor askStreamExecutor() {
    SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("ask-");
    executor.setVirtualThreads(true);
    executor.setTaskTerminationTimeout(FINISH_AT_SHUTDOWN.toMillis());
    return executor;
  }
}
