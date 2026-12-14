INSERT INTO categories (nome, tipo) VALUES ('Ajuste', 'RECEITA')
ON CONFLICT (nome, tipo) DO NOTHING;

ALTER TABLE "transaction" ADD COLUMN ajuste_automatico INTEGER NOT NULL DEFAULT 0
    CHECK (ajuste_automatico IN (0, 1));

CREATE UNIQUE INDEX idx_ajuste_mensal ON "transaction" (substr(data_adicionada, 1, 7))
    WHERE ajuste_automatico = 1;
