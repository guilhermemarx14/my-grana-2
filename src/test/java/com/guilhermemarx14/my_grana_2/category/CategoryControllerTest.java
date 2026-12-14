package com.guilhermemarx14.my_grana_2.category;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

class CategoryControllerTest {

	private SingleConnectionDataSource dataSource;
	private CategoryRepository repository;
	private CategoryController controller;

	@BeforeEach
	void setUp() {
		dataSource = new SingleConnectionDataSource("jdbc:sqlite::memory:", true);
		JdbcClient jdbc = JdbcClient.create(dataSource);
		jdbc.sql("""
				CREATE TABLE categories (
				    id INTEGER PRIMARY KEY,
				    nome TEXT NOT NULL,
				    tipo TEXT NOT NULL,
				    UNIQUE (nome, tipo)
				)
				""").update();
		repository = new CategoryRepository(jdbc);
		controller = new CategoryController(repository);
	}

	@AfterEach
	void tearDown() {
		dataSource.destroy();
	}

	@Test
	void criaCategoriasParaAmbosOsTipos() {
		RedirectAttributesModelMap flash = new RedirectAttributesModelMap();
		assertEquals("redirect:/", controller.criar("  Outros  ", "DESPESA", flash));
		assertTrue(flash.getFlashAttributes().containsKey("sucessoCategoria"));
		controller.criar("Outros", "RECEITA", new RedirectAttributesModelMap());

		assertEquals(2, repository.findAll().size());
		assertTrue(repository.findAll().stream().allMatch(c -> c.nome().equals("Outros")));
	}

	@Test
	void rejeitaDuplicataEPreservaDadosParaCorrecao() {
		controller.criar("Moradia", "DESPESA", new RedirectAttributesModelMap());
		RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

		controller.criar(" Moradia ", "DESPESA", flash);

		assertTrue(flash.getFlashAttributes().containsKey("erroCategoria"));
		assertEquals(" Moradia ", flash.getFlashAttributes().get("nomeCategoria"));
		assertEquals("DESPESA", flash.getFlashAttributes().get("tipoCategoria"));
		assertEquals(1, repository.findAll().size());
	}

	@Test
	void rejeitaNomeOuTipoInvalido() {
		RedirectAttributesModelMap nomeInvalido = new RedirectAttributesModelMap();
		controller.criar("   ", "DESPESA", nomeInvalido);
		RedirectAttributesModelMap tipoInvalido = new RedirectAttributesModelMap();
		controller.criar("Moradia", "INVALIDO", tipoInvalido);

		assertTrue(nomeInvalido.getFlashAttributes().containsKey("erroCategoria"));
		assertTrue(tipoInvalido.getFlashAttributes().containsKey("erroCategoria"));
		assertTrue(repository.findAll().isEmpty());
	}
}
