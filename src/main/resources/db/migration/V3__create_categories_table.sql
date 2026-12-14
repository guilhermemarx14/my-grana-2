CREATE TABLE categories (
    id   INTEGER PRIMARY KEY AUTOINCREMENT,
    nome TEXT NOT NULL CHECK (length(trim(nome)) > 0),
    tipo TEXT NOT NULL CHECK (tipo IN ('DESPESA', 'RECEITA')),
    UNIQUE (nome, tipo)
);
