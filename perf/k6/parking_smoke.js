import http from 'k6/http';
import { check, sleep } from 'k6';
import { textSummary } from 'https://jslib.k6.io/k6-summary/0.0.4/index.js';

export const options = {
  insecureSkipTLSVerify: true,  // Ignora erros de certificado SSL
  vus: 5,
  duration: '30s',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<800'],
  },
};

export const summaryTrendStats = ['avg','min','med','p(90)','p(95)','p(99)','max'];

const BASE_URL = __ENV.BASE_URL || 'http://localhost/api';

function pickZoneId() {
  const res = http.get(`${BASE_URL}/parkingzone`);
  if (res.status === 200) {
    try {
      const zones = res.json();
      if (Array.isArray(zones) && zones.length > 0 && zones[0]?.id) {
        return String(zones[0].id);
      }
    } catch (e) {}
  }
  return '1';
}

export function setup() {
  const zoneId = pickZoneId();
  return { zoneId };
}

export default function (data) {
  const zoneId = data.zoneId;
  const plate = `TEST-${Math.floor(Math.random() * 1e6)}`;

  const entryPayload = {
    amount: 3.5,
    currency: 'EUR',
    cardNumber: '4111111111111111',
    cardHolderName: 'Test User',
    expiryDate: '12/30',
    cvv: '123',
    licensePlate: plate,
    parkingZoneId: String(zoneId),
  };
  const entryRes = http.post(`${BASE_URL}/parking/entry`, JSON.stringify(entryPayload), {
    headers: { 'Content-Type': 'application/json' },
  });
  check(entryRes, { 'entry status is 200': (r) => r.status === 200 });

  http.get(`${BASE_URL}/parking/active/${plate}`);

  const exitPayload = { licensePlate: plate, parkingZoneId: Number(zoneId) };
  const exitRes = http.post(`${BASE_URL}/parking/exit`, JSON.stringify(exitPayload), {
    headers: { 'Content-Type': 'application/json' },
  });
  check(exitRes, { 'exit status is 200/400/404 acceptable': (r) => [200, 400, 404].includes(r.status) });

  sleep(1);
}

export function handleSummary(data) {
  return {
    '/scripts/results.json': JSON.stringify(data, null, 2),
    '/scripts/summary.txt': textSummary(data, { indent: ' ', enableColors: false }),
  };
}
