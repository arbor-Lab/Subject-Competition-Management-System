package com.example.subject_competition_management_system.cache;

import com.example.subject_competition_management_system.config.CacheSerialization;
import com.example.subject_competition_management_system.dto.competition.CompetitionResponse;
import com.example.subject_competition_management_system.dto.recommendation.TeammateRecommendationResponse;
import com.example.subject_competition_management_system.dto.admin.UserResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 不依赖 Redis 服务的序列化契约测试：证明缓存值可以 JSON 往返，
 * 尤其是 {@link LocalDateTime} 与 Spring Data {@link PageImpl}。
 */
class CacheSerializationTest {

    private final RedisSerializer<Object> serializer =
            new GenericJackson2JsonRedisSerializer(CacheSerialization.cacheObjectMapper());

    @Test
    void competitionResponseKeepsLocalDateTime() {
        CompetitionResponse response = new CompetitionResponse();
        response.setId(7L);
        response.setTitle("蓝桥杯");
        response.setLevel("national");
        response.setRegEndTime(LocalDateTime.of(2026, 12, 31, 23, 59, 30));
        response.setCreateTime(LocalDateTime.of(2026, 1, 2, 3, 4, 5));

        Object restored = serializer.deserialize(serializer.serialize(response));

        assertTrue(restored instanceof CompetitionResponse);
        CompetitionResponse copy = (CompetitionResponse) restored;
        assertEquals("蓝桥杯", copy.getTitle());
        assertEquals(response.getRegEndTime(), copy.getRegEndTime());
        assertEquals(response.getCreateTime(), copy.getCreateTime());
    }

    @Test
    void pageOfCompetitionResponsesRoundTrips() {
        List<CompetitionResponse> content = new ArrayList<>();
        for (long i = 1; i <= 3; i++) {
            CompetitionResponse item = new CompetitionResponse();
            item.setId(i);
            item.setTitle("竞赛" + i);
            item.setRegEndTime(LocalDateTime.of(2026, 6, 1, 12, 0));
            content.add(item);
        }
        Page<CompetitionResponse> page = new PageImpl<>(content, PageRequest.of(1, 3), 11);

        Page<?> restored = (Page<?>) serializer.deserialize(serializer.serialize(page));

        assertNotNull(restored);
        assertEquals(3, restored.getContent().size());
        assertEquals(11, restored.getTotalElements());
        assertEquals(1, restored.getNumber());
        assertEquals(3, restored.getSize());
        assertTrue(restored.getContent().get(0) instanceof CompetitionResponse);
        assertEquals(LocalDateTime.of(2026, 6, 1, 12, 0),
                ((CompetitionResponse) restored.getContent().get(0)).getRegEndTime());
    }

    @Test
    void teammateRecommendationListRoundTrips() {
        UserResponse user = new UserResponse();
        user.setUid("2024000001");
        user.setRealName("张三");
        user.setRoles(Set.of("ROLE_STUDENT"));
        TeammateRecommendationResponse item =
                new TeammateRecommendationResponse(user, 88.5, List.of("具备核心技能: 算法"));

        Object restored = serializer.deserialize(serializer.serialize(new ArrayList<>(List.of(item))));

        assertTrue(restored instanceof List<?>);
        List<?> list = (List<?>) restored;
        assertEquals(1, list.size());
        TeammateRecommendationResponse copy = (TeammateRecommendationResponse) list.get(0);
        assertEquals(88.5, copy.getMatchScore(), 1e-9);
        assertEquals("张三", copy.getUser().getRealName());
    }

    @Test
    void emptyArrayListRoundTrips() {
        // 缓存方法里的空结果必须是可变实现：Collections.emptyList() 是 final 类，反序列化会丢类型。
        Object restored = serializer.deserialize(serializer.serialize(new ArrayList<>()));

        assertTrue(restored instanceof List<?>);
        assertTrue(((List<?>) restored).isEmpty());
    }

    @Test
    void ttlJitterStaysWithinBand() {
        var base = java.time.Duration.ofMinutes(5);
        for (int i = 0; i < 50; i++) {
            var ttl = CacheSerialization.jitter(base, 0.2);
            assertTrue(ttl.toMillis() >= base.toMillis() * 0.79 && ttl.toMillis() <= base.toMillis() * 1.21,
                    "抖动应落在 ±20% 区间，实际 " + ttl);
        }
    }
}
