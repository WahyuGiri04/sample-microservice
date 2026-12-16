# PulseTix — Sample API Request & Response

Base URL (via `gateway-service`): `http://localhost:8080`

Seluruh response menggunakan wrapper standar `ApiResponse<T>` (`success`, `message`, `data`, `timestamp`) dan mendukung header korelasi `X-Request-Id`.

---

## 1. Catalog Service (`/api/v1/events`)

### 1.1 Create Event
- **URL**: `POST http://localhost:8080/api/v1/events`
- **Headers**: `Content-Type: application/json`

**Request Body:**
```json
{
  "title": "Pulse Fest Jakarta 2027",
  "description": "Festival musik elektronik tahunan dengan panggung utama internasional.",
  "venue": "GBK Main Stadium",
  "category": "CONCERT",
  "eventDate": "2027-06-20T12:00:00Z",
  "flashSale": true,
  "flashSaleDiscountPercent": 20,
  "tiers": [
    {
      "name": "Festival GA",
      "price": 500000.00,
      "totalQuota": 100
    },
    {
      "name": "VIP Lounge",
      "price": 1500000.00,
      "totalQuota": 30
    }
  ]
}
```

**Response (`201 Created`):**
```json
{
  "success": true,
  "message": "Event created",
  "data": {
    "id": "a1b2c3d4-1111-4000-8000-000000000001",
    "title": "Pulse Fest Jakarta 2027",
    "description": "Festival musik elektronik tahunan dengan panggung utama internasional.",
    "venue": "GBK Main Stadium",
    "category": "CONCERT",
    "eventDate": "2027-06-20T12:00:00Z",
    "flashSale": true,
    "flashSaleDiscountPercent": 20,
    "status": "PUBLISHED",
    "tiers": [
      {
        "id": "b1b2c3d4-2222-4000-8000-000000000001",
        "name": "Festival GA",
        "basePrice": 500000.00,
        "effectivePrice": 400000.00,
        "totalQuota": 100,
        "availableQuota": 100
      },
      {
        "id": "b1b2c3d4-2222-4000-8000-000000000002",
        "name": "VIP Lounge",
        "basePrice": 1500000.00,
        "effectivePrice": 1200000.00,
        "totalQuota": 30,
        "availableQuota": 30
      }
    ]
  },
  "timestamp": "2026-12-15T14:40:00Z"
}
```

---

### 1.2 Get Event Detail (Cache-Aside Redis)
- **URL**: `GET http://localhost:8080/api/v1/events/a1b2c3d4-1111-4000-8000-000000000001`

**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "id": "a1b2c3d4-1111-4000-8000-000000000001",
    "title": "Pulse Fest Jakarta 2027",
    "description": "Festival musik elektronik tahunan dengan panggung utama internasional.",
    "venue": "GBK Main Stadium",
    "category": "CONCERT",
    "eventDate": "2027-06-20T12:00:00Z",
    "flashSale": true,
    "flashSaleDiscountPercent": 20,
    "status": "PUBLISHED",
    "tiers": [
      {
        "id": "b1b2c3d4-2222-4000-8000-000000000001",
        "name": "Festival GA",
        "basePrice": 500000.00,
        "effectivePrice": 400000.00,
        "totalQuota": 100,
        "availableQuota": 100
      }
    ]
  },
  "timestamp": "2026-12-15T14:41:00Z"
}
```

---

### 1.3 List All Events
- **URL**: `GET http://localhost:8080/api/v1/events`

**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "OK",
  "data": [
    {
      "id": "a1b2c3d4-1111-4000-8000-000000000001",
      "title": "Pulse Fest Jakarta 2027",
      "description": "Festival musik elektronik tahunan dengan panggung utama internasional.",
      "venue": "GBK Main Stadium",
      "category": "CONCERT",
      "eventDate": "2027-06-20T12:00:00Z",
      "flashSale": true,
      "flashSaleDiscountPercent": 20,
      "status": "PUBLISHED",
      "tiers": []
    }
  ],
  "timestamp": "2026-12-15T14:41:10Z"
}
```

---

### 1.4 Catalog Summary (Java Stream Aggregation)
- **URL**: `GET http://localhost:8080/api/v1/events/summary`

**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "totalEvents": 2,
    "totalAvailableTickets": 180,
    "lowestTicketPrice": 150000.00,
    "highestTicketPrice": 1200000.00,
    "byCategory": {
      "CONCERT": {
        "eventCount": 1,
        "availableTickets": 130,
        "minEffectivePrice": 400000.00
      },
      "CONFERENCE": {
        "eventCount": 1,
        "availableTickets": 50,
        "minEffectivePrice": 150000.00
      }
    }
  },
  "timestamp": "2026-12-15T14:41:20Z"
}
```

---

### 1.5 Fuzzy Search Events (Elasticsearch)
- **URL**: `GET http://localhost:8080/api/v1/events/search?q=puls+jakrta&category=CONCERT&minPrice=200000&maxPrice=1000000`

**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "OK",
  "data": [
    {
      "id": "a1b2c3d4-1111-4000-8000-000000000001",
      "title": "Pulse Fest Jakarta 2027",
      "description": "Festival musik elektronik tahunan dengan panggung utama internasional.",
      "venue": "GBK Main Stadium",
      "category": "CONCERT",
      "eventDate": "2027-06-20T12:00:00Z",
      "flashSale": true,
      "minPrice": 400000.00,
      "maxPrice": 1200000.00,
      "availableQuota": 130
    }
  ],
  "timestamp": "2026-12-15T14:41:30Z"
}
```

---

### 1.6 Delete Event
- **URL**: `DELETE http://localhost:8080/api/v1/events/a1b2c3d4-1111-4000-8000-000000000001`
- **Response**: `204 No Content`

---

## 2. Booking Service (`/api/v1/bookings`)

### 2.1 Reserve Ticket (Flash Sale)
- **URL**: `POST http://localhost:8080/api/v1/bookings`
- **Headers**:
  - `Content-Type: application/json`
  - `Idempotency-Key: order-user1-0001`

**Request Body:**
```json
{
  "userId": "user-001",
  "eventId": "a1b2c3d4-1111-4000-8000-000000000001",
  "tierId": "b1b2c3d4-2222-4000-8000-000000000001",
  "eventCategory": "CONCERT",
  "quantity": 2,
  "unitPrice": 400000.00
}
```

**Response (`202 Accepted`):**
```json
{
  "success": true,
  "message": "Reservation accepted",
  "data": {
    "bookingId": "c1c2c3d4-3333-4000-8000-000000000001",
    "idempotencyKey": "order-user1-0001",
    "userId": "user-001",
    "eventId": "a1b2c3d4-1111-4000-8000-000000000001",
    "tierId": "b1b2c3d4-2222-4000-8000-000000000001",
    "quantity": 2,
    "totalAmount": 800000.00,
    "status": "PENDING",
    "failureReason": null,
    "createdAt": "2026-12-15T14:42:00Z"
  },
  "timestamp": "2026-12-15T14:42:00Z"
}
```

**Error Response — Stok Habis (`409 Conflict`):**
```json
{
  "success": false,
  "message": "Insufficient stock for tier b1b2c3d4-2222-4000-8000-000000000001",
  "data": null,
  "timestamp": "2026-12-15T14:42:05Z"
}
```

**Error Response — Rate Limit Terlampaui (`429 Too Many Requests`):**
```json
{
  "success": false,
  "message": "Rate limit exceeded for user user-001",
  "data": null,
  "timestamp": "2026-12-15T14:42:06Z"
}
```

---

### 2.2 Get Booking by ID
- **URL**: `GET http://localhost:8080/api/v1/bookings/c1c2c3d4-3333-4000-8000-000000000001`

**Response (`200 OK` — setelah consumer Kafka mengonfirmasi ke PostgreSQL):**
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "bookingId": "c1c2c3d4-3333-4000-8000-000000000001",
    "idempotencyKey": "order-user1-0001",
    "userId": "user-001",
    "eventId": "a1b2c3d4-1111-4000-8000-000000000001",
    "tierId": "b1b2c3d4-2222-4000-8000-000000000001",
    "quantity": 2,
    "totalAmount": 800000.00,
    "status": "ISSUED",
    "failureReason": null,
    "createdAt": "2026-12-15T14:42:00Z"
  },
  "timestamp": "2026-12-15T14:42:10Z"
}
```

---

### 2.3 Get User Booking History
- **URL**: `GET http://localhost:8080/api/v1/bookings?userId=user-001`

**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "OK",
  "data": [
    {
      "bookingId": "c1c2c3d4-3333-4000-8000-000000000001",
      "idempotencyKey": "order-user1-0001",
      "userId": "user-001",
      "eventId": "a1b2c3d4-1111-4000-8000-000000000001",
      "tierId": "b1b2c3d4-2222-4000-8000-000000000001",
      "quantity": 2,
      "totalAmount": 800000.00,
      "status": "ISSUED",
      "failureReason": null,
      "createdAt": "2026-12-15T14:42:00Z"
    }
  ],
  "timestamp": "2026-12-15T14:42:15Z"
}
```

---

## 3. Analytics Service (`/api/v1/analytics`)

### 3.1 Live Sales Velocity (Kafka Streams 1-Minute Window -> Redis)
- **URL**: `GET http://localhost:8080/api/v1/analytics/live/a1b2c3d4-1111-4000-8000-000000000001`

**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "eventId": "a1b2c3d4-1111-4000-8000-000000000001",
    "ticketsSold": 15,
    "revenue": 6000000.00,
    "orderCount": 8,
    "windowStart": "2026-12-15T14:42:00Z",
    "windowEnd": "2026-12-15T14:43:00Z"
  },
  "timestamp": "2026-12-15T14:42:45Z"
}
```

---

### 3.2 Top Events per Category (Native SQL CTE + `DENSE_RANK()`)
- **URL**: `GET http://localhost:8080/api/v1/analytics/reports/top-events?limit=5`

**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "OK",
  "data": [
    {
      "eventId": "a1b2c3d4-1111-4000-8000-000000000001",
      "title": "Pulse Fest Jakarta 2027",
      "category": "CONCERT",
      "ticketsSold": 15,
      "totalRevenue": 6000000.00,
      "categoryRank": 1,
      "categoryRevenueSharePercent": 100.00
    }
  ],
  "timestamp": "2026-12-15T14:43:00Z"
}
```

---

### 3.3 Daily Revenue Trend (Native SQL CTE + `SUM() OVER` + `LAG()`)
- **URL**: `GET http://localhost:8080/api/v1/analytics/reports/revenue-trend?days=30`

**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "OK",
  "data": [
    {
      "salesDay": "2026-12-14",
      "totalOrders": 5,
      "ticketsSold": 10,
      "dailyRevenue": 4000000.00,
      "cumulativeRevenue": 4000000.00,
      "previousDayRevenue": 0.00,
      "dayOverDayGrowthPercent": 0.00
    },
    {
      "salesDay": "2026-12-15",
      "totalOrders": 8,
      "ticketsSold": 15,
      "dailyRevenue": 6000000.00,
      "cumulativeRevenue": 10000000.00,
      "previousDayRevenue": 4000000.00,
      "dayOverDayGrowthPercent": 50.00
    }
  ],
  "timestamp": "2026-12-15T14:43:10Z"
}
```
