package es.backend.configs;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.Meter;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.exporter.otlp.metrics.OtlpGrpcMetricExporter;
import io.opentelemetry.exporter.otlp.trace.OtlpGrpcSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.metrics.SdkMeterProvider;
import io.opentelemetry.sdk.metrics.export.PeriodicMetricReader;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import io.opentelemetry.semconv.ResourceAttributes;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenTelemetryConfig {

    private final OpenTelemetryProperties props;

    public OpenTelemetryConfig(OpenTelemetryProperties props) {
        this.props = props;
        System.out.println("OpenTelemetryConfig loaded with endpoint: " + props.getOtlpEndpoint());
    }

    @Bean
    public OpenTelemetry openTelemetry() {
        String endpoint = props.getOtlpEndpoint();

        Resource resource = Resource.getDefault()
                .merge(Resource.create(Attributes.of(
                        ResourceAttributes.SERVICE_NAME, props.getServiceName()
                )));

        // === Exporters ===
        OtlpGrpcSpanExporter spanExporter = OtlpGrpcSpanExporter.builder()
                .setEndpoint(endpoint)
                .setTimeout(java.time.Duration.ofSeconds(10))
                .build();

        OtlpGrpcMetricExporter metricExporter = OtlpGrpcMetricExporter.builder()
                .setEndpoint(endpoint)
                .setTimeout(java.time.Duration.ofSeconds(10))
                .build();

        // === Providers ===
        SdkTracerProvider tracerProvider = SdkTracerProvider.builder()
                .addSpanProcessor(BatchSpanProcessor.builder(spanExporter).build())
                .setResource(resource)
                .build();

        SdkMeterProvider meterProvider = SdkMeterProvider.builder()
                .registerMetricReader(PeriodicMetricReader.builder(metricExporter).build())
                .setResource(resource)
                .build();

        // === SDK ===
        OpenTelemetrySdk sdk = OpenTelemetrySdk.builder()
                .setTracerProvider(tracerProvider)
                .setMeterProvider(meterProvider)
                .build();

        io.opentelemetry.api.GlobalOpenTelemetry.resetForTest();
        io.opentelemetry.api.GlobalOpenTelemetry.set(sdk);
        System.out.println("Forced re-register of GlobalOpenTelemetry with SDK.");


        return sdk;
    }

    @Bean
    public Tracer tracer(OpenTelemetry openTelemetry) {
        Tracer tracer = openTelemetry.getTracer("es.backend");
        System.out.println("Using SDK tracer directly: " + tracer.getClass().getName());
        return tracer;
    }

    @Bean
    public Meter meter() {
        return GlobalOpenTelemetry.getMeter("es.backend");
    }

    @PostConstruct
    public void testSpanOnStartup() {
        Tracer t = GlobalOpenTelemetry.getTracer("startup-test");
        var span = t.spanBuilder("startup.test.span").startSpan();
        span.setAttribute("startup.test", true);
        span.end();
        System.out.println("Startup test span created!");
    }
}
