package es.backend.configs;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

/**
 * Servlet filter that adds request context to MDC (Mapped Diagnostic Context)
 * for structured logging. This ensures every log in the request lifecycle
 * includes the request ID, HTTP method, endpoint, and client IP.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter implements Filter {
    
    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);
    
    // MDC keys
    public static final String REQUEST_ID = "request_id";
    public static final String HTTP_METHOD = "http_method";
    public static final String ENDPOINT = "endpoint";
    public static final String IP_ADDRESS = "ip_address";
    public static final String HTTP_STATUS = "http_status";
    public static final String DURATION_MS = "duration_ms";
    
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        
        // Generate unique request ID
        String requestId = UUID.randomUUID().toString();
        
        // Extract client IP (handles proxies)
        String clientIp = getClientIp(httpRequest);
        
        // Add context to MDC
        MDC.put(REQUEST_ID, requestId);
        MDC.put(HTTP_METHOD, httpRequest.getMethod());
        MDC.put(ENDPOINT, httpRequest.getRequestURI());
        MDC.put(IP_ADDRESS, clientIp);
        
        long startTime = System.currentTimeMillis();
        
        try {
            log.info("Incoming request");
            
            // Process the request
            chain.doFilter(request, response);
            
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            
            // Add response metadata
            MDC.put(HTTP_STATUS, String.valueOf(httpResponse.getStatus()));
            MDC.put(DURATION_MS, String.valueOf(duration));
            
            log.info("Request completed");
            
            // Clear MDC to prevent memory leaks
            MDC.clear();
        }
    }
    
    /**
     * Extract client IP address, handling X-Forwarded-For header for proxied requests
     */
    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            // Take the first IP in the chain
            return xForwardedFor.split(",")[0].trim();
        }
        
        String xRealIp = request.getHeader("X-Real-IP");
        if (xRealIp != null && !xRealIp.isEmpty()) {
            return xRealIp;
        }
        
        return request.getRemoteAddr();
    }
}
