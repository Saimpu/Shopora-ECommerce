-- The existing application creates a brand-new database schema with Hibernate
-- ddl-auto=update. Flyway runs before Hibernate, so keep this migration a no-op
-- on an empty database while upgrading an existing ShopEase schema additively.
DO $order_management$
BEGIN
    IF to_regclass('orders') IS NOT NULL THEN
        ALTER TABLE orders
            ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0,
            ADD COLUMN IF NOT EXISTS shipment_carrier VARCHAR(120),
            ADD COLUMN IF NOT EXISTS shipment_tracking_url VARCHAR(2048),
            ADD COLUMN IF NOT EXISTS shipment_date TIMESTAMP,
            ADD COLUMN IF NOT EXISTS actual_delivery_date TIMESTAMP,
            ADD COLUMN IF NOT EXISTS delivery_notes VARCHAR(1000),
            ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(500),
            ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMP,
            ADD COLUMN IF NOT EXISTS cod_confirmed_at TIMESTAMP,
            ADD COLUMN IF NOT EXISTS cod_confirmed_by VARCHAR(320),
            ADD COLUMN IF NOT EXISTS cod_payment_collected_at TIMESTAMP,
            ADD COLUMN IF NOT EXISTS cod_payment_collected_by VARCHAR(320);

        CREATE TABLE IF NOT EXISTS order_status_history (
            id UUID PRIMARY KEY,
            order_id UUID NOT NULL REFERENCES orders(id),
            previous_status VARCHAR(24),
            new_status VARCHAR(24) NOT NULL,
            changed_at TIMESTAMP NOT NULL,
            actor_email VARCHAR(320),
            note VARCHAR(500)
        );
        CREATE INDEX IF NOT EXISTS idx_order_status_history_order
            ON order_status_history(order_id, changed_at);

        INSERT INTO order_status_history (id, order_id, previous_status, new_status, changed_at, actor_email, note)
        SELECT md5('order-mgmt-v1:' || existing.id::text)::uuid, existing.id, NULL, existing.order_status,
               COALESCE(existing.order_date, CURRENT_TIMESTAMP), 'system',
               'Initial status recorded during order management rollout'
        FROM orders existing
        WHERE NOT EXISTS (
            SELECT 1 FROM order_status_history history WHERE history.order_id = existing.id
        );

        CREATE TABLE IF NOT EXISTS order_refund (
            id UUID PRIMARY KEY,
            order_id UUID NOT NULL UNIQUE REFERENCES orders(id),
            payment_intent_id VARCHAR(255),
            stripe_refund_id VARCHAR(255) UNIQUE,
            amount NUMERIC(19,2) NOT NULL,
            status VARCHAR(24) NOT NULL,
            reason VARCHAR(500),
            last_error VARCHAR(500),
            attempts INTEGER NOT NULL DEFAULT 0,
            created_at TIMESTAMP NOT NULL,
            updated_at TIMESTAMP NOT NULL,
            next_attempt_at TIMESTAMP,
            completed_at TIMESTAMP
        );
        CREATE INDEX IF NOT EXISTS idx_order_refund_status
            ON order_refund(status, next_attempt_at);

        CREATE TABLE IF NOT EXISTS processed_stripe_event (
            event_id VARCHAR(255) PRIMARY KEY,
            event_type VARCHAR(120) NOT NULL,
            processed_at TIMESTAMP NOT NULL
        );

        CREATE TABLE IF NOT EXISTS email_notification_outbox (
            id UUID PRIMARY KEY,
            order_id UUID NOT NULL REFERENCES orders(id),
            event_type VARCHAR(48) NOT NULL,
            dedupe_key VARCHAR(120) NOT NULL,
            recipient_email VARCHAR(320) NOT NULL,
            status VARCHAR(16) NOT NULL,
            attempts INTEGER NOT NULL DEFAULT 0,
            created_at TIMESTAMP NOT NULL,
            next_attempt_at TIMESTAMP NOT NULL,
            sent_at TIMESTAMP,
            last_error VARCHAR(500),
            CONSTRAINT uk_order_email_event UNIQUE(order_id, event_type, dedupe_key)
        );
        CREATE INDEX IF NOT EXISTS idx_email_outbox_due
            ON email_notification_outbox(status, next_attempt_at);
    END IF;
END $order_management$;
