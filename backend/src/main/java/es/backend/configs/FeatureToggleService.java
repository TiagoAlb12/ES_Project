package es.backend.configs;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class FeatureToggleService {

    @Value("${features.subscriptions-enabled:true}")
    private boolean subscriptionsEnabled;

    public boolean isSubscriptionsEnabled() {
        return subscriptionsEnabled;
    }
}
