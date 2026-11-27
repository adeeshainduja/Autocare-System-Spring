package com.autocare.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.web.config.EnableSpringDataWebSupport;

/**
 * JPA Configuration.
 * Enables JPA auditing, repository scanning, and stable page serialization.
 */
@Configuration
@EnableJpaAuditing
@EnableJpaRepositories(basePackages = "com.autocare")
@EnableSpringDataWebSupport(pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO)
public class JpaConfig {
}
