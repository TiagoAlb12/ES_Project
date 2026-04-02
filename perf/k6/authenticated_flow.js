import http from 'k6/http';
import { check, sleep, group } from 'k6';
import { textSummary } from 'https://jslib.k6.io/k6-summary/0.0.4/index.js';
import { Trend, Counter } from 'k6/metrics';

// Custom metrics
const chatDuration = new Trend('chat_request_duration', true);
const vehicleDuration = new Trend('vehicle_request_duration', true);
const adminDuration = new Trend('admin_request_duration', true);
const authDuration = new Trend('auth_request_duration', true);

const chatErrors = new Counter('chat_errors');
const vehicleErrors = new Counter('vehicle_errors');
const adminErrors = new Counter('admin_errors');

export const options = {
  insecureSkipTLSVerify: true,  // Ignora erros de certificado SSL
  stages: [
    { duration: '30s', target: 10 },  // Warm up
    { duration: '1m', target: 30 },   // Load test
    { duration: '30s', target: 50 },  // Peak load
    { duration: '30s', target: 0 },   // Ramp down
  ],
  thresholds: {
    http_req_failed: ['rate<0.05'],       // < 5% errors (mais flexível com auth)
    http_req_duration: ['p(95)<2000'],     // P95 < 2s (auth pode ser mais lento)
    chat_request_duration: ['p(95)<1500'], // Chatbot P95 < 1.5s
    vehicle_request_duration: ['p(95)<1000'], // Vehicles P95 < 1s
    admin_request_duration: ['p(95)<1500'],   // Admin P95 < 1.5s
    chat_errors: ['count<10'],
    vehicle_errors: ['count<10'],
    admin_errors: ['count<10'],
  },
};

// Environment variables
const BASE_URL = __ENV.BASE_URL || 'http://localhost/api';
const KEYCLOAK_URL = __ENV.KEYCLOAK_URL || 'http://localhost:8080';
const KEYCLOAK_REALM = __ENV.KEYCLOAK_REALM || 'vpms';
const KEYCLOAK_CLIENT_ID = __ENV.KEYCLOAK_CLIENT_ID || 'vpms-web';

// Test users (configurar no Keycloak antes de executar)
const USERS = [
  { username: 'bt@gmail.com', password: '123', role: 'USER' },
  { username: 'admin@gmail.com', password: '123', role: 'ADMIN' },
];

const ADMIN_USER = { username: 'admin@gmail.com', password: '123' };

/**
 * Get OAuth2 token from Keycloak
 */
function getKeycloakToken(username, password) {
  const url = `${KEYCLOAK_URL}/realms/${KEYCLOAK_REALM}/protocol/openid-connect/token`;
  
  const payload = {
    grant_type: 'password',
    client_id: KEYCLOAK_CLIENT_ID,
    username: username,
    password: password,
  };

  const params = {
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    tags: { name: 'KeycloakAuth' },
  };

  const startTime = Date.now();
  const res = http.post(url, payload, params);
  authDuration.add(Date.now() - startTime);

  if (res.status === 200) {
    try {
      const data = res.json();
      return {
        access_token: data.access_token,
        refresh_token: data.refresh_token,
      };
    } catch (e) {
      console.error(`Failed to parse token response: ${e}`);
      return null;
    }
  } else {
    console.error(`Auth failed (${res.status}): ${res.body}`);
    return null;
  }
}

/**
 * Setup function - prepara dados globais
 */
export function setup() {
  // Get admin token for setup
  const adminAuth = getKeycloakToken(ADMIN_USER.username, ADMIN_USER.password);
  
  if (!adminAuth) {
    console.error('Failed to get admin token');
    return { adminToken: null, zoneId: '1' };
  }

  // Get parking zones
  let zoneId = '1';
  const zonesRes = http.get(`${BASE_URL}/parkingzone`);
  if (zonesRes.status === 200) {
    try {
      const zones = zonesRes.json();
      if (Array.isArray(zones) && zones.length > 0 && zones[0]?.id) {
        zoneId = String(zones[0].id);
      }
    } catch (e) {
      console.warn('Failed to get parking zones');
    }
  }

  return {
    adminToken: adminAuth.access_token,
    zoneId: zoneId,
  };
}

/**
 * Main test scenario
 */
export default function (data) {
  const zoneId = data.zoneId;
  
  // Each VU picks a random user
  const user = USERS[Math.floor(Math.random() * USERS.length)];
  
  // Authenticate
  const auth = getKeycloakToken(user.username, user.password);
  
  if (!auth || !auth.access_token) {
    console.error(`Failed to authenticate ${user.username}`);
    sleep(1);
    return;
  }

  const authHeaders = {
    'Content-Type': 'application/json',
    'Authorization': `Bearer ${auth.access_token}`,
  };

  // Test Assistant/Chatbot
  group('Assistant/Chatbot', () => {
    const messages = [
      'How do I park my car?',
      'What are the parking rates?',
      'Where can I find available spots?',
      'Tell me about subscriptions',
      'How do I pay for parking?',
    ];
    
    const message = messages[Math.floor(Math.random() * messages.length)];
    const chatPayload = { message: message };
    
    const startTime = Date.now();
    const chatRes = http.post(
      `${BASE_URL}/assistant/message`,
      JSON.stringify(chatPayload),
      { headers: authHeaders, tags: { name: 'ChatbotMessage' } }
    );
    chatDuration.add(Date.now() - startTime);

    const chatOk = check(chatRes, {
      'chat status is 200': (r) => r.status === 200,
      'chat has reply': (r) => {
        try {
          const body = r.json();
          return body.reply && body.reply.length > 0;
        } catch (e) {
          return false;
        }
      },
    });

    if (!chatOk) {
      chatErrors.add(1);
    }

    // Check chat status
    http.get(`${BASE_URL}/assistant/status`, {
      headers: authHeaders,
      tags: { name: 'ChatStatus' },
    });
  });

  sleep(0.5);

  // Test User Endpoints (if USER role)
  if (user.role === 'USER' || user.role === 'ADMIN') {
    group('User Operations', () => {
      // Get user profile
      const startTime = Date.now();
      const profileRes = http.get(`${BASE_URL}/users/me`, {
        headers: authHeaders,
        tags: { name: 'UserProfile' },
      });
      vehicleDuration.add(Date.now() - startTime);

      check(profileRes, {
        'profile status acceptable': (r) => [200, 404].includes(r.status),
      });

      // Get user vehicles
      const vehiclesRes = http.get(`${BASE_URL}/vehicles`, {
        headers: authHeaders,
        tags: { name: 'UserVehicles' },
      });

      const vehiclesOk = check(vehiclesRes, {
        'vehicles status acceptable': (r) => [200, 404].includes(r.status),
      });

      if (!vehiclesOk) {
        vehicleErrors.add(1);
      }

      // Check subscription status
      http.get(`${BASE_URL}/subscriptions/check-active`, {
        headers: authHeaders,
        tags: { name: 'SubscriptionCheck' },
      });

      // Get balance (if available)
      http.get(`${BASE_URL}/balance`, {
        headers: authHeaders,
        tags: { name: 'UserBalance' },
      });
    });
  }

  sleep(0.5);

  // Test Admin Endpoints (only for ADMIN users)
  if (user.role === 'ADMIN') {
    group('Admin Operations', () => {
      // Get all payments
      const startTime = Date.now();
      const paymentsRes = http.get(`${BASE_URL}/payments/all`, {
        headers: authHeaders,
        tags: { name: 'AdminPayments' },
      });
      adminDuration.add(Date.now() - startTime);

      const paymentsOk = check(paymentsRes, {
        'admin payments status is 200': (r) => r.status === 200,
      });

      if (!paymentsOk) {
        adminErrors.add(1);
      }

      // Get payment statistics
      http.get(`${BASE_URL}/payments/admin/statistics`, {
        headers: authHeaders,
        tags: { name: 'PaymentStatistics' },
      });

      // Get all users
      http.get(`${BASE_URL}/users`, {
        headers: authHeaders,
        tags: { name: 'AdminUsers' },
      });

      // Get revenue by zone
      http.get(`${BASE_URL}/payments/revenue/by-zones`, {
        headers: authHeaders,
        tags: { name: 'RevenueByZone' },
      });

      // Check feature flags (if admin)
      http.get(`${BASE_URL}/admin/feature-flags/test`, {
        headers: authHeaders,
        tags: { name: 'FeatureFlags' },
      });
    });
  }

  sleep(1);
}

/**
 * Summary handler - gera relatórios em JSON e TXT
 */
export function handleSummary(data) {
  // Generate custom summary with auth metrics
  const summary = {
    metrics: data.metrics,
    options: data.options,
    state: data.state,
    root_group: data.root_group,
    custom_metrics: {
      auth_avg_duration: data.metrics.auth_request_duration?.values?.avg || 0,
      chat_avg_duration: data.metrics.chat_request_duration?.values?.avg || 0,
      vehicle_avg_duration: data.metrics.vehicle_request_duration?.values?.avg || 0,
      admin_avg_duration: data.metrics.admin_request_duration?.values?.avg || 0,
      chat_errors: data.metrics.chat_errors?.values?.count || 0,
      vehicle_errors: data.metrics.vehicle_errors?.values?.count || 0,
      admin_errors: data.metrics.admin_errors?.values?.count || 0,
    },
  };

  return {
    '/scripts/results_authenticated.json': JSON.stringify(summary, null, 2),
    '/scripts/summary_authenticated.txt': textSummary(data, { indent: ' ', enableColors: false }),
    stdout: textSummary(data, { indent: ' ', enableColors: true }),
  };
}
