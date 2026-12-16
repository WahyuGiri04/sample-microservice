package com.pulsetix.analytics.repository;

import com.pulsetix.analytics.dto.DailyRevenueTrend;
import com.pulsetix.analytics.dto.TopEventReport;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class AnalyticsSqlRepository {

    private final JdbcTemplate jdbcTemplate;

    public List<TopEventReport> findTopEventsByCategory(int limitPerCategory) {
        String sql = """
                WITH event_sales AS (
                    SELECT
                        e.id AS event_id,
                        e.title,
                        e.category,
                        COALESCE(SUM(b.quantity), 0) AS tickets_sold,
                        COALESCE(SUM(b.total_amount), 0) AS total_revenue
                    FROM catalog.events e
                    LEFT JOIN booking.bookings b
                        ON b.event_id = e.id AND b.status = 'ISSUED'
                    GROUP BY e.id, e.title, e.category
                ),
                ranked_events AS (
                    SELECT
                        event_id,
                        title,
                        category,
                        tickets_sold,
                        total_revenue,
                        DENSE_RANK() OVER (PARTITION BY category ORDER BY total_revenue DESC, tickets_sold DESC) AS category_rank,
                        SUM(total_revenue) OVER (PARTITION BY category) AS category_total_revenue
                    FROM event_sales
                )
                SELECT
                    event_id,
                    title,
                    category,
                    tickets_sold,
                    total_revenue,
                    category_rank,
                    CASE
                        WHEN category_total_revenue > 0
                        THEN ROUND((total_revenue / category_total_revenue) * 100, 2)
                        ELSE 0.00
                    END AS category_revenue_share_percent
                FROM ranked_events
                WHERE category_rank <= ?
                ORDER BY category ASC, category_rank ASC, total_revenue DESC
                """;

        return jdbcTemplate.query(sql, (rs, rowNum) -> new TopEventReport(
                rs.getObject("event_id", UUID.class),
                rs.getString("title"),
                rs.getString("category"),
                rs.getLong("tickets_sold"),
                rs.getBigDecimal("total_revenue"),
                rs.getInt("category_rank"),
                rs.getBigDecimal("category_revenue_share_percent")
        ), limitPerCategory);
    }

    public List<DailyRevenueTrend> findDailyRevenueTrend(int days) {
        String sql = """
                WITH daily_sales AS (
                    SELECT
                        DATE_TRUNC('day', created_at)::date AS sales_day,
                        COUNT(*) AS total_orders,
                        SUM(quantity) AS tickets_sold,
                        SUM(total_amount) AS daily_revenue
                    FROM booking.bookings
                    WHERE status = 'ISSUED'
                      AND created_at >= NOW() - (? * INTERVAL '1 day')
                    GROUP BY DATE_TRUNC('day', created_at)::date
                ),
                windowed_sales AS (
                    SELECT
                        sales_day,
                        total_orders,
                        tickets_sold,
                        daily_revenue,
                        SUM(daily_revenue) OVER (
                            ORDER BY sales_day
                            ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW
                        ) AS cumulative_revenue,
                        LAG(daily_revenue) OVER (ORDER BY sales_day) AS previous_day_revenue
                    FROM daily_sales
                )
                SELECT
                    sales_day,
                    total_orders,
                    tickets_sold,
                    daily_revenue,
                    cumulative_revenue,
                    COALESCE(previous_day_revenue, 0.00) AS previous_day_revenue,
                    CASE
                        WHEN previous_day_revenue IS NOT NULL AND previous_day_revenue > 0
                        THEN ROUND(((daily_revenue - previous_day_revenue) / previous_day_revenue) * 100, 2)
                        ELSE 0.00
                    END AS dod_growth_percent
                FROM windowed_sales
                ORDER BY sales_day ASC
                """;

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Date date = rs.getDate("sales_day");
            BigDecimal prev = rs.getBigDecimal("previous_day_revenue");
            return new DailyRevenueTrend(
                    date.toLocalDate(),
                    rs.getLong("total_orders"),
                    rs.getLong("tickets_sold"),
                    rs.getBigDecimal("daily_revenue"),
                    rs.getBigDecimal("cumulative_revenue"),
                    prev,
                    rs.getBigDecimal("dod_growth_percent")
            );
        }, days);
    }
}
