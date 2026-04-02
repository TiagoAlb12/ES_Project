

export function getCollectorUrl() {
  const hostname = window.location.hostname;
  
  // Produção Azure
  if (hostname === 'cloud-vpms.westeurope.cloudapp.azure.com') {
    return 'https://cloud-vpms.westeurope.cloudapp.azure.com:4318';
  }
  
  // Ambiente local DETI (Docker Compose / Staging)
  if (hostname === 'deti-engsoft-04') {
    return 'https://deti-engsoft-04/otel'; 
  }
  
  // Desenvolvimento local
  if (hostname === 'localhost' || hostname === '127.0.0.1') {
    return 'http://localhost:4318';
  }
  
  // Fallback
  return `${window.location.protocol}//${hostname}:4318`;
}

export function getEnvironment() {
  const hostname = window.location.hostname;
  
  if (hostname === 'cloud-vpms.westeurope.cloudapp.azure.com') {
    return 'production';
  }
  if (hostname === 'deti-engsoft-04') {
    return 'staging';
  }
  if (hostname === 'localhost' || hostname === '127.0.0.1') {
    return 'development';
  }
  return 'unknown';
}

export function getServiceConfig() {
  return {
    serviceName: 'parking-frontend',
    serviceVersion: '1.0.0',
    serviceNamespace: 'parking-system',
    environment: getEnvironment(),
    collectorUrl: getCollectorUrl(),
  };
}


// Export apenas o logger helper
export { default as frontendLogger } from './logger';