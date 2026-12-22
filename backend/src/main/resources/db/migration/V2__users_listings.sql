CREATE TABLE users (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email           VARCHAR(254) NOT NULL UNIQUE,
    password_hash   VARCHAR(100) NOT NULL,
    full_name       VARCHAR(120) NOT NULL,
    phone           VARCHAR(30),
    role            VARCHAR(16)  NOT NULL CHECK (role IN ('CUSTOMER', 'AGENT', 'ADMIN')),
    commission_rate NUMERIC(5, 4) CHECK (commission_rate BETWEEN 0 AND 0.5),
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE listings (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    vin             VARCHAR(17)  NOT NULL UNIQUE,
    make            VARCHAR(40)  NOT NULL,
    model           VARCHAR(60)  NOT NULL,
    trim            VARCHAR(80),
    body_type       VARCHAR(20)  NOT NULL,
    fuel            VARCHAR(20)  NOT NULL,
    transmission    VARCHAR(20)  NOT NULL,
    drivetrain      VARCHAR(10)  NOT NULL,
    year            SMALLINT     NOT NULL CHECK (year BETWEEN 1950 AND 2100),
    mileage         INTEGER      NOT NULL CHECK (mileage >= 0),
    price           INTEGER      CHECK (price > 0),
    condition       VARCHAR(12)  NOT NULL,
    exterior_color  VARCHAR(30),
    interior_color  VARCHAR(30),
    engine          VARCHAR(80),
    horsepower      SMALLINT,
    mpg_city        SMALLINT,
    mpg_hwy         SMALLINT,
    seats           SMALLINT,
    owners          SMALLINT,
    accident_free   BOOLEAN,
    state           VARCHAR(2)   NOT NULL,
    city            VARCHAR(60)  NOT NULL,
    description     TEXT,
    features        TEXT[]       NOT NULL DEFAULT '{}',
    status          VARCHAR(12)  NOT NULL CHECK (status IN ('PENDING', 'PUBLISHED', 'RESERVED', 'SOLD', 'REJECTED', 'REMOVED')),
    rejection_reason VARCHAR(500),
    created_by      BIGINT REFERENCES users (id),
    published_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version         INTEGER      NOT NULL DEFAULT 0
);
CREATE INDEX idx_listings_status_published ON listings (status, published_at DESC);
CREATE INDEX idx_listings_make_model ON listings (make, model);
CREATE INDEX idx_listings_price ON listings (price);
CREATE INDEX idx_listings_year ON listings (year);
CREATE INDEX idx_listings_mileage ON listings (mileage);
CREATE INDEX idx_listings_created_by ON listings (created_by);

CREATE TABLE listing_photos (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    listing_id  BIGINT       NOT NULL REFERENCES listings (id) ON DELETE CASCADE,
    position    SMALLINT     NOT NULL,
    thumb_key   VARCHAR(200) NOT NULL,
    large_key   VARCHAR(200) NOT NULL
);
CREATE INDEX idx_listing_photos_listing ON listing_photos (listing_id, position);

-- Transactional outbox: written in the same transaction as any listing change, drained into Elasticsearch.
CREATE TABLE search_outbox (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    listing_id  BIGINT      NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
