CREATE TEMP TABLE mock_categories (
    nome TEXT NOT NULL,
    tipo TEXT NOT NULL,
    id INTEGER NOT NULL,
    PRIMARY KEY (nome, tipo)
);

INSERT INTO mock_categories (nome, tipo, id)
SELECT nomes.nome, nomes.tipo,
       (SELECT c.id FROM categories c WHERE c.nome = nomes.nome AND c.tipo = nomes.tipo)
FROM (
    SELECT 'Moradia' AS nome, 'DESPESA' AS tipo
    UNION ALL SELECT 'Alimentação', 'DESPESA'
    UNION ALL SELECT 'Transporte', 'DESPESA'
    UNION ALL SELECT 'Educação', 'DESPESA'
    UNION ALL SELECT 'Outros', 'DESPESA'
    UNION ALL SELECT 'Salário', 'RECEITA'
) nomes;

WITH RECURSIVE n(i) AS (
    SELECT 0 UNION ALL SELECT i + 1 FROM n WHERE i < 10
),
series(descricao, categoria, tipo, valor, inicio, dia, quantidade, total_parcelas) AS (
    VALUES
        ('Salário',      'Salário',     'RECEITA', 6000.00, '2026-01-01', 5,  11, 1),
        ('Aluguel',      'Moradia',     'DESPESA', 1500.00, '2026-01-01', 10, 11, 1),
        ('Supermercado', 'Alimentação', 'DESPESA',  700.00, '2026-01-01', 12, 11, 1),
        ('Transporte',   'Transporte',  'DESPESA',  300.00, '2026-01-01', 15, 11, 1),
        ('Notebook',     'Outros',      'DESPESA',  450.00, '2026-03-01', 15, 6,  6),
        ('Geladeira',    'Moradia',     'DESPESA',  320.90, '2026-01-01', 18, 10, 10),
        ('Curso',        'Educação',    'DESPESA',   99.90, '2026-02-01', 25, 10, 10),
        ('Celular',      'Outros',      'DESPESA',  275.00, '2026-04-01', 22, 8,  8)
)
INSERT INTO "transaction" (descricao, valor, parcela, numero_total_parcelas,
                           data_adicionada, data_limite, pago, id_category)
SELECT s.descricao, s.valor,
       CASE WHEN s.total_parcelas = 1 THEN 1 ELSE n.i + 1 END,
       s.total_parcelas,
       date(s.inicio, '+' || n.i || ' months'),
       date(s.inicio, '+' || n.i || ' months', '+' || (s.dia - 1) || ' days'),
       1, c.id
FROM series s
JOIN n ON n.i < s.quantidade
JOIN mock_categories c ON c.nome = s.categoria AND c.tipo = s.tipo;

DROP TABLE mock_categories;
