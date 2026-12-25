package com.exodia.inventario.config;

import com.exodia.sesion.Sesion;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorProvider", dateTimeProviderRef = "fechaAuditoria")
public class JpaAuditConfig {

    @Bean
    public DateTimeProvider fechaAuditoria() {
        return () -> Optional.of(OffsetDateTime.now(ZoneOffset.UTC));
    }

    @Bean
    public AuditorAware<Long> auditorProvider() {
        return () -> Optional.of(Sesion.auditor());
    }
}
