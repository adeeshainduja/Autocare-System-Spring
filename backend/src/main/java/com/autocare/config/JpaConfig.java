package com.autocare.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * JPA Configuration.
 * Enables JPA auditing and scans repositories across modular packages.
 */
@Configuration
@EnableJpaAuditing
@EnableJpaRepositories(basePackages = "com.autocare")
public class JpaConfig {
}
