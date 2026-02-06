# User Service

User signup/signin microservice with OTP verification and JWT auth.

**Tech Stack**
1. Java 21, Spring Boot
2. Spring Web, Spring Security, JPA/Hibernate
3. PostgreSQL
4. JWT (HS256)

**Design Decisions**
1. **Pending signup model**: Signup data is stored in a `PendingSignup` table; `User` represents only verified users.
2. **OTP as separate entity**: Email and mobile OTPs are stored in `OneTimePassword` with expiry and invalidation.
3. **Stateless auth**: JWT tokens are issued on signin for stateless APIs.
4. **Resend limits**: OTP resend is rate-limited via a counter on pending signup.
5. **Externalized config**: DB/JWT/OTP settings use env vars with safe defaults.
6. **PendingSignup table vs cache**: A DB-backed pending table is durable across restarts and scales across instances. Cache-only flows are not durable and break in multi-instance deployments.
7. **PendingSignup vs User status flag**: Keeping pending signups separate prevents mixing unverified data with verified users and avoids accidental access based on status flags.

**Assumptions**
1. Email and mobile are unique for verified users.
2. OTPs are printed to console as required (no real SMS/email).
3. PostgreSQL is available and reachable.
4. A single `application.properties` with environment variables is used instead of `dev`/`prod` files to keep configuration minimal and 12-factor friendly for this assignment.
5. Focused on Service Unit testing.

## Logout with JWT (Design Note)

JWT is stateless, so there is no server session to destroy.
For this assignment, logout is client-side: delete the token.

If server-side logout is required in production:
1. Maintain a token blacklist (e.g., Redis with TTL).
2. Use short-lived access tokens + refresh tokens; revoke refresh on logout.
3. Use token versioning and increment on logout to invalidate all tokens.

## Next Steps (Production Hardening)

1. Add rate limiting for OTP/signin endpoints.
2. Scheduled cleanup for expired PendingSignup and OTPs.
3. Store OTPs hashed instead of plaintext.
4. Add tracing (traceId/spanId) and structured logs.
5. Integration tests with Testcontainers.
6. Profile-based config (`application-dev`, `application-prod`).
7. Signin lockout / failed attempt tracking.
8. Redis-backed OTP storage if DB load becomes high.

## Run Locally

**Prereqs**
1. Java 21
2. PostgreSQL running
3. Maven (or use `./mvnw`)

**Env Vars (optional)**
```bash
export DB_URL=jdbc:postgresql://localhost:5432/db
export DB_USER=postgres
export DB_PASSWORD=password
export JWT_SECRET=your-secret
export JWT_EXPIRATION=3600000
export OTP_RESEND_MAX=3
export OTPS_EXPIRE_DURATION=5
export PENDING_USER_DURATION=10
```

**Start**
```bash
./mvnw spring-boot:run
```

API base URL:
```
http://localhost:8080/api/v1
```

## Run with Docker

**Build**
```bash
docker build -t user-service:latest .
```

**Run**
```bash
docker run --env-file .env -p 8080:8080 user-service:latest
```

## Docker Compose (optional)

If you want Postgres managed by Docker:
```bash
docker compose up --build
```

## Sample API Requests (curl)

**Signup**
```bash
curl -X POST http://localhost:8080/api/v1/auth/signup \
  -H "Content-Type: application/json" \
  -d '{
    "name": "John Doe",
    "email": "john@example.com",
    "mobile": "9876543210",
    "address": "NYC",
    "password": "Password123"
  }'
```

**Verify OTP**
```bash
curl -X POST http://localhost:8080/api/v1/auth/verify-otp \
  -H "Content-Type: application/json" \
  -d '{
    "signupId": "PUT_SIGNUP_ID_HERE",
    "emailOtp": "111111",
    "mobileOtp": "222222"
  }'
```

**Resend OTP**
```bash
curl -X POST http://localhost:8080/api/v1/auth/resend-otp \
  -H "Content-Type: application/json" \
  -d '{
    "signupId": "PUT_SIGNUP_ID_HERE"
  }'
```

**Signin**
```bash
curl -X POST http://localhost:8080/api/v1/auth/signin \
  -H "Content-Type: application/json" \
  -d '{
    "identifier": "john@example.com",
    "password": "Password123"
  }'
```

**Dashboard (JWT protected)**
```bash
curl http://localhost:8080/api/v1/dashboard \
  -H "Authorization: Bearer <JWT_TOKEN>"
```
