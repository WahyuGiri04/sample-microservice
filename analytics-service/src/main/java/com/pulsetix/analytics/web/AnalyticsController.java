package com.pulsetix.analytics.web;

import com.pulsetix.analytics.dto.DailyRevenueTrend;
import com.pulsetix.analytics.dto.LiveSalesWindow;
import com.pulsetix.analytics.dto.TopEventReport;
import com.pulsetix.analytics.service.AnalyticsQueryService;
import com.pulsetix.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsQueryService analyticsQueryService;

    @GetMapping("/live/{eventId}")
    public ApiResponse<LiveSalesWindow> liveMetrics(@PathVariable UUID eventId) {
        return ApiResponse.ok(analyticsQueryService.getLiveMetrics(eventId));
    }

    @GetMapping("/reports/top-events")
    public ApiResponse<List<TopEventReport>> topEvents(@RequestParam(defaultValue = "5") int limit) {
        return ApiResponse.ok(analyticsQueryService.getTopEvents(limit));
    }

    @GetMapping("/reports/revenue-trend")
    public ApiResponse<List<DailyRevenueTrend>> revenueTrend(@RequestParam(defaultValue = "30") int days) {
        return ApiResponse.ok(analyticsQueryService.getDailyRevenueTrend(days));
    }
}
