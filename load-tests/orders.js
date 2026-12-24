import http from 'k6/http';
import { check } from 'k6';

export const options = {
  scenarios: {
    orders: {
      executor: 'constant-arrival-rate',
      rate: Number(__ENV.RATE || 40),
      timeUnit: '1s',
      duration: __ENV.DURATION || '30s',
      preAllocatedVUs: 50,
      maxVUs: 500,
    },
  },
};

const BASE = __ENV.BASE || 'http://localhost:8080';

export default function () {
  const res = http.post(`${BASE}/orders`,
    JSON.stringify({ sku: 'A1', quantity: 1 }),
    {
      headers: {
        'Content-Type': 'application/json',
        'Idempotency-Key': `${__VU}-${__ITER}-${Date.now()}`,
      },
    });
  check(res, { 'status is 200': (r) => r.status === 200 });
}
