package smart.plate.smartplate;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Disabled("Démarre tout le contexte Spring : nécessite PostgreSQL (docker compose up -d db). À réactiver au besoin.")
class SmartplateApplicationTests {

    @Test
    void contextLoads() {
    }
}
