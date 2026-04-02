import { SeverityNumber } from '@opentelemetry/api-logs';
import { logger } from './telemetry'; 

class FrontendLogger {
  /**
   * Log de navegação em página/ecrã.
   */
  logPageView(pageName, details = {}) {
    this.logUserAction('page_viewed', {
      'page.name': pageName,
      ...details,
    });
  }

  /**
   * Log de evento específico (genérico).
   */
  logEvent(eventName, details = {}) {
    this.logInfo(`Event: ${eventName}`, {
      'event.name': eventName,
      ...details,
    });
  }

  /**
   * Log de início de transação (pagamento, reserva).
   */
  logTransactionStart(transactionName, details = {}) {
    this.logInfo(`Transaction Start: ${transactionName}`, {
      'transaction.status': 'START',
      'transaction.name': transactionName,
      ...details,
    });
  }
  
  /**
   * Log de sucesso de transação.
   */
  logTransactionSuccess(transactionName, details = {}) {
    this.logInfo(`Transaction Success: ${transactionName}`, {
      'transaction.status': 'SUCCESS',
      'transaction.name': transactionName,
      ...details,
    });
  }

  /**
   * Log de falha de transação.
   */
  logTransactionFailure(transactionName, details = {}) {
    this.logError(new Error(`Transaction Failed: ${transactionName}`), {
      'transaction.status': 'FAILURE',
      'transaction.name': transactionName,
      ...details,
    });
  }

  /**
   * Log de ação do usuário
   */
  logUserAction(action, details = {}) {
    logger.emit({
      severityNumber: SeverityNumber.INFO,
      severityText: 'INFO',
      body: action,
      attributes: {
        'user.action': action,
        'page.url': window.location.href,
        'page.path': window.location.pathname,
        'user.agent': navigator.userAgent,
        timestamp: new Date().toISOString(),
        ...details,
      },
    });

    console.log(`👤 User Action: ${action}`, details);
  }

  /**
   * Log de navegação entre páginas
   */
  logNavigation(from, to) {
    this.logUserAction('page_navigation', {
      'navigation.from': from,
      'navigation.to': to,
    });
  }

  /**
   * Log de uso de feature
   */
  logFeatureUsage(featureName, details = {}) {
    this.logUserAction('feature_used', {
      'feature.name': featureName,
      ...details,
    });
  }

  /**
   * Log de erro
   */
  logError(error, context = {}) {
    logger.emit({
      severityNumber: SeverityNumber.ERROR,
      severityText: 'ERROR',
      body: error.message || 'Unknown error',
      attributes: {
        'error.type': error.name || 'Error',
        'error.message': error.message || '',
        'error.stack': error.stack || '',
        'page.url': window.location.href,
        'page.path': window.location.pathname,
        timestamp: new Date().toISOString(),
        ...context,
      },
    });

    console.error('❌ Error logged:', error, context);
  }

  /**
   * Log de clique em elemento
   */
  logClick(elementId, elementType = 'button', details = {}) {
    this.logUserAction('element_clicked', {
      'element.id': elementId,
      'element.type': elementType,
      ...details,
    });
  }

  /**
   * Log de chamada API
   */
  logApiCall(method, url, statusCode, duration) {
    this.logUserAction('api_call', {
      'http.method': method,
      'http.url': url,
      'http.status_code': statusCode,
      'http.duration_ms': duration,
    });
  }

  /**
   * Log genérico de informação
   */
  logInfo(message, attributes = {}) {
    logger.emit({
      severityNumber: SeverityNumber.INFO,
      severityText: 'INFO',
      body: message,
      attributes: {
        'page.url': window.location.href,
        'page.path': window.location.pathname,
        timestamp: new Date().toISOString(),
        ...attributes,
      },
    });

    console.log(`ℹ️ Info:`, message, attributes);
  }

  /**
   * Log de warning
   */
  logWarning(message, attributes = {}) {
    logger.emit({
      severityNumber: SeverityNumber.WARN,
      severityText: 'WARN',
      body: message,
      attributes: {
        'page.url': window.location.href,
        'page.path': window.location.pathname,
        timestamp: new Date().toISOString(),
        ...attributes,
      },
    });

    console.warn(`⚠️ Warning:`, message, attributes);
  }
}

export default new FrontendLogger();