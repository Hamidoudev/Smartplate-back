package smart.plate.smartplate.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Active les tâches planifiées : simulateur GPS et purge des positions anciennes. */
@Configuration
@EnableScheduling
public class SchedulingConfig {}
