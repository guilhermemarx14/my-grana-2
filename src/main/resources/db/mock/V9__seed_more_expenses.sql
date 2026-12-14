WITH RECURSIVE meses(mes) AS (
    SELECT 1 UNION ALL SELECT mes + 1 FROM meses WHERE mes < 11
),
despesas(descricao, categoria, dia, valor_base, variacao) AS (
    VALUES
        ('Padaria',             'Alimentação',  3,  32.50,  3.25),
        ('Energia elétrica',    'Moradia',      6, 145.00, 12.50),
        ('Farmácia',            'Saúde',        8,  58.90,  8.75),
        ('Combustível',         'Transporte',  11, 180.00, 15.00),
        ('Cinema',              'Lazer',       13,  42.00,  6.00),
        ('Internet',            'Moradia',     16, 109.90,  0.00),
        ('Livros',              'Educação',    19,  49.90,  9.50),
        ('Restaurante',         'Alimentação', 21,  85.00, 11.25),
        ('Produtos de limpeza', 'Outros',      24,  45.90,  4.50),
        ('Academia',            'Saúde',       27, 119.90,  0.00)
),
lancamentos AS (
    SELECT d.descricao, c.id AS id_category,
           round(d.valor_base + ((m.mes + d.dia) % 5) * d.variacao, 2) AS valor,
           printf('2026-%02d-%02d', m.mes, d.dia) AS data
    FROM meses m
    CROSS JOIN despesas d
    JOIN categories c ON c.nome = d.categoria AND c.tipo = 'DESPESA'
)
INSERT INTO "transaction" (descricao, valor, data_adicionada, data_limite, pago, data_pagamento, id_category)
SELECT descricao, valor, data, data, 1, data, id_category
FROM lancamentos;
