package com.guilhermemarx14.my_grana_2.transaction;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.guilhermemarx14.my_grana_2.category.TipoCategoria;

@Repository
public class TransactionRepository {

	private static final String SELECT = """
			SELECT t.id, t.descricao, t.valor, t.parcela, t.numero_total_parcelas,
			       t.data_adicionada, t.data_limite, t.pago, t.data_pagamento, t.id_category,
			       c.nome AS categoria, COALESCE(c.tipo, 'DESPESA') AS tipo, t.ajuste_automatico
			FROM "transaction" t
			LEFT JOIN categories c ON c.id = t.id_category
			""";

	private final JdbcClient jdbcClient;

	public TransactionRepository(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	public List<Transaction> findAll() {
		return jdbcClient
				.sql(SELECT + " ORDER BY t.data_limite, t.id")
				.query(TransactionRepository::map)
				.list();
	}

	public List<Transaction> findByMes(YearMonth mes, LocalDate hoje) {
		return findAll().stream()
				.filter(t -> t.mesReferencia(hoje).equals(mes))
				.toList();
	}

	public Optional<Transaction> findById(long id) {
		return jdbcClient.sql(SELECT + " WHERE t.id = :id")
				.param("id", id)
				.query(TransactionRepository::map)
				.optional();
	}

	@Transactional
	public boolean atualizar(Transaction t) {
		boolean atualizado = jdbcClient.sql("""
				UPDATE "transaction"
				SET descricao = :descricao, valor = :valor, id_category = :categoria,
				    data_adicionada = :adicionada, data_limite = :limite,
				    pago = :pago, data_pagamento = :pagamento
				WHERE id = :id AND ajuste_automatico = 0
				""")
				.param("descricao", t.descricao())
				.param("valor", t.valor())
				.param("categoria", t.idCategory())
				.param("adicionada", t.dataAdicionada().toString())
				.param("limite", t.dataLimite() == null ? null : t.dataLimite().toString(), Types.VARCHAR)
				.param("pago", t.pago() ? 1 : 0)
				.param("pagamento", t.dataPagamento() == null ? null : t.dataPagamento().toString(), Types.VARCHAR)
				.param("id", t.id())
				.update() == 1;
		if (atualizado) {
			recalcularAjustes();
		}
		return atualizado;
	}

	@Transactional
	public boolean marcarPago(long id, LocalDate dataPagamento) {
		boolean atualizado = jdbcClient
				.sql("UPDATE \"transaction\" SET pago = 1, data_pagamento = :data WHERE id = :id AND pago = 0 AND ajuste_automatico = 0")
				.param("data", dataPagamento.toString())
				.param("id", id)
				.update() == 1;
		if (atualizado) {
			recalcularAjustes();
		}
		return atualizado;
	}

	@Transactional
	public void saveAll(List<Transaction> transactions) {
		for (Transaction t : transactions) {
			jdbcClient
					.sql("""
							INSERT INTO "transaction"
							    (descricao, valor, parcela, numero_total_parcelas, data_adicionada, data_limite,
							     pago, data_pagamento, id_category)
							VALUES (:descricao, :valor, :parcela, :total, :adicionada, :limite, :pago, :pagamento, :categoria)
							""")
					.param("descricao", t.descricao())
					.param("valor", t.valor())
					.param("parcela", t.parcela())
					.param("total", t.numeroTotalParcelas())
					.param("adicionada", t.dataAdicionada().toString())
					.param("limite", t.dataLimite() == null ? null : t.dataLimite().toString(), Types.VARCHAR)
					.param("pago", t.pago() ? 1 : 0)
					.param("pagamento", t.dataPagamento() == null ? null : t.dataPagamento().toString(), Types.VARCHAR)
					.param("categoria", t.idCategory(), Types.INTEGER)
					.update();
		}
		recalcularAjustes();
	}

	@EventListener(ApplicationReadyEvent.class)
	@Scheduled(cron = "0 0 0 1 * *")
	@Transactional
	public void recalcularAjustes() {
		LocalDate hoje = LocalDate.now();
		TreeMap<YearMonth, BigDecimal> movimentos = new TreeMap<>();
		Map<YearMonth, Transaction> existentes = new HashMap<>();
		for (Transaction t : findAll()) {
			if (t.ajusteAutomatico()) {
				existentes.put(YearMonth.from(t.dataAdicionada()), t);
			} else {
				movimentos.merge(t.mesReferencia(hoje), t.valorAssinado(), BigDecimal::add);
			}
		}

		// O ajuste anterior não é um novo ganho e não pode estender a projeção.
		movimentos.putIfAbsent(YearMonth.from(hoje), BigDecimal.ZERO);
		BigDecimal saldo = BigDecimal.ZERO;
		for (YearMonth mes = movimentos.firstKey(); mes.isBefore(movimentos.lastKey()); mes = mes.plusMonths(1)) {
			saldo = saldo.add(movimentos.getOrDefault(mes, BigDecimal.ZERO)).max(BigDecimal.ZERO);
			if (saldo.signum() > 0) {
				YearMonth destino = mes.plusMonths(1);
				salvarAjuste(destino, saldo, existentes.remove(destino));
			}
		}
		for (Transaction obsoleto : existentes.values()) {
			jdbcClient.sql("DELETE FROM \"transaction\" WHERE id = :id AND ajuste_automatico = 1")
					.param("id", obsoleto.id()).update();
		}
	}

	private void salvarAjuste(YearMonth destino, BigDecimal saldo, Transaction existente) {
		if (existente == null) {
			jdbcClient.sql("""
					INSERT INTO "transaction" (descricao, valor, data_adicionada, pago, data_pagamento, id_category, ajuste_automatico)
					VALUES ('Saldo do mês anterior', :valor, :data, 1, :data,
					        (SELECT id FROM categories WHERE nome = 'Ajuste' AND tipo = 'RECEITA'), 1)
					""")
					.param("valor", saldo)
					.param("data", destino.atDay(1).toString())
					.update();
		} else if (existente.valor().compareTo(saldo) != 0) {
			jdbcClient.sql("UPDATE \"transaction\" SET valor = :valor WHERE id = :id AND ajuste_automatico = 1")
					.param("valor", saldo)
					.param("id", existente.id())
					.update();
		}
	}

	private static Transaction map(ResultSet rs, int rowNum) throws SQLException {
		String dataLimite = rs.getString("data_limite");
		String dataPagamento = rs.getString("data_pagamento");
		long idCategory = rs.getLong("id_category");
		Long idCategoryOuNulo = rs.wasNull() ? null : idCategory;
		return new Transaction(
				rs.getLong("id"),
				rs.getString("descricao"),
				rs.getBigDecimal("valor"),
				rs.getInt("parcela"),
				rs.getInt("numero_total_parcelas"),
				LocalDate.parse(rs.getString("data_adicionada")),
				dataLimite == null ? null : LocalDate.parse(dataLimite),
				rs.getInt("pago") == 1,
				dataPagamento == null ? null : LocalDate.parse(dataPagamento),
				idCategoryOuNulo,
				rs.getString("categoria"),
				TipoCategoria.valueOf(rs.getString("tipo")),
				rs.getInt("ajuste_automatico") == 1);
	}
}
