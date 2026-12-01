package br.com.clinicaviene.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ProntuarioProperties.class)
public class ProntuarioConfig {}
