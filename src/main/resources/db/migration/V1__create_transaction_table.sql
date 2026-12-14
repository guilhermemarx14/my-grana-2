CREATE TABLE "transaction" (
    id                    INTEGER PRIMARY KEY AUTOINCREMENT,
    valor                 NUMERIC NOT NULL,
    parcela               INTEGER NOT NULL DEFAULT 1 CHECK (parcela >= 1),
    numero_total_parcelas INTEGER NOT NULL DEFAULT 1 CHECK (numero_total_parcelas >= 1),
    data_adicionada       TEXT    NOT NULL DEFAULT (date('now')),
    data_limite           TEXT,
    pago                  INTEGER NOT NULL DEFAULT 0 CHECK (pago IN (0, 1)),
    CHECK (parcela <= numero_total_parcelas)
);
