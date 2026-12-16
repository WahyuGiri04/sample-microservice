package com.pulsetix.analytics.service;

import com.pulsetix.analytics.dto.DailyRevenueTrend;
import com.pulsetix.analytics.dto.LiveSalesWindow;
import com.pulsetix.analytics.dto.TopEventReport;
import com.pulsetix.analytics.repository.AnalyticsSqlRepository;
import com.pulsetix.analytics.streams.SalesVelocityTopology;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AnalyticsQueryService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final AnalyticsSqlRepository sqlRepository;

    public LiveSalesWindow getLiveMetrics(UUID eventId) {
        String key = SalesVelocityTopology.LIVE_SALES_REDIS_PREFIX + eventId;
        String raw = redisTemplate.opsForValue().get(key);
        if (raw == null) {
            return LiveSalesWindow.empty(eventId.toString());
        }
        return objectMapper.readValue(raw, LiveSalesWindow.class);
    }

    public List<TopEventReport> getTopEvents(int limitPerCategory) {
        int safeLimit = Math.max(1, Math.min(50, limitPerCategory));
        return sqlRepository.findTopEventsByCategory(safeLimit);
    }

    public List<DailyRevenueTrend> getDailyRevenueTrend(int days) {
        int safeDays = Math.max(1, Math.min(365, days));
        return sqlRepository.findDailyRevenueTrend(safeDays);
    }
}
