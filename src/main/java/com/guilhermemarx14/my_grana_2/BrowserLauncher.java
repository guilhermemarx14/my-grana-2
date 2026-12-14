package com.guilhermemarx14.my_grana_2;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class BrowserLauncher {

	private static final Logger log = LoggerFactory.getLogger(BrowserLauncher.class);

	private final Environment environment;
	private final boolean enabled;

	public BrowserLauncher(Environment environment, @Value("${app.open-browser:true}") boolean enabled) {
		this.environment = environment;
		this.enabled = enabled;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void openBrowser() {
		// Só existe quando há servidor web real (não em testes com ambiente mock)
		String port = environment.getProperty("local.server.port");
		if (!enabled || port == null) {
			return;
		}
		String url = "http://localhost:" + port;
		try {
			new ProcessBuilder(command(url)).start();
		} catch (IOException e) {
			log.warn("Não foi possível abrir o navegador automaticamente. Acesse {}", url, e);
		}
	}

	private static List<String> command(String url) {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		if (os.contains("win")) {
			return List.of("rundll32", "url.dll,FileProtocolHandler", url);
		}
		if (os.contains("mac")) {
			return List.of("open", url);
		}
		return List.of("xdg-open", url);
	}
}
