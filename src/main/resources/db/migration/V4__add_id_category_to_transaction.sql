-- Opcional: transacoes existentes ficam sem categoria. Se a categoria for apagada, a transacao e mantida.
ALTER TABLE "transaction"
    ADD COLUMN id_category INTEGER REFERENCES categories (id) ON DELETE SET NULL;

CREATE INDEX idx_transaction_id_category ON "transaction" (id_category);
