package es.backend.configs;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "opentelemetry")
@Data
public class OpenTelemetryProperties {
    private String serviceName = "vpms-backend";
    private String otlpEndpoint = "http://otel-collector:4317";
    private boolean metricsEnabled = true;
    private boolean tracesEnabled = true;
    private boolean logsEnabled = true;
}
