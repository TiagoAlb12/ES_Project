package es.backend.service;

import java.util.Map;

public interface FeatureFlagService {
    boolean isFeatureEnabled(String featureName);
    boolean isFeatureEnabledForUser(String featureName, String userIdentifier);
    String getFeatureValue(String featureName);
    String getFeatureValueForUser(String featureName, String userIdentifier);
    Map<String, Object> getAllUserFeatures(String userIdentifier);
    void setUserTrait(String userIdentifier, String traitKey, Object traitValue);
    boolean isFlagsmithAvailable();
    Map<String, Object> getServiceStatus();
}