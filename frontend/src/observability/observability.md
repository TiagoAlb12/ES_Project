# Frontend Observability

## Overview
Frontend instrumentation using OpenTelemetry to capture user interactions, performance metrics, and traces.

## Architecture
```
Browser (React) 
    ↓ OTLP/HTTP
OpenTelemetry Collector (:4318)
    ↓
Elastic Cloud APM
```

## Captured Data

### 1. Traces
- Page navigation
- API calls (automatic via FetchInstrumentation)
- User actions (parking navigation, feature usage)

### 2. Logs
- User interactions (clicks, navigation)
- Feature usage
- JavaScript errors (automatic)
- Page views

### 3. Metrics
- **Web Vitals**:
  - LCP (Largest Contentful Paint)
  - FID (First Input Delay)
  - CLS (Cumulative Layout Shift)
  - FCP (First Contentful Paint)
  - TTFB (Time to First Byte)

## Configuration

### Environments
- **Staging**: `https://deti-engsoft-04` → Collector at `:4318`
- **Production**: `https://cloud-vpms.westeurope.cloudapp.azure.com` → Collector at `:4318`

### Automatic Detection
The system automatically detects the environment based on `window.location.hostname`.

## SLIs and SLOs

### Service Level Indicators (SLIs)

#### Performance
- **LCP P95**: 95th percentile Largest Contentful Paint
- **FID P99**: 99th percentile First Input Delay
- **CLS P95**: 95th percentile Cumulative Layout Shift

#### Availability
- **Error Rate**: Percentage of page views without JavaScript errors
- **API Success Rate**: Percentage of successful API calls (2xx/3xx status)

#### User Experience
- **Navigation Success Rate**: Percentage of successful parking navigation attempts
- **Feature Usage Rate**: Number of feature interactions per session

### Service Level Objectives (SLOs) - 28 days

| Metric | Target | Measurement Window |
|--------|--------|-------------------|
| **LCP P95** | < 2.5s | 28 days |
| **FID P99** | < 100ms | 28 days |
| **CLS P95** | < 0.1 | 28 days |
| **Error Rate** | > 99.5% pages without errors | 28 days |
| **API Success Rate** | > 99.9% | 28 days |
| **Navigation Success** | > 95% | 28 days |

## Dashboards in Elastic

### Recommended Dashboards
1. **[Frontend] Web Vitals Overview**
   - LCP, FID, CLS trends
   - Performance by page
   
2. **[Frontend] User Journey Tracking**
   - Navigation flows
   - Feature usage heatmap
   
3. **[Frontend] Error Monitoring**
   - JavaScript errors by type
   - Error rate trends
   
4. **[Frontend] API Performance**
   - API call success rate
   - Response time distribution

## Instrumented User Actions

- `dashboard_viewed` - User lands on dashboard
- `element_clicked` - User clicks on interactive elements
- `feature_used` - User accesses a feature
- `parking_navigation_started` - User navigates to parking
- `parking_navigation_success` - Navigation successful
- `page_navigation` - User navigates between pages
- `api_call` - API request made

## Adding New Instrumentation
```javascript
import logger from '../observability/logger';
import { trace } from '@opentelemetry/api';

// Log a user action
logger.logUserAction('button_clicked', {
  'button.id': 'submit-form',
  'feature': 'user-registration'
});

// Create a trace span
const tracer = trace.getTracer('parking-frontend');
const span = tracer.startSpan('operation_name');
span.setAttribute('key', 'value');
// ... operation ...
span.end();
```

## Troubleshooting

### Logs not appearing in Elastic
1. Check browser console for CORS errors
2. Verify Collector is running: `docker logs otel-collector`
3. Test Collector endpoint: `curl https://deti-engsoft-04:4318/v1/logs -X POST`

### High error rate
1. Check Elastic APM → Errors tab
2. Filter by `service.name: parking-frontend`
3. Investigate stack traces

## Maintenance

- Review SLOs monthly
- Adjust thresholds based on user feedback
- Add new instrumentation for critical user flows
- Clean up unused telemetry data after 90 days
```

---

## ✅ Checklist Final

- [ ] `npm install` - instalar todas as dependências
- [ ] Criar pasta `src/observability/`
- [ ] Criar 4 arquivos novos: `config.js`, `telemetry.js`, `logger.js`, `webVitals.js`
- [ ] Modificar `src/main.jsx`
- [ ] Modificar `src/pages/Dashboard.jsx`
- [ ] Atualizar `otel-config.yaml` (adicionar CORS e `otlp` no pipeline de logs)
- [ ] Criar `docs/observability.md`
- [ ] Reiniciar o Collector: `docker-compose restart otel-collector`
- [ ] Testar no browser e verificar console
- [ ] Verificar logs do Collector: `docker logs otel-collector`
- [ ] Verificar dados no Elastic Cloud (APM → Services → parking-frontend)

---

## 🧪 Como Testar

1. **Abra o browser** em `https://deti-engsoft-04/`

2. **Abra o Console do Browser** (F12)

3. **Verifique a mensagem**:
```
   🔭 OpenTelemetry - Collector: https://deti-engsoft-04:4318, Env: staging