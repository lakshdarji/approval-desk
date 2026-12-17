package io.github.lakshdarji.approvals.config;

import io.github.lakshdarji.approvals.dashboard.Dashboard;
import io.github.lakshdarji.approvals.dashboard.DashboardService;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.LoggingCacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

@Configuration
@EnableCaching
class CacheConfig implements CachingConfigurer {

    @Bean
    RedisCacheManagerBuilderCustomizer dashboardCache(@Value("${app.cache.dashboard-lifetime}") Duration lifetime) {
        var config = RedisCacheConfiguration.defaultCacheConfig().entryTtl(lifetime)
                .serializeValuesWith(SerializationPair.fromSerializer(new JacksonJsonRedisSerializer<>(Dashboard.class)));
        return builder -> builder.withCacheConfiguration(DashboardService.CACHE, config);
    }

    /** If Redis is down, log it and read from the database instead of failing the request. */
    @Override
    public CacheErrorHandler errorHandler() { return new LoggingCacheErrorHandler(); }
}
