

import { onCLS, onINP, onLCP, onFCP, onTTFB } from 'web-vitals';

// Armazenar referências dos histogramas
let histograms = null;

function sendMetricToCollector(metric) {
  if (!histograms) {
    console.warn(`⚠️ Metrics not initialized yet, skipping ${metric.name}`);
    return;
  }
  
  const histogram = histograms[metric.name];
  
  if (histogram) {
    // Registrar métrica com atributos
    histogram.record(metric.value, {
      'web_vital.name': metric.name,
      'web_vital.rating': metric.rating,
      'web_vital.id': metric.id,
      'page.url': window.location.href,
      'page.path': window.location.pathname,
    });

    console.log(`📊 Web Vital - ${metric.name}: ${metric.value} (${metric.rating})`);
  } else {
    console.warn(`⚠️ No histogram found for Web Vital: ${metric.name}`);
  }
}

/**
 * Inicializa Web Vitals com um meter provider
 * @param {Meter} meter - OpenTelemetry Meter instance
 */
export function initWebVitals(meter) {
  if (!meter) {
    console.error('❌ Cannot initialize Web Vitals: meter is undefined');
    return;
  }

  console.log('📊 Initializing Web Vitals monitoring as metrics...');
  
  try {
    // Criar histogramas
    histograms = {
      'CLS': meter.createHistogram('web.vitals.cls', {
        description: 'Cumulative Layout Shift',
        unit: 'score',
      }),
      'INP': meter.createHistogram('web.vitals.inp', {
        description: 'Interaction to Next Paint',
        unit: 'ms',
      }),
      'LCP': meter.createHistogram('web.vitals.lcp', {
        description: 'Largest Contentful Paint',
        unit: 'ms',
      }),
      'FCP': meter.createHistogram('web.vitals.fcp', {
        description: 'First Contentful Paint',
        unit: 'ms',
      }),
      'TTFB': meter.createHistogram('web.vitals.ttfb', {
        description: 'Time to First Byte',
        unit: 'ms',
      }),
    };
    
    console.log('✅ Web Vitals histograms created:', Object.keys(histograms));
    
    // Registrar callbacks de Web Vitals
    onCLS(sendMetricToCollector);    // Cumulative Layout Shift
    onINP(sendMetricToCollector);    // Interaction to Next Paint
    onLCP(sendMetricToCollector);    // Largest Contentful Paint
    onFCP(sendMetricToCollector);    // First Contentful Paint
    onTTFB(sendMetricToCollector);   // Time to First Byte
    
    console.log('✅ Web Vitals monitoring initialized as metrics');
  } catch (error) {
    console.error('❌ Failed to initialize Web Vitals:', error);
  }
}