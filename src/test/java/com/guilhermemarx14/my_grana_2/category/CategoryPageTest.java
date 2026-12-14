package com.guilhermemarx14.my_grana_2.category;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.datasource.url=jdbc:sqlite:file:category-page-test?mode=memory&cache=shared",
		"spring.flyway.locations=classpath:db/migration",
		"app.open-browser=false"
})
class CategoryPageTest {

	@Value("${local.server.port}")
	private int port;

	@Test
	void cadastraEExibeErroParaCategoriaDuplicada() throws Exception {
		HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
		URI home = URI.create("http://localhost:" + port + "/");
		URI categories = URI.create("http://localhost:" + port + "/categories");
		HttpRequest post = HttpRequest.newBuilder(categories)
				.header("Content-Type", "application/x-www-form-urlencoded")
				.POST(HttpRequest.BodyPublishers.ofString("nome=Teste+novo&tipo=DESPESA"))
				.build();
		HttpRequest get = HttpRequest.newBuilder(home).GET().build();

		assertEquals(302, client.send(post, HttpResponse.BodyHandlers.ofString()).statusCode());
		HttpResponse<String> pagina = client.send(get, HttpResponse.BodyHandlers.ofString());
		assertEquals(200, pagina.statusCode());
		assertTrue(pagina.body().contains("Categoria cadastrada com sucesso."));
		assertTrue(pagina.body().contains("Teste novo"));

		assertEquals(302, client.send(post, HttpResponse.BodyHandlers.ofString()).statusCode());
		pagina = client.send(get, HttpResponse.BodyHandlers.ofString());
		assertEquals(200, pagina.statusCode());
		assertTrue(pagina.body().contains("Já existe uma categoria com esse nome e tipo."));
		assertTrue(pagina.body().contains("modal-categoria').showModal()"));
	}
}
