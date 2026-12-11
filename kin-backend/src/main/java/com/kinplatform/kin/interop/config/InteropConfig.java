package com.kinplatform.kin.interop.config;

import ca.uhn.fhir.context.FhirContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Wiring del bounded context de interoperabilidad.
 *
 * <p>Habilita {@link InteropProperties} y expone un {@link FhirContext} R4
 * único y reutilizable (su creación es costosa).</p>
 */
@Configuration
@EnableConfigurationProperties({InteropProperties.class, IhceProperties.class})
@ConditionalOnProperty(prefix = "kin.interop", name = "enabled", havingValue = "true", matchIfMissing = true)
public class InteropConfig {

    /** Contexto FHIR R4 compartido por mappers, parser y validador. */
    @Bean
    public FhirContext fhirContext() {
        return FhirContext.forR4();
    }

    /**
     * Executor dedicado a las radicaciones asíncronas al IHCE.
     *
     * <p>Evita bloquear el hilo del {@code OutboxRelay} mientras se realizan las
     * llamadas HTTP y acota la concurrencia para no saturar el API Management.</p>
     */
    @Bean(name = "interopTaskExecutor")
    public TaskExecutor interopTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("interop-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        return executor;
    }
}
