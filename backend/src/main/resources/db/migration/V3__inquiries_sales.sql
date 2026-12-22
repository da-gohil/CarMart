CREATE TABLE inquiries (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    listing_id  BIGINT        NOT NULL REFERENCES listings (id),
    customer_id BIGINT        REFERENCES users (id),
    name        VARCHAR(120)  NOT NULL,
    email       VARCHAR(254)  NOT NULL,
    phone       VARCHAR(30),
    message     VARCHAR(2000) NOT NULL,
    status      VARCHAR(12)   NOT NULL CHECK (status IN ('NEW', 'CONTACTED', 'SOLD', 'CLOSED')),
    agent_id    BIGINT        REFERENCES users (id),
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_inquiries_status_agent ON inquiries (status, agent_id);
CREATE INDEX idx_inquiries_customer ON inquiries (customer_id);
CREATE INDEX idx_inquiries_listing ON inquiries (listing_id);

CREATE TABLE inquiry_replies (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    inquiry_id  BIGINT        NOT NULL REFERENCES inquiries (id) ON DELETE CASCADE,
    author_id   BIGINT        NOT NULL REFERENCES users (id),
    body        VARCHAR(2000) NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_inquiry_replies_inquiry ON inquiry_replies (inquiry_id, created_at);

CREATE TABLE sales (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    listing_id        BIGINT         NOT NULL UNIQUE REFERENCES listings (id),
    inquiry_id        BIGINT         NOT NULL REFERENCES inquiries (id),
    agent_id          BIGINT         NOT NULL REFERENCES users (id),
    sale_price        INTEGER        NOT NULL CHECK (sale_price > 0),
    commission_rate   NUMERIC(5, 4)  NOT NULL,
    commission_amount NUMERIC(12, 2) NOT NULL,
    sold_at           TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_sales_agent_sold ON sales (agent_id, sold_at DESC);
