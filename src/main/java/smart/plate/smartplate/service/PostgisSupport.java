package smart.plate.smartplate.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Indique si l'extension PostGIS est installée dans la base (vérifié au premier usage, après les migrations). */
@Component
@RequiredArgsConstructor
@Slf4j
public class PostgisSupport {

    private final JdbcTemplate jdbc;
    private volatile Boolean available;

    public boolean isAvailable() {
        Boolean cached = available;
        if (cached == null) {
            cached = Boolean.TRUE.equals(jdbc.queryForObject(
                    "SELECT EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'postgis')", Boolean.class));
            available = cached;
            log.info("PostGIS {} : recherches par rayon {}", cached ? "détecté" : "absent",
                    cached ? "via ST_DWithin" : "via la formule de Haversine");
        }
        return cached;
    }
}
