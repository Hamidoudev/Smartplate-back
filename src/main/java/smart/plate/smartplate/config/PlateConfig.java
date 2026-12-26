package smart.plate.smartplate.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import smart.plate.smartplate.util.QrTokenCodec;

@Configuration
public class PlateConfig {

    @Bean
    QrTokenCodec qrTokenCodec(@Value("${smartplate.qr.secret}") String secret) {
        return new QrTokenCodec(secret);
    }
}
