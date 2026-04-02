package es.backend.utils;

import org.slf4j.Logger;
import org.slf4j.MDC;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Utility class for structured logging with consistent key-value pairs
 * 
 * Usage example:
 * <pre>
 * StructuredLogger.builder(log)
 *     .event("user_login")
 *     .userId("12345")
 *     .add("ip", "192.168.1.1")
 *     .add("status", "success")
 *     .info("User logged in successfully");
 * </pre>
 */
public class StructuredLogger {
    
    private final Logger logger;
    private final Map<String, String> context;
    
    private StructuredLogger(Logger logger) {
        this.logger = logger;
        this.context = new HashMap<>();
    }
    
    public static StructuredLogger builder(Logger logger) {
        return new StructuredLogger(logger);
    }
    
    // Common fields
    
    public StructuredLogger event(String event) {
        context.put("event", event);
        return this;
    }
    
    public StructuredLogger userId(String userId) {
        context.put("user_id", userId);
        return this;
    }
    
    public StructuredLogger userId(Long userId) {
        if (userId != null) {
            context.put("user_id", userId.toString());
        }
        return this;
    }
    
    public StructuredLogger requestId(String requestId) {
        context.put("request_id", requestId);
        return this;
    }
    
    public StructuredLogger transactionId(String transactionId) {
        context.put("transaction_id", transactionId);
        return this;
    }
    
    public StructuredLogger duration(long durationMs) {
        context.put("duration_ms", String.valueOf(durationMs));
        return this;
    }
    
    public StructuredLogger httpMethod(String method) {
        context.put("http_method", method);
        return this;
    }
    
    public StructuredLogger httpStatus(int status) {
        context.put("http_status", String.valueOf(status));
        return this;
    }
    
    public StructuredLogger endpoint(String endpoint) {
        context.put("endpoint", endpoint);
        return this;
    }
    
    public StructuredLogger ipAddress(String ip) {
        context.put("ip_address", ip);
        return this;
    }
    
    public StructuredLogger errorCode(String errorCode) {
        context.put("error_code", errorCode);
        return this;
    }
    
    public StructuredLogger amount(Double amount) {
        if (amount != null) {
            context.put("amount", String.format("%.2f", amount));
        }
        return this;
    }
    
    public StructuredLogger licensePlate(String licensePlate) {
        context.put("license_plate", licensePlate);
        return this;
    }
    
    public StructuredLogger parkingZoneId(Long zoneId) {
        if (zoneId != null) {
            context.put("parking_zone_id", zoneId.toString());
        }
        return this;
    }
    
    // Generic key-value
    
    public StructuredLogger add(String key, String value) {
        if (value != null) {
            context.put(key, value);
        }
        return this;
    }
    
    public StructuredLogger add(String key, Number value) {
        if (value != null) {
            context.put(key, value.toString());
        }
        return this;
    }
    
    public StructuredLogger add(String key, Boolean value) {
        if (value != null) {
            context.put(key, value.toString());
        }
        return this;
    }
    
    // Logging methods
    
    public void debug(String message) {
        logWithContext(() -> logger.debug(message));
    }
    
    public void info(String message) {
        logWithContext(() -> logger.info(message));
    }
    
    public void warn(String message) {
        logWithContext(() -> logger.warn(message));
    }
    
    public void warn(String message, Throwable throwable) {
        logWithContext(() -> logger.warn(message, throwable));
    }
    
    public void error(String message) {
        logWithContext(() -> logger.error(message));
    }
    
    public void error(String message, Throwable throwable) {
        logWithContext(() -> logger.error(message, throwable));
    }
    
    private void logWithContext(Runnable logAction) {
        try {
            context.forEach(MDC::put);
            
            logAction.run();
        } finally {
            context.keySet().forEach(MDC::remove);
        }
    }
    
    // Utility methods
    
    public static String generateRequestId() {
        return UUID.randomUUID().toString();
    }
}
