package es.backend.configs;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "flagsmith")
@Data
public class FlagsmithConfig {
    private String apiKey;
    private String baseUrl = "https://api.flagsmith.com/api/v1";
    private int timeout = 5000;
    private int retries = 3;
    private boolean enableAnalytics = true;
}