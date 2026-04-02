package es.backend.telemetry;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

@Component
public class TelemetryStartupTest {

    private final Tracer tracer;

    public TelemetryStartupTest(Tracer tracer) {
        this.tracer = tracer;
    }

    @PostConstruct
    public void createStartupSpan() {
        System.out.println("🎯 Creating test span at startup...");
        Span span = tracer.spanBuilder("Startup.TestSpan").startSpan();
        span.addEvent("Test span event: backend started successfully.");
        span.end();
        System.out.println("✅ Test span created and sent.");
    }
}
