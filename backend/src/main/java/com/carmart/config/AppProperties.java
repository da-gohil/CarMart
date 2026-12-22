package com.carmart.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties("app")
public record AppProperties(
        List<String> corsOrigins,
        String publicBaseUrl,
        String mailFrom,
        String staffNotifyEmail,
        boolean seed,
        Storage storage) {

    public record Storage(String endpoint, String bucket, String accessKey, String secretKey) {}
}
