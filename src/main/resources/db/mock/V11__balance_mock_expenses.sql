-- Com os mocks V6, V9 e V10, as despesas atingem 90% do salário mais o ajuste mensal.
-- Valores fixos para não usar lançamentos pessoais no cálculo dos mocks.
WITH despesas(data, descricao, categoria, valor) AS (
    VALUES
        ('2026-01-12', 'Material escolar',       'Educação',    381.60),
        ('2026-01-23', 'Passeio de férias',      'Lazer',       280.00),
        ('2026-02-09', 'Revisão do carro',       'Transporte',  749.95),
        ('2026-02-20', 'Hospedagem de carnaval', 'Lazer',       370.00),
        ('2026-03-10', 'Consulta odontológica',  'Saúde',       350.00),
        ('2026-03-24', 'Compras na feira',       'Alimentação', 298.20),
        ('2026-04-08', 'Reparo hidráulico',      'Moradia',     320.00),
        ('2026-04-21', 'Almoço em família',      'Alimentação', 180.60),
        ('2026-05-07', 'Presente de aniversário','Outros',      187.39),
        ('2026-05-22', 'Exames de rotina',       'Saúde',       250.00),
        ('2026-06-11', 'Roupas de inverno',      'Outros',      295.69),
        ('2026-06-26', 'Festa junina',           'Lazer',       140.00),
        ('2026-07-04', 'Passagens rodoviárias',  'Transporte',  267.95),
        ('2026-07-19', 'Parque aquático',        'Lazer',       190.00),
        ('2026-08-06', 'Curso de idiomas',       'Educação',    240.00),
        ('2026-08-18', 'Material de pintura',    'Moradia',     142.20),
        ('2026-09-08', 'Troca de pneus',         'Transporte',  680.00),
        ('2026-09-25', 'Consulta veterinária',   'Outros',      274.20),
        ('2026-10-14', 'Óculos de grau',         'Saúde',       562.45),
        ('2026-10-23', 'Ingressos para show',    'Lazer',       320.00),
        ('2026-11-13', 'Manutenção elétrica',    'Moradia',     485.60),
        ('2026-11-27', 'Cadeira de escritório',  'Moradia',     720.00)
)
INSERT INTO "transaction" (descricao, valor, data_adicionada, data_limite, pago, data_pagamento, id_category)
SELECT d.descricao, d.valor, d.data, d.data, 1, d.data, c.id
FROM despesas d
JOIN categories c ON c.nome = d.categoria AND c.tipo = 'DESPESA';
