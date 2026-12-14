package com.guilhermemarx14.my_grana_2.transaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.YearMonth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.datasource.url=jdbc:sqlite:file:transaction-page-test?mode=memory&cache=shared",
		"spring.flyway.locations=classpath:db/migration,classpath:db/mock",
		"app.open-browser=false"
})
class TransactionPageTest {

	@Value("${local.server.port}")
	private int port;

	private final JdbcClient jdbc;
	private final TransactionRepository repository;

	@Autowired
	TransactionPageTest(JdbcClient jdbc, TransactionRepository repository) {
		this.jdbc = jdbc;
		this.repository = repository;
	}

	@Test
	@Transactional
	void recalculaAjustesSemDuplicarEInterrompeRepasseQuandoSaldoNaoEPositivo() {
		jdbc.sql("DELETE FROM \"transaction\"").update();
		YearMonth atual = YearMonth.now();
		jdbc.sql("""
				INSERT INTO "transaction" (descricao, valor, data_adicionada, pago, id_category)
				VALUES ('Entrada', 100.55, :anterior, 1, (SELECT id FROM categories WHERE nome = 'Ajuste' AND tipo = 'RECEITA')),
				       ('Despesa', 30.20, :atual, 0, NULL),
				       ('Futura', 90, :futura, 0, NULL),
				       ('Final', 10, :fim, 0, NULL)
				""")
				.param("anterior", atual.minusMonths(1).atDay(1).toString())
				.param("atual", atual.atDay(1).toString())
				.param("futura", atual.plusMonths(2).atDay(1).toString())
				.param("fim", atual.plusMonths(3).atDay(1).toString()).update();
		repository.recalcularAjustes();
		repository.recalcularAjustes();
		var ajustes = repository.findAll().stream().filter(Transaction::ajusteAutomatico).toList();
		assertEquals(3, ajustes.size());
		assertEquals("Ajuste", ajustes.getFirst().categoria());
		assertTrue(ajustes.getFirst().isReceita());
		assertEquals(atual.atDay(1), ajustes.getFirst().dataPagamento());
		assertEquals(new BigDecimal("100.55"), ajustes.getFirst().valor());
		assertEquals(new BigDecimal("70.35"), ajustes.get(1).valor());
		assertEquals(atual.plusMonths(2).atDay(1), ajustes.getLast().dataAdicionada());
		assertEquals(new BigDecimal("70.35"), ajustes.getLast().valor());
		assertFalse(repository.atualizar(ajustes.getFirst()));

		Transaction entrada = repository.findAll().stream().filter(t -> t.descricao().equals("Entrada")).findFirst().orElseThrow();
		assertTrue(repository.atualizar(new Transaction(entrada.id(), entrada.descricao(), new BigDecimal("30.20"),
				1, 1, entrada.dataAdicionada(), null, true, null, entrada.idCategory(), entrada.categoria(), entrada.tipo(), false)));
		var restantes = repository.findAll().stream().filter(Transaction::ajusteAutomatico).toList();
		assertEquals(1, restantes.size());
		assertEquals(ajustes.getFirst().id(), restantes.getFirst().id());
		assertEquals(0, new BigDecimal("30.20").compareTo(restantes.getFirst().valor()));
	}

	@Test
	void ajusteAutomaticoNaoPodeSerEditadoNaTelaNemPorPost() throws Exception {
		Transaction ajuste = repository.findAll().stream().filter(Transaction::ajusteAutomatico).findFirst().orElseThrow();
		String mes = YearMonth.from(ajuste.dataAdicionada()).toString();
		HttpRequest get = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/meses/" + mes)).build();
		String html = HttpClient.newHttpClient().send(get, HttpResponse.BodyHandlers.ofString()).body();
		assertTrue(html.contains("Saldo do mês anterior"));
		assertFalse(html.contains("/transactions/" + ajuste.id() + "/editar"));
		assertEquals(409, editar(ajuste.id(), "descricao=Teste&idCategory=" + ajuste.idCategory()
				+ "&valor=1&dataAdicionada=" + ajuste.dataAdicionada()).statusCode());
	}

	@Test
	void pizzaAgrupaDespesasDoMesSemIncluirReceitas() throws Exception {
		String mes = YearMonth.now().plusYears(10).toString();
		jdbc.sql("""
				INSERT INTO "transaction" (descricao, valor, data_adicionada, pago, id_category)
				VALUES ('Compra', 60, :data, 1, (SELECT min(id) FROM categories WHERE tipo = 'DESPESA')),
				       ('Pendente', 15, :data, 0, (SELECT min(id) FROM categories WHERE tipo = 'DESPESA')),
				       ('Avulsa', 25, :data, 0, NULL),
				       ('Salario', 500, :data, 1, (SELECT min(id) FROM categories WHERE tipo = 'RECEITA'))
				""").param("data", mes + "-01").update();
		HttpRequest get = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/meses/" + mes)).build();
		var resposta = HttpClient.newHttpClient().send(get, HttpResponse.BodyHandlers.ofString());
		assertEquals(200, resposta.statusCode());
		String legenda = resposta.body().split("class=\"legenda\"")[1].split("</div>")[0];
		assertEquals(2, legenda.split("class=\"fatia\"").length - 1);
		assertTrue(legenda.contains("R$ 75,00"));
		assertTrue(legenda.contains("75,0%"));
		assertTrue(legenda.contains("Sem categoria"));
		assertTrue(legenda.contains("25,0%"));
		assertTrue(resposta.body().contains("id=\"detalhes\" hidden"));
		assertTrue(resposta.body().contains("data-grupo=\"receitas\""));
	}

	@Test
	void editaSomenteAParcelaSelecionadaEMantemMesDoPagamento() throws Exception {
		jdbc.sql("""
				INSERT INTO "transaction" (descricao, valor, parcela, numero_total_parcelas, data_adicionada, pago, data_pagamento)
				VALUES ('Parcela teste', 100, 1, 2, '2025-01-01', 1, '2025-01-10'),
				       ('Parcela teste', 100, 2, 2, '2025-02-01', 0, NULL)
				""").update();
		var parcelas = repository.findAll().stream().filter(t -> t.descricao().equals("Parcela teste")).toList();
		long id = parcelas.getFirst().id();
		long receita = jdbc.sql("SELECT id FROM categories WHERE tipo = 'RECEITA' LIMIT 1").query(Long.class).single();
		HttpRequest get = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/meses/2025-01")).build();
		String html = HttpClient.newHttpClient().send(get, HttpResponse.BodyHandlers.ofString()).body();
		assertTrue(html.contains("data-url=\"/transactions/" + id + "/editar\""));
		assertTrue(html.contains("data-pago=\"true\""));

		String dados = "descricao=Corrigida&idCategory=" + receita + "&valor=42.35&dataAdicionada=2025-01-02";
		var resposta = editar(id, dados + "&dataLimite=2025-02-10&pago=true");
		assertEquals(302, resposta.statusCode());
		assertTrue(resposta.headers().firstValue("Location").orElseThrow().endsWith("/meses/2025-01"));
		Transaction editada = repository.findById(id).orElseThrow();
		assertEquals("Corrigida", editada.descricao());
		assertEquals("42.35", editada.valor().toPlainString());
		assertTrue(editada.isReceita());
		assertEquals(LocalDate.parse("2025-01-10"), editada.dataPagamento());
		assertEquals(LocalDate.parse("2025-01-02"), editada.dataAdicionada());
		assertEquals(LocalDate.parse("2025-02-10"), editada.dataLimite());
		assertEquals(1, editada.parcela());
		assertEquals(2, editada.numeroTotalParcelas());
		assertEquals(parcelas.getLast(), repository.findById(parcelas.getLast().id()).orElseThrow());

		assertEquals(400, editar(id, dados + "&dataLimite=2025-01-01").statusCode());
		assertEquals(editada, repository.findById(id).orElseThrow());
		var reaberta = editar(id, dados + "&dataLimite=");
		assertTrue(reaberta.headers().firstValue("Location").orElseThrow().endsWith("/meses/" + YearMonth.now()));
		Transaction pendente = repository.findById(id).orElseThrow();
		assertFalse(pendente.pago());
		assertNull(pendente.dataPagamento());
		assertNull(pendente.dataLimite());
		assertEquals(302, editar(id, dados + "&pago=true").statusCode());
		assertEquals(LocalDate.now(), repository.findById(id).orElseThrow().dataPagamento());
	}

	private HttpResponse<String> editar(long id, String dados) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/transactions/" + id + "/editar"))
				.header("Content-Type", "application/x-www-form-urlencoded")
				.POST(HttpRequest.BodyPublishers.ofString(dados)).build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
	}

	@Test
	void pendenteApareceNoMesAtualEAoPagarMantemDataOriginal() throws Exception {
		LocalDate hoje = LocalDate.now();
		LocalDate vencimento = hoje.minusMonths(2).withDayOfMonth(10);
		jdbc.sql("""
				INSERT INTO "transaction" (descricao, valor, data_adicionada, data_limite, pago)
				VALUES ('Despesa atrasada teste', 100, :data, :data, 0)
				""").param("data", vencimento.toString()).update();
		Transaction transacao = repository.findAll().stream()
				.filter(t -> t.descricao().equals("Despesa atrasada teste"))
				.findFirst().orElseThrow();

		HttpClient client = HttpClient.newHttpClient();
		String base = "http://localhost:" + port;
		String mesAtual = YearMonth.from(hoje).toString();
		HttpRequest get = HttpRequest.newBuilder(URI.create(base + "/meses/" + mesAtual)).GET().build();
		HttpResponse<String> pagina = client.send(get, HttpResponse.BodyHandlers.ofString());
		assertEquals(200, pagina.statusCode());
		assertTrue(pagina.body().contains("Despesa atrasada teste"));
		assertTrue(pagina.body().contains("Marcar como pago"));
		assertTrue(repository.findByMes(YearMonth.from(vencimento), hoje).stream()
				.noneMatch(t -> t.id() == transacao.id()));

		HttpRequest pagar = HttpRequest.newBuilder(URI.create(base + "/transactions/" + transacao.id() + "/pagar"))
				.POST(HttpRequest.BodyPublishers.noBody()).build();
		assertEquals(302, client.send(pagar, HttpResponse.BodyHandlers.ofString()).statusCode());
		Transaction quitada = repository.findByMes(YearMonth.from(hoje), hoje.plusMonths(2)).stream()
				.filter(t -> t.id() == transacao.id()).findFirst().orElseThrow();
		assertTrue(quitada.pago());
		assertEquals(hoje, quitada.dataPagamento());
		assertEquals(vencimento, quitada.dataLimite());
		assertFalse(quitada.isAtrasada(hoje));
		assertEquals(409, client.send(pagar, HttpResponse.BodyHandlers.ofString()).statusCode());
	}
}
