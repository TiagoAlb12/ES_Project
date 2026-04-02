// ===========================================
// TELEMETRY.JS (Traces, Logs e METRICS)
// ===========================================

import { WebTracerProvider } from '@opentelemetry/sdk-trace-web';
import { BatchSpanProcessor } from '@opentelemetry/sdk-trace-base';
import { OTLPTraceExporter } from '@opentelemetry/exporter-trace-otlp-http';
import { OTLPLogExporter } from '@opentelemetry/exporter-logs-otlp-http';
import { OTLPMetricExporter } from '@opentelemetry/exporter-metrics-otlp-http';
import { LoggerProvider, BatchLogRecordProcessor } from '@opentelemetry/sdk-logs';
import { MeterProvider, PeriodicExportingMetricReader } from '@opentelemetry/sdk-metrics';
import { ZoneContextManager } from '@opentelemetry/context-zone';
import { registerInstrumentations } from '@opentelemetry/instrumentation';
import { DocumentLoadInstrumentation } from '@opentelemetry/instrumentation-document-load';
import { FetchInstrumentation } from '@opentelemetry/instrumentation-fetch';
import { Resource } from '@opentelemetry/resources';
import { SemanticResourceAttributes } from '@opentelemetry/semantic-conventions';

import { getCollectorUrl, getEnvironment, getServiceConfig } from './config';

const SERVICE_CONFIG = getServiceConfig();
const COLLECTOR_URL = SERVICE_CONFIG.collectorUrl;
const ENVIRONMENT = SERVICE_CONFIG.environment;

console.log(`🔭 OpenTelemetry Initializing...`);
console.log(`   📍 Collector: ${COLLECTOR_URL}`);
console.log(`   🌍 Environment: ${ENVIRONMENT}`);

// Recurso compartilhado para todos os providers
const resource = new Resource({
  [SemanticResourceAttributes.SERVICE_NAME]: SERVICE_CONFIG.serviceName,
  [SemanticResourceAttributes.SERVICE_VERSION]: SERVICE_CONFIG.serviceVersion,
  [SemanticResourceAttributes.SERVICE_NAMESPACE]: SERVICE_CONFIG.serviceNamespace,
  [SemanticResourceAttributes.DEPLOYMENT_ENVIRONMENT]: ENVIRONMENT,
});

// ============ TRACES ============
const traceExporter = new OTLPTraceExporter({
  url: `${COLLECTOR_URL}/v1/traces`,
  headers: {},
});

const tracerProvider = new WebTracerProvider({ resource });

tracerProvider.addSpanProcessor(new BatchSpanProcessor(traceExporter, {
  maxQueueSize: 100,
  maxExportBatchSize: 10,
  scheduledDelayMillis: 500,
  exportTimeoutMillis: 30000,
}));

tracerProvider.register({
  contextManager: new ZoneContextManager(),
});

// ============ LOGS ============
const logExporter = new OTLPLogExporter({
  url: `${COLLECTOR_URL}/v1/logs`,
  headers: {},
});

const loggerProvider = new LoggerProvider({ resource });

loggerProvider.addLogRecordProcessor(new BatchLogRecordProcessor(logExporter, {
  maxQueueSize: 100,
  maxExportBatchSize: 10,
  scheduledDelayMillis: 500,
  exportTimeoutMillis: 30000,
}));

// ============ METRICS ============
const metricExporter = new OTLPMetricExporter({
  url: `${COLLECTOR_URL}/v1/metrics`,
  headers: {},
});

const metricReader = new PeriodicExportingMetricReader({
  exporter: metricExporter,
  exportIntervalMillis: 10000, // Exporta a cada 10 segundos
});

const meterProvider = new MeterProvider({
  resource: resource,
  readers: [metricReader],
});

// ============ INSTRUMENTAÇÕES AUTOMÁTICAS ============
registerInstrumentations({
  instrumentations: [
    new DocumentLoadInstrumentation({
      enabled: true,
    }),
    new FetchInstrumentation({
      enabled: true,
      propagateTraceHeaderCorsUrls: [
        /^https:\/\/deti-engsoft-04.*/,
        /^https:\/\/cloud-vpms\.westeurope\.cloudapp\.azure\.com.*/,
        /^http:\/\/localhost.*/,
      ],
      clearTimingResources: true,
      applyCustomAttributesOnSpan: (span, request, result) => {
        span.setAttribute('http.url', request.url);
        span.setAttribute('http.method', request.method);
        span.setAttribute('environment', ENVIRONMENT);
        
        if (result instanceof Response) {
          span.setAttribute('http.status_code', result.status);
          span.setAttribute('http.status_text', result.statusText);
        }
      },
    }),
  ],
});

// ============ EXPORTS ============
export { tracerProvider, loggerProvider, meterProvider };
export const tracer = tracerProvider.getTracer(SERVICE_CONFIG.serviceName, SERVICE_CONFIG.serviceVersion);
export const logger = loggerProvider.getLogger(SERVICE_CONFIG.serviceName, SERVICE_CONFIG.serviceVersion);
export const meter = meterProvider.getMeter(SERVICE_CONFIG.serviceName, SERVICE_CONFIG.serviceVersion);

console.log('✅ OpenTelemetry initialized successfully (Traces, Logs, Metrics)');