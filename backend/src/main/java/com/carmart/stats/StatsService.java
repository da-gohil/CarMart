package com.carmart.stats;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Inventory and sales stats as plain aggregate SQL. */
@Service
public class StatsService {

    public record Count(String label, long count) {}
    public record SalesTotals(long count, long revenue, BigDecimal commission, Double avgDaysToSell) {}
    public record AgentStats(String agentName, long sales, long revenue, BigDecimal commission) {}
    public record Stats(Map<String, Long> listingsByStatus, List<Count> topMakes, List<Count> bodyTypes,
                        SalesTotals sales, List<AgentStats> agents, Map<String, Long> inquiriesByStatus) {}

    private final JdbcTemplate jdbc;

    public StatsService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Stats stats() {
        var sales = jdbc.queryForObject("""
                SELECT count(*), coalesce(sum(s.sale_price), 0), coalesce(sum(s.commission_amount), 0),
                       avg(extract(epoch FROM s.sold_at - l.published_at) / 86400)
                FROM sales s JOIN listings l ON l.id = s.listing_id""",
                (rs, n) -> new SalesTotals(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3),
                        rs.getObject(4) == null ? null : rs.getDouble(4)));
        var agents = jdbc.query("""
                SELECT u.full_name, count(*), sum(s.sale_price), sum(s.commission_amount)
                FROM sales s JOIN users u ON u.id = s.agent_id
                GROUP BY u.id, u.full_name ORDER BY 3 DESC""",
                (rs, n) -> new AgentStats(rs.getString(1), rs.getLong(2), rs.getLong(3), rs.getBigDecimal(4)));
        return new Stats(
                countMap("SELECT status, count(*) FROM listings GROUP BY status"),
                counts("SELECT make, count(*) FROM listings WHERE status IN ('PUBLISHED', 'RESERVED') GROUP BY make ORDER BY 2 DESC, 1 LIMIT 10"),
                counts("SELECT body_type, count(*) FROM listings WHERE status IN ('PUBLISHED', 'RESERVED') GROUP BY body_type ORDER BY 2 DESC, 1"),
                sales, agents,
                countMap("SELECT status, count(*) FROM inquiries GROUP BY status"));
    }

    private List<Count> counts(String sql) {
        return jdbc.query(sql, (rs, n) -> new Count(rs.getString(1), rs.getLong(2)));
    }

    private Map<String, Long> countMap(String sql) {
        var map = new LinkedHashMap<String, Long>();
        counts(sql).forEach(c -> map.put(c.label(), c.count()));
        return map;
    }
}
