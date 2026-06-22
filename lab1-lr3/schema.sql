-- Схема БД для ЛР3. Поднимается вручную:
--   psql -U postgres -d lab3 -f schema.sql
-- Имя базы (lab3), логин и пароль — на ваше усмотрение, прописываются
-- в config.properties (см. config.properties.example).
--
-- Все три таблицы данных ссылаются на users по login через внешний ключ —
-- это соответствует варианту «owner = username». login имеет UNIQUE-ограничение,
-- поэтому FK на текстовый столбец корректен.

CREATE TABLE IF NOT EXISTS users (
    id            BIGSERIAL PRIMARY KEY,
    login         VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(128) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS reagents (
    id             BIGSERIAL PRIMARY KEY,
    name           VARCHAR(128) NOT NULL,
    formula        VARCHAR(32),
    cas            VARCHAR(32),
    hazard_class   VARCHAR(32),
    owner_username VARCHAR(64)  NOT NULL REFERENCES users(login),
    created_at     TIMESTAMPTZ  NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL
);

CREATE TABLE IF NOT EXISTS reagent_batches (
    id               BIGSERIAL PRIMARY KEY,
    reagent_id       BIGINT       NOT NULL REFERENCES reagents(id),
    label            VARCHAR(64)  NOT NULL,
    quantity_current DOUBLE PRECISION NOT NULL CHECK (quantity_current >= 0),
    unit             TEXT         NOT NULL CHECK (unit IN ('G', 'ML')),
    location         VARCHAR(64)  NOT NULL,
    expires_at       TIMESTAMPTZ,
    status           TEXT         NOT NULL CHECK (status IN ('ACTIVE', 'ARCHIVED')),
    owner_username   VARCHAR(64)  NOT NULL REFERENCES users(login),
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL
);

CREATE TABLE IF NOT EXISTS stock_moves (
    id             BIGSERIAL PRIMARY KEY,
    batch_id       BIGINT       NOT NULL REFERENCES reagent_batches(id),
    type           TEXT         NOT NULL CHECK (type IN ('IN', 'OUT', 'DISCARD')),
    quantity       DOUBLE PRECISION NOT NULL CHECK (quantity > 0),
    unit           TEXT         NOT NULL CHECK (unit IN ('G', 'ML')),
    reason         VARCHAR(128),
    owner_username VARCHAR(64)  NOT NULL REFERENCES users(login),
    moved_at       TIMESTAMPTZ  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL
);
