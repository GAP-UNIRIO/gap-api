package com.gap.api.Config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Relógio da aplicação no fuso da instituição; injetável para facilitar os testes. */
@Configuration
public class ClockConfig {

    static final ZoneId INSTITUTION_ZONE = ZoneId.of("America/Sao_Paulo");

    @Bean
    Clock clock() {
        return Clock.system(INSTITUTION_ZONE);
    }
}
