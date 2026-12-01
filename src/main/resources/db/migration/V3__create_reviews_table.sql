CREATE TABLE reviews (
    id BIGSERIAL PRIMARY KEY,
    destination_id BIGINT NOT NULL REFERENCES destinations(id) ON DELETE CASCADE,
    author_name VARCHAR(255) NOT NULL,
    author_photo_url VARCHAR(500),
    comment VARCHAR(1000) NOT NULL,
    rating SMALLINT CHECK (rating BETWEEN 1 AND 5),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_reviews_destination_created_at ON reviews (destination_id, created_at DESC);
