package com.carmart.config;

import com.carmart.listing.ListingQueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;

import java.time.Duration;

@Configuration
public class CacheConfig implements CachingConfigurer {
    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);

    @Bean
    RedisCacheManagerBuilderCustomizer cacheTtls() {
        var base = RedisCacheConfiguration.defaultCacheConfig().prefixCacheNameWith("carmart:cache:");
        return b -> b
                .withCacheConfiguration(ListingQueryService.DETAIL_CACHE, base.entryTtl(Duration.ofMinutes(10)))
                .withCacheConfiguration(ListingQueryService.SIMILAR_CACHE, base.entryTtl(Duration.ofMinutes(5)));
    }

    /** A Redis outage degrades to uncached reads instead of failing requests. */
    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            public void handleCacheGetError(RuntimeException e, Cache c, Object k) { log.warn("Cache get failed: {}", e.getMessage()); }
            public void handleCachePutError(RuntimeException e, Cache c, Object k, Object v) { log.warn("Cache put failed: {}", e.getMessage()); }
            public void handleCacheEvictError(RuntimeException e, Cache c, Object k) { log.warn("Cache evict failed: {}", e.getMessage()); }
            public void handleCacheClearError(RuntimeException e, Cache c) { log.warn("Cache clear failed: {}", e.getMessage()); }
        };
    }
}
