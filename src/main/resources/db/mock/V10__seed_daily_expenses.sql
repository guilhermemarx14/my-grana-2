WITH RECURSIVE meses(inicio) AS (
    SELECT '2026-01-01'
    UNION ALL
    SELECT date(inicio, '+1 month') FROM meses WHERE inicio < '2026-11-01'
),
repeticoes(i) AS (VALUES (0), (1), (2), (3), (4)),
despesas(ordem, descricao, categoria, centavos) AS (
    VALUES
        ( 0, 'Café expresso',        'Alimentação',  350),
        ( 1, 'Passagem de ônibus',   'Transporte',   500),
        ( 2, 'Pão de queijo',        'Alimentação',  400),
        ( 3, 'Impressão de textos',  'Educação',     250),
        ( 4, 'Hortifruti',           'Alimentação', 1200),
        ( 5, 'Estacionamento',       'Transporte',   800),
        ( 6, 'Lavanderia',           'Moradia',     1200),
        ( 7, 'Sorvete',              'Lazer',        600),
        ( 8, 'Produtos de higiene',  'Saúde',        750),
        ( 9, 'Marmita',              'Alimentação', 1600),
        (10, 'Passagem de metrô',    'Transporte',   500),
        (11, 'Material de estudo',   'Educação',     450),
        (12, 'Suco natural',         'Alimentação',  650),
        (13, 'Itens de papelaria',   'Outros',       350),
        (14, 'Passeio de bicicleta', 'Lazer',        850),
        (15, 'Água mineral',         'Alimentação',  250),
        (16, 'Utensílios de casa',   'Moradia',      900),
        (17, 'Lanche da tarde',      'Alimentação',  800),
        (18, 'Corrida por aplicativo','Transporte', 1100),
        (19, 'Petiscos para pet',    'Outros',       550)
),
lancamentos AS (
    SELECT d.descricao, c.id AS id_category,
           (d.centavos + (d.ordem * 73 + r.i * 137 + strftime('%m', m.inicio) * 53) % 400) / 100.0 AS valor,
           date(m.inicio, printf('+%d days', (20 * r.i + d.ordem)
                * strftime('%d', m.inicio, '+1 month', '-1 day') / 100)) AS data
    FROM meses m
    CROSS JOIN repeticoes r
    CROSS JOIN despesas d
    JOIN categories c ON c.nome = d.categoria AND c.tipo = 'DESPESA'
)
INSERT INTO "transaction" (descricao, valor, data_adicionada, data_limite, pago, data_pagamento, id_category)
SELECT descricao, valor, data, data, 1, data, id_category
FROM lancamentos;
