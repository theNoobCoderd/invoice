CREATE TABLE shop (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'MUR' CHECK (currency = 'MUR'),
    timezone VARCHAR(10) NOT NULL DEFAULT '+04:00' CHECK (timezone = '+04:00')
);
CREATE TABLE membership (
    user_id UUID PRIMARY KEY,
    shop_id UUID NOT NULL REFERENCES shop(id)
);
CREATE TABLE menu_item (
    id UUID PRIMARY KEY,
    shop_id UUID NOT NULL REFERENCES shop(id),
    name VARCHAR(120) NOT NULL,
    price NUMERIC(19,2) NOT NULL CHECK (price > 0 AND price <= 9999999.99),
    active BOOLEAN NOT NULL,
    version BIGINT NOT NULL
);
CREATE INDEX menu_shop_idx ON menu_item(shop_id);
CREATE TABLE sale (
    id UUID PRIMARY KEY,
    shop_id UUID NOT NULL REFERENCES shop(id),
    created_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    total NUMERIC(19,2) NOT NULL CHECK (total > 0),
    request_id UUID NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    status VARCHAR(12) NOT NULL CHECK (status IN ('COMPLETED', 'VOIDED')),
    void_reason VARCHAR(500),
    voided_by UUID,
    voided_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT unique_sale_request UNIQUE (shop_id, request_id),
    CONSTRAINT void_audit CHECK (
        (status = 'COMPLETED' AND void_reason IS NULL AND voided_by IS NULL AND voided_at IS NULL)
        OR (status = 'VOIDED' AND void_reason IS NOT NULL AND voided_by IS NOT NULL AND voided_at IS NOT NULL)
    )
);
CREATE INDEX sale_shop_date_idx ON sale(shop_id, created_at);
CREATE TABLE sale_line (
    id UUID PRIMARY KEY,
    sale_id UUID NOT NULL REFERENCES sale(id),
    item_id UUID NOT NULL REFERENCES menu_item(id),
    item_name VARCHAR(120) NOT NULL,
    unit_price NUMERIC(19,2) NOT NULL CHECK (unit_price > 0),
    quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 999),
    line_total NUMERIC(19,2) NOT NULL CHECK (line_total = unit_price * quantity),
    CONSTRAINT unique_sale_item UNIQUE(sale_id, item_id)
);
