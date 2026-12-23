--liquibase formatted sql

--changeset price-service:001-create-prices
CREATE TABLE prices
(
    id         UUID PRIMARY KEY,
    symbol     VARCHAR(20)    NOT NULL,
    price      NUMERIC(20, 8) NOT NULL,
    close_time TIMESTAMPTZ    NOT NULL,
    fetched_at TIMESTAMPTZ    NOT NULL,
    CONSTRAINT uq_prices_symbol_close_time UNIQUE (symbol, close_time)
);
