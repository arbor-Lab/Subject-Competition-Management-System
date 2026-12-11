package com.example.subject_competition_management_system.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.lang.NonNull;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Redis 缓存配置：仅当 {@code spring.cache.type=redis} 时生效。
 *
 * <p>三个关键点：</p>
 * <ol>
 *   <li>值序列化使用 {@link CacheSerialization#cacheObjectMapper()}（JSON + JavaTime + PageImpl 支持），
 *       不用 JDK 序列化，也不依赖默认 ObjectMapper；</li>
 *   <li>按缓存名分别设置 TTL，并在 TTL 上叠加 ±20% 随机抖动，避免同批 key 同时失效；</li>
 *   <li>开启 {@code enableStatistics()}，命中/未命中可通过 {@code RedisCache#getStatistics()} 验证。</li>
 * </ol>
 */
@Configuration
@EnableCaching
@ConditionalOnProperty(name = "spring.cache.type", havingValue = "redis")
public class RedisConfig {

    public static final String KEY_PREFIX = "scms::";

    public static final String CACHE_COMPETITIONS = "competitions";
    public static final String CACHE_ACTIVE_COMPETITIONS = "activeCompetitions";
    public static final String CACHE_ACTIVE_RECRUITMENTS = "activeRecruitments";
    public static final String CACHE_EXPERT_TAGS = "expertTags";
    public static final String CACHE_REC_TEAMMATES = "recTeammates";
    public static final String CACHE_REC_ADVISORS = "recAdvisors";
    public static final String CACHE_REC_COMPETITIONS = "recCompetitions";

    /** 各缓存的基础 TTL；实际写入时叠加 ±20% 抖动。 */
    static final Map<String, Duration> BASE_TTL = Map.of(
            CACHE_COMPETITIONS, Duration.ofMinutes(5),
            CACHE_ACTIVE_COMPETITIONS, Duration.ofMinutes(10),
            CACHE_ACTIVE_RECRUITMENTS, Duration.ofMinutes(5),
            CACHE_EXPERT_TAGS, Duration.ofMinutes(60),
            CACHE_REC_TEAMMATES, Duration.ofMinutes(5),
            CACHE_REC_ADVISORS, Duration.ofMinutes(10),
            CACHE_REC_COMPETITIONS, Duration.ofMinutes(15)
    );

    @Bean
    public RedisCacheManager cacheManager(@NonNull RedisConnectionFactory connectionFactory) {
        ObjectMapper objectMapper = CacheSerialization.cacheObjectMapper();
        RedisSerializer<Object> valueSerializer = new GenericJackson2JsonRedisSerializer(objectMapper);

        RedisCacheConfiguration template = RedisCacheConfiguration.defaultCacheConfig()
                .computePrefixWith(cacheName -> KEY_PREFIX + cacheName + "::")
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(valueSerializer))
                .disableCachingNullValues()
                .entryTtl((key, value) -> CacheSerialization.jitter(Duration.ofMinutes(10), 0.2));

        Map<String, RedisCacheConfiguration> configs = new HashMap<>();
        BASE_TTL.forEach((cacheName, ttl) -> configs.put(cacheName,
                template.entryTtl((key, value) -> CacheSerialization.jitter(ttl, 0.2))));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(template)
                .withInitialCacheConfigurations(configs)
                .transactionAware()
                .enableStatistics()
                .build();
    }
}
