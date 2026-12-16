import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const INITIAL_QUOTA = 50;

const acceptedCount = new Counter('bookings_accepted');
const conflictCount = new Counter('bookings_out_of_stock');
const rateLimitedCount = new Counter('bookings_rate_limited');

export const options = {
  scenarios: {
    flash_sale: {
      executor: 'shared-iterations',
      vus: 100,
      iterations: 200,
      maxDuration: '30s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    bookings_accepted: [`count<=${INITIAL_QUOTA}`],
  },
};

export function setup() {
  const payload = JSON.stringify({
    title: 'PulseTix Flash Sale Concert',
    description: 'High-concurrency load test event',
    venue: 'GBK Main Stadium',
    category: 'CONCERT',
    eventDate: new Date(Date.now() + 7 * 24 * 3600 * 1000).toISOString(),
    flashSale: true,
    flashSaleDiscountPercent: 25,
    tiers: [
      {
        name: 'Festival Flash',
        price: 500000,
        totalQuota: INITIAL_QUOTA,
      },
    ],
  });

  const res = http.post(`${BASE_URL}/api/v1/events`, payload, {
    headers: { 'Content-Type': 'application/json' },
  });

  check(res, { 'setup event created (201)': (r) => r.status === 201 });
  const body = res.json();
  return {
    eventId: body.data.id,
    tierId: body.data.tiers[0].id,
    unitPrice: body.data.tiers[0].effectivePrice,
  };
}

export default function (data) {
  const userId = `load-user-${__VU}-${__ITER}`;
  const idempotencyKey = `k6-${data.eventId}-${__VU}-${__ITER}`;

  const payload = JSON.stringify({
    userId,
    eventId: data.eventId,
    tierId: data.tierId,
    eventCategory: 'CONCERT',
    quantity: 1,
    unitPrice: data.unitPrice,
  });

  const res = http.post(`${BASE_URL}/api/v1/bookings`, payload, {
    headers: {
      'Content-Type': 'application/json',
      'Idempotency-Key': idempotencyKey,
    },
  });

  if (res.status === 202) acceptedCount.add(1);
  if (res.status === 409) conflictCount.add(1);
  if (res.status === 429) rateLimitedCount.add(1);

  check(res, {
    'valid flash-sale status (202/409/429)': (r) =>
      r.status === 202 || r.status === 409 || r.status === 429,
  });
}
