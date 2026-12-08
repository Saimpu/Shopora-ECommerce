# ShopEase order management

## What is included

- Customer order history includes payment and refund state, shipment tracking, cancellation details, and the status timeline.
- The admin Orders screen provides server-paged search and filters, order statistics, status transitions, COD confirmation and collection, shipment tracking updates, cancellation, and refund queuing.
- Status changes create audit history. Customer email notices are queued and retried asynchronously.
- Stripe webhooks are signature-verified and event IDs are claimed once. Refund calls use a stable idempotency key and retry reconciliation.

## Database rollout

`V1__order_management.sql` is additive and creates only the order-management columns and tables. Existing orders receive one initial status-history row where none exists. Flyway is enabled with baseline version `0` so an existing ShopEase database runs the migration on the next normal Spring Boot startup. Back up the database and check Flyway's startup log before enabling order operations in production. No existing order, payment, product, or customer rows are deleted or rewritten by the migration.

The existing Hibernate `ddl-auto=update` setting is preserved. If operations require a controlled migration window, set `spring.flyway.enabled=false` only for the application deployment and apply the SQL through the normal reviewed database process before starting the new application version.

Rollback is forward-compatible: redeploy the previous application version and leave the additive columns and new tables in place. Do not drop the new objects as part of an application rollback. Use a database snapshot restore only if a database-level rollback is required.

## Required runtime configuration

Keep existing Stripe, mail, database, and application secrets in environment variables or the deployment secret store. The order flows use the existing Stripe API key, `STRIPE_WEBHOOK_SECRET`, and Spring Mail configuration. Set `APP_FRONTEND_URL` to the public ShopEase UI origin for order links in email. The Stripe endpoint should subscribe to `payment_intent.succeeded`, `payment_intent.payment_failed`, `payment_intent.canceled`, `refund.created`, `refund.updated`, `refund.failed`, and `charge.refunded`.

The existing application also expects `MAIL_USERNAME`, `MAIL_PASSWORD`, and `STRIPE_SECRET`. Use the existing PostgreSQL configuration without committing credentials. Never place these values in React/Vite variables.

Email dispatch and refund reconciliation run on the existing Spring process at a configurable interval:

```properties
shopease.order-jobs-delay-ms=30000
```

Do not expose Stripe or mail secrets in frontend configuration.

## Admin API

All `/api/admin/orders/**` endpoints require the existing `ADMIN` authority.

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/api/admin/orders` | Page and filter orders by search, order/payment/refund status, method, and date |
| `GET` | `/api/admin/orders/statistics` | Status, revenue, and refund totals |
| `GET` | `/api/admin/orders/{id}` | Order detail |
| `GET` | `/api/admin/orders/{id}/history` | Status audit history |
| `PATCH` | `/api/admin/orders/{id}/status` | Validated processing/delivery status change |
| `POST` | `/api/admin/orders/{id}/confirm-cod` | Confirm COD order before fulfillment |
| `POST` | `/api/admin/orders/{id}/confirm-cod-payment` | Record COD collection after delivery |
| `PATCH` | `/api/admin/orders/{id}/shipment` | Save carrier/tracking and move a processing order to shipped |
| `PATCH` | `/api/admin/orders/{id}/expected-delivery` | Change expected delivery date |
| `POST` | `/api/admin/orders/{id}/cancel` | Cancel an eligible unshipped order |
| `POST` | `/api/admin/orders/{id}/refund` | Queue a full refund for an eligible cancelled card order |
| `POST` | `/api/admin/orders/{id}/refund/retry` | Safely retry a failed refund with its original idempotency key |

Customers retain `/api/order/user`, and may inspect `/api/order/{id}`, `/tracking`, `/refund`, and `/history`, or cancel their own eligible order with `/api/order/cancel/{id}`. Customer endpoints verify ownership.

## Verification

Build the frontend and run backend tests from the project root:

```powershell
$byteBuddyAgent = "$env:USERPROFILE\.m2\repository\net\bytebuddy\byte-buddy-agent\1.14.18\byte-buddy-agent-1.14.18.jar"
cd backend
.\mvnw.cmd "-DargLine=-javaagent:$byteBuddyAgent" test
```

```powershell
cd UI
npm run build
```

Start the application in separate PowerShell windows from the project root:

```powershell
cd backend
$env:APP_FRONTEND_URL = "http://localhost:3000"
.\mvnw.cmd spring-boot:run
```

```powershell
cd UI
npm start
```

For local Stripe webhook testing, use a third window:

```powershell
stripe listen --forward-to VITE_API_BASE_URL/api/webhook/stripe
```

The Spring context test needs PostgreSQL and the configured application services. Admin order, refund, webhook, email-rendering and OAuth unit tests do not initiate Stripe, SMTP, or customer-data operations. The frontend currently has no dedicated test script; `npm run build` is its available automated check.
