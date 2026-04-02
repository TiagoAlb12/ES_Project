/**
 * Export central do módulo de observabilidade
 */

export { 
  tracer, 
  logger, 
  tracerProvider, 
  loggerProvider
} from './telemetry';

export { 
  getCollectorUrl, 
  getEnvironment, 
  getServiceConfig 
} from './config';

export { initWebVitals } from './webVitals';

export { default as frontendLogger } from './logger';