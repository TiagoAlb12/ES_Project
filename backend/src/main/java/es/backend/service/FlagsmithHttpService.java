package es.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.context.annotation.Primary;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Primary
public class FlagsmithHttpService implements FeatureFlagService {
    
    private static final Logger log = LoggerFactory.getLogger(FlagsmithHttpService.class);
    
    @Value("${flagsmith.api-key:ser.EsRdJ7Fct8KuCix8EGCxY3}")
    private String apiKey;
    
    @Value("${flagsmith.base-url:https://api.flagsmith.com/api/v1}")
    private String baseUrl;
    
    private final RestTemplate restTemplate;
    private Map<String, Boolean> featureCache = new ConcurrentHashMap<>();
    private Map<String, Map<String, Boolean>> userFeatureCache = new ConcurrentHashMap<>();
    private Map<String, Long> userCacheTimestamps = new ConcurrentHashMap<>();
    private Map<String, Integer> userErrorCounts = new ConcurrentHashMap<>();
    
    private long lastCacheUpdate = 0;
    private static final long CACHE_TTL = 30000; 
    private static final long USER_CACHE_TTL = 10000; 
    private static final int MAX_ERRORS = 3;
    private static final long CIRCUIT_BREAKER_TIMEOUT = 60000; 
    
    public FlagsmithHttpService() {
        this.restTemplate = createRestTemplate();
        initializeService();
    }
    
    private void initializeService() {
        log.info("🚀 Flagsmith HTTP Service initialized");
        
        if (apiKey == null || apiKey.contains("${") || apiKey.equals("not-set")) {
            apiKey = "ser.EsRdJ7Fct8KuCix8EGCxY3";
            log.warn("🔄 Using hardcoded API key due to configuration issue");
        }
        
        if (baseUrl == null || baseUrl.contains("${") || baseUrl.trim().isEmpty()) {
            baseUrl = "https://api.flagsmith.com/api/v1";
            log.warn("🔄 Using hardcoded base URL due to configuration issue");
        }
        
        log.info("✅ Final configuration:");
        log.info("   🔑 API Key: {}", maskApiKey(apiKey));
        log.info("   🌐 Base URL: {}", baseUrl);
        
        refreshCache();
    }
    
    private RestTemplate createRestTemplate() {
        RestTemplate template = new RestTemplate();
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(10000);
        template.setRequestFactory(factory);
        return template;
    }
    
    @Override
    public boolean isFeatureEnabled(String featureName) {
        log.info("🎯 Checking feature: {}", featureName);
        
        if (System.currentTimeMillis() - lastCacheUpdate > CACHE_TTL) {
            refreshCache();
        }
        
        boolean result = featureCache.getOrDefault(featureName, getDefaultFeatureState(featureName));
        log.info("✅ Feature '{}' = {}", featureName, result);
        return result;
    }
    
    @Override
    public boolean isFeatureEnabledForUser(String featureName, String userIdentifier) {
        log.info("🎯 Checking user feature: {} for user: {}", featureName, userIdentifier);
        
        if (!isValidEmail(userIdentifier)) {
            log.warn("⚠️ Invalid user identifier: {}, falling back to environment flag", userIdentifier);
            return isFeatureEnabled(featureName);
        }
        
        String circuitBreakerKey = userIdentifier + ":" + featureName;
        
        if (isCircuitOpen(circuitBreakerKey)) {
            log.warn("🚧 Circuit breaker open for {}, using fallback", circuitBreakerKey);
            return isFeatureEnabled(featureName);
        }
        
        Long lastUpdate = userCacheTimestamps.get(userIdentifier);
        if (lastUpdate != null && System.currentTimeMillis() - lastUpdate < USER_CACHE_TTL) {
            Map<String, Boolean> userFlags = userFeatureCache.get(userIdentifier);
            if (userFlags != null && userFlags.containsKey(featureName)) {
                boolean cachedResult = userFlags.get(featureName);
                log.info("✅ User feature '{}' for user '{}' = {} (cached)", featureName, userIdentifier, cachedResult);
                return cachedResult;
            }
        }
        
        boolean result = fetchUserFeatureWithRetry(featureName, userIdentifier, circuitBreakerKey);
        
        if (!isCircuitOpen(circuitBreakerKey)) {
            userFeatureCache.computeIfAbsent(userIdentifier, k -> new ConcurrentHashMap<>())
                           .put(featureName, result);
            userCacheTimestamps.put(userIdentifier, System.currentTimeMillis());
        }
        
        return result;
    }
    
    private boolean fetchUserFeatureWithRetry(String featureName, String userIdentifier, String circuitBreakerKey) {
        int retryCount = 0;
        while (retryCount < 2) {
            try {
                boolean result = fetchUserFeatureFromFlagsmith(featureName, userIdentifier);
                
                userErrorCounts.remove(circuitBreakerKey);
                return result;
                
            } catch (Exception e) {
                retryCount++;
                log.warn("⚠️ Failed to get user feature '{}' for user '{}' (attempt {}): {}", 
                        featureName, userIdentifier, retryCount, e.getMessage());
                
                if (retryCount < 2) {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                } else {
                    int errors = userErrorCounts.getOrDefault(circuitBreakerKey, 0) + 1;
                    userErrorCounts.put(circuitBreakerKey, errors);
                    
                    if (errors >= MAX_ERRORS) {
                        log.error("🔌 Circuit breaker opened for {} after {} errors", circuitBreakerKey, errors);
                    }
                }
            }
        }
        
        log.warn("🔄 All attempts failed, falling back to environment flag for user feature check");
        return isFeatureEnabled(featureName);
    }
    
    private boolean fetchUserFeatureFromFlagsmith(String featureName, String userIdentifier) {
        String url = baseUrl + "/identities/";
        
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Environment-Key", apiKey);
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("User-Agent", "VPMS-Backend/1.0");
        
        Map<String, Object> request = new HashMap<>();
        request.put("identifier", userIdentifier);
        
        Map<String, Object> emailTrait = new HashMap<>();
        emailTrait.put("trait_key", "email");
        emailTrait.put("trait_value", userIdentifier);
        
        List<Map<String, Object>> traits = List.of(emailTrait);
        request.put("traits", traits);
        
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);
        ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);
        
        if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
            Map<String, Object> body = response.getBody();
            
            if (!isValidUserResponse(body, userIdentifier)) {
                log.warn("⚠️ Invalid Flagsmith response for user {}, expected: {}", body.get("identifier"), userIdentifier);
                throw new RuntimeException("Invalid user response from Flagsmith");
            }
            
            log.info("🔍 DEBUG Flagsmith Response for {}: {}", userIdentifier, body);
            
            if (body.containsKey("flags")) {
                List<Map<String, Object>> flags = (List<Map<String, Object>>) body.get("flags");
                log.info("🔍 DEBUG Number of flags returned: {}", flags.size());
                
                for (Map<String, Object> flag : flags) {
                    try {
                        Map<String, Object> feature = (Map<String, Object>) flag.get("feature");
                        String name = (String) feature.get("name");
                        Boolean enabled = (Boolean) flag.get("enabled");
                        
                        Object segment = flag.get("segment");
                        log.info("🔍 DEBUG Flag: {} = {} (segment: {})", name, enabled, segment);
                        
                        if (featureName.equals(name)) {
                            log.info("✅ User feature '{}' for user '{}' = {}", featureName, userIdentifier, enabled);
                            return Boolean.TRUE.equals(enabled);
                        }
                    } catch (Exception e) {
                        log.warn("⚠️ Error parsing user flag: {}", e.getMessage());
                    }
                }
                
                if (flags.isEmpty()) {
                    log.warn("⚠️ DEBUG: No flags returned for user {}, segment may not be working", userIdentifier);
                }
                
                log.info("🔍 Feature '{}' not found in user flags for '{}', falling back to environment", featureName, userIdentifier);
                return isFeatureEnabled(featureName);
            }
        } else {
            log.warn("⚠️ Non-successful response for user features: {}", response.getStatusCode());
            if (response.getBody() != null) {
                log.warn("⚠️ Response body: {}", response.getBody());
            }
            throw new RuntimeException("Non-successful response from Flagsmith: " + response.getStatusCode());
        }
        
        return isFeatureEnabled(featureName);
    }
    
    private boolean isValidEmail(String email) {
        return email != null && email.contains("@") && email.contains(".") && !email.contains("anonymous");
    }
    
    private boolean isValidUserResponse(Map<String, Object> response, String expectedUser) {
        if (response == null) return false;
        
        Object identifier = response.get("identifier");
        if (identifier == null) return false;
        
        String identStr = identifier.toString();
        if (!identStr.equals(expectedUser) && identStr.length() == 32) { 
            log.warn("⚠️ Received anonymous user response instead of {}", expectedUser);
            return false;
        }
        
        return true;
    }
    
    private boolean isCircuitOpen(String circuitBreakerKey) {
        Integer errors = userErrorCounts.get(circuitBreakerKey);
        return errors != null && errors >= MAX_ERRORS;
    }
    
    @Override
    public String getFeatureValueForUser(String featureName, String userIdentifier) {
        log.info("🔍 Getting feature value for user: {} -> {}", userIdentifier, featureName);
        
        if (userIdentifier == null || userIdentifier.trim().isEmpty() || !isValidEmail(userIdentifier)) {
            log.warn("⚠️ User identifier is null or empty, falling back to environment value");
            return getFeatureValue(featureName);
        }
        
        try {
            String url = baseUrl + "/identities/";
            
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Environment-Key", apiKey);
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("User-Agent", "VPMS-Backend/1.0");
            
            Map<String, Object> request = new HashMap<>();
            request.put("identifier", userIdentifier);
            
            Map<String, Object> emailTrait = new HashMap<>();
            emailTrait.put("trait_key", "email");
            emailTrait.put("trait_value", userIdentifier);
            
            List<Map<String, Object>> traits = List.of(emailTrait);
            request.put("traits", traits);
            
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);
            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);
            
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> body = response.getBody();
                if (body.containsKey("flags")) {
                    List<Map<String, Object>> flags = (List<Map<String, Object>>) body.get("flags");
                    
                    for (Map<String, Object> flag : flags) {
                        try {
                            Map<String, Object> feature = (Map<String, Object>) flag.get("feature");
                            String name = (String) feature.get("name");
                            
                            if (featureName.equals(name)) {
                                Object value = flag.get("feature_state_value");
                                String result = value != null ? value.toString() : null;
                                log.info("📦 User feature value for '{}': {}", featureName, result);
                                return result;
                            }
                        } catch (Exception e) {
                            log.warn("⚠️ Error parsing user flag value: {}", e.getMessage());
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("⚠️ Error getting feature value '{}' for user '{}': {}", featureName, userIdentifier, e.getMessage());
        }
        
        return getDefaultFeatureValue(featureName);
    }
    
    @Override
    public Map<String, Object> getAllUserFeatures(String userIdentifier) {
        Map<String, Object> features = new HashMap<>();
        log.info("🔍 Getting all features for user: {}", userIdentifier);
        
        if (userIdentifier == null || userIdentifier.trim().isEmpty() || !isValidEmail(userIdentifier)) {
            log.warn("⚠️ User identifier is null or empty, returning environment flags");
            features.putAll(featureCache);
            features.put("_source", "environment_fallback");
            return features;
        }
        
        try {
            String url = baseUrl + "/identities/";
            
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Environment-Key", apiKey);
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("User-Agent", "VPMS-Backend/1.0");
            
            Map<String, Object> request = new HashMap<>();
            request.put("identifier", userIdentifier);
            
            Map<String, Object> emailTrait = new HashMap<>();
            emailTrait.put("trait_key", "email");
            emailTrait.put("trait_value", userIdentifier);
            
            List<Map<String, Object>> traits = List.of(emailTrait);
            request.put("traits", traits);
            
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);
            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);
            
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> body = response.getBody();
                if (body.containsKey("flags")) {
                    List<Map<String, Object>> flags = (List<Map<String, Object>>) body.get("flags");
                    
                    log.info("📋 User features from Flagsmith:");
                    for (Map<String, Object> flag : flags) {
                        try {
                            Map<String, Object> feature = (Map<String, Object>) flag.get("feature");
                            String name = (String) feature.get("name");
                            Boolean enabled = (Boolean) flag.get("enabled");
                            
                            features.put(name, enabled);
                            
                            Object value = flag.get("feature_state_value");
                            if (value != null) {
                                features.put(name + "_value", value.toString());
                            }
                            
                            log.info("   🏷️ {} = {} (value: {})", name, enabled, value);
                        } catch (Exception e) {
                            log.warn("⚠️ Error parsing user feature: {}", e.getMessage());
                        }
                    }
                    features.put("_source", "flagsmith_user");
                }
            }
        } catch (Exception e) {
            log.error("❌ Error getting all features for user '{}': {}", userIdentifier, e.getMessage());
        }
        
        for (Map.Entry<String, Boolean> entry : featureCache.entrySet()) {
            if (!features.containsKey(entry.getKey())) {
                features.put(entry.getKey(), entry.getValue());
            }
        }
        
        if (!features.containsKey("_source")) {
            features.put("_source", "environment_fallback");
        }
        
        return features;
    }
    
    private void refreshCache() {
        log.info("🔄 Refreshing feature flag cache...");
        
        try {
            String url = baseUrl + "/flags/";
            log.info("🌐 Calling Flagsmith API: {}", url);
            
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Environment-Key", apiKey);
            headers.set("User-Agent", "VPMS-Backend/1.0");
            
            HttpEntity<?> entity = new HttpEntity<>(headers);
            ResponseEntity<List> response = restTemplate.exchange(url, HttpMethod.GET, entity, List.class);
            
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                List<Map<String, Object>> flags = response.getBody();
                Map<String, Boolean> newCache = new HashMap<>();
                
                log.info("📦 Received {} flags from Flagsmith:", flags.size());
                
                for (Map<String, Object> flag : flags) {
                    try {
                        Map<String, Object> feature = (Map<String, Object>) flag.get("feature");
                        String name = (String) feature.get("name");
                        Boolean enabled = (Boolean) flag.get("enabled");
                        
                        newCache.put(name, Boolean.TRUE.equals(enabled));
                        log.info("   🏷️ {} -> {}", name, enabled);
                    } catch (Exception e) {
                        log.warn("⚠️ Error parsing flag: {}", e.getMessage());
                    }
                }
                
                featureCache = newCache;
                lastCacheUpdate = System.currentTimeMillis();
                log.info("✅ Feature cache updated successfully");
                
            } else {
                log.warn("⚠️ Failed to refresh cache: {}", response.getStatusCode());
            }
            
        } catch (Exception e) {
            log.error("❌ Error refreshing feature cache: {}", e.getMessage());
        }
    }
    
    @Override
    public String getFeatureValue(String featureName) {
        log.info("🔍 Getting feature value for: {}", featureName);
        
        try {
            String url = baseUrl + "/flags/";
            
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Environment-Key", apiKey);
            
            HttpEntity<?> entity = new HttpEntity<>(headers);
            ResponseEntity<List> response = restTemplate.exchange(url, HttpMethod.GET, entity, List.class);
            
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                List<Map<String, Object>> flags = response.getBody();
                
                for (Map<String, Object> flag : flags) {
                    try {
                        Map<String, Object> feature = (Map<String, Object>) flag.get("feature");
                        String name = (String) feature.get("name");
                        
                        if (featureName.equals(name)) {
                            Object value = flag.get("feature_state_value");
                            String result = value != null ? value.toString() : null;
                            log.info("📦 Feature value for '{}': {}", featureName, result);
                            return result;
                        }
                    } catch (Exception e) {
                        log.warn("⚠️ Error parsing flag value: {}", e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            log.error("❌ Error getting feature value '{}': {}", featureName, e.getMessage());
        }
        
        return getDefaultFeatureValue(featureName);
    }
    
    @Override
    public void setUserTrait(String userIdentifier, String traitKey, Object traitValue) {
        log.info("🔧 Setting user trait: {} = {} for user: {}", traitKey, traitValue, userIdentifier);
        
        if (userIdentifier == null || userIdentifier.trim().isEmpty() || !isValidEmail(userIdentifier)) {
            log.error("❌ Cannot set trait: user identifier is null or empty");
            return;
        }
        
        try {
            String url = baseUrl + "/identities/";
            
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Environment-Key", apiKey);
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("User-Agent", "VPMS-Backend/1.0");
            
            Map<String, Object> request = new HashMap<>();
            request.put("identifier", userIdentifier);
            
            Map<String, Object> trait = new HashMap<>();
            trait.put("trait_key", traitKey);
            trait.put("trait_value", traitValue);
            
            List<Map<String, Object>> traits = List.of(trait);
            request.put("traits", traits);
            
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);
            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);
            
            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("✅ Successfully set trait: {} = {} for user: {}", traitKey, traitValue, userIdentifier);
                
                userFeatureCache.remove(userIdentifier);
                userCacheTimestamps.remove(userIdentifier);
            } else {
                log.warn("⚠️ Failed to set trait: {}", response.getStatusCode());
                if (response.getBody() != null) {
                    log.warn("⚠️ Response body: {}", response.getBody());
                }
            }
            
        } catch (Exception e) {
            log.error("❌ Error setting trait '{}' for user '{}': {}", traitKey, userIdentifier, e.getMessage());
        }
    }
    
    @Override
    public boolean isFlagsmithAvailable() {
        try {
            String url = baseUrl + "/flags/";
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Environment-Key", apiKey);
            HttpEntity<?> entity = new HttpEntity<>(headers);
            
            ResponseEntity<List> response = restTemplate.exchange(url, HttpMethod.GET, entity, List.class);
            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.warn("⚠️ Flagsmith service unavailable: {}", e.getMessage());
            return false;
        }
    }
    
    @Override
    public Map<String, Object> getServiceStatus() {
        Map<String, Object> status = new HashMap<>();
        boolean available = isFlagsmithAvailable();
        
        status.put("serviceType", "HTTP");
        status.put("status", available ? "ACTIVE" : "UNAVAILABLE");
        status.put("cacheSize", featureCache.size());
        status.put("userCacheSize", userFeatureCache.size());
        status.put("lastCacheUpdate", new Date(lastCacheUpdate));
        status.put("features", featureCache);
        status.put("apiKeyConfigured", apiKey != null && !apiKey.equals("not-set"));
        status.put("baseUrl", baseUrl);
        status.put("cacheAge", System.currentTimeMillis() - lastCacheUpdate);
        status.put("available", available);
        status.put("circuitBreakers", userErrorCounts.size());
        
        return status;
    }
    
    private boolean getDefaultFeatureState(String featureName) {
        Map<String, Boolean> defaultFlags = Map.of(
            "subscription_enabled", false,
            "chat" ,false, 
            "permanant_space", false,       
            "premium_features", false,     
            "new_payment_flow", false,
            "dark_mode", false,
            "ui_theme", false,
            "max_vehicles", false,
            "admin_revenue", false,
            "gate", false
        );
        boolean defaultValue = defaultFlags.getOrDefault(featureName, false);
        log.debug("📋 Default state for '{}': {}", featureName, defaultValue);
        return defaultValue;
    }
    
    private String getDefaultFeatureValue(String featureName) {
        Map<String, String> defaultValues = Map.of(
            "ui_theme", "light",
            "max_vehicles", "5",
            "permanant_space", "disabled",
            "subscription_enabled", "disabled",
            "chat","disabled",
            "admin_revenue", "disabled",
            "gate", "disabled"
        );
        return defaultValues.get(featureName);
    }
    
    private String maskApiKey(String key) {
        if (key == null || key.length() <= 8) return "invalid";
        return key.substring(0, 6) + "..." + key.substring(key.length() - 4);
    }
}