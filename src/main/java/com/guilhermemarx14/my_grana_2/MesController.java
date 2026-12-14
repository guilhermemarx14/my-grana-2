package com.guilhermemarx14.my_grana_2;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import com.guilhermemarx14.my_grana_2.category.CategoryRepository;
import com.guilhermemarx14.my_grana_2.transaction.Transaction;
import com.guilhermemarx14.my_grana_2.transaction.TransactionRepository;

@Controller
public class MesController {

	private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
	private static final DateTimeFormatter TITULO_MES = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PT_BR);

	private final TransactionRepository transactionRepository;
	private final CategoryRepository categoryRepository;

	public record Fatia(String grupo, String nome, BigDecimal valor, BigDecimal percentual) {
	}

	public MesController(TransactionRepository transactionRepository, CategoryRepository categoryRepository) {
		this.transactionRepository = transactionRepository;
		this.categoryRepository = categoryRepository;
	}

	@GetMapping("/meses/{mes}")
	public String mes(@PathVariable("mes") String mes, Model model) {
		YearMonth anoMes = parse(mes);
		LocalDate hoje = LocalDate.now();
		List<Transaction> transactions = transactionRepository.findByMes(anoMes, hoje);
		if (transactions.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Nenhuma transação em " + mes);
		}

		BigDecimal receitas = HomeController.receitas(transactions);
		BigDecimal despesas = HomeController.despesas(transactions);

		model.addAttribute("titulo", capitalizar(anoMes.format(TITULO_MES)));
		model.addAttribute("transactions", transactions);
		model.addAttribute("fatias", montarFatias(transactions, despesas));
		model.addAttribute("categorias", categoryRepository.findAll());
		model.addAttribute("totalReceitas", receitas);
		model.addAttribute("totalDespesas", despesas);
		model.addAttribute("saldo", receitas.subtract(despesas));
		model.addAttribute("hoje", hoje);
		return "mes";
	}

	private static List<Fatia> montarFatias(List<Transaction> transactions, BigDecimal despesas) {
		if (despesas.signum() == 0) {
			return List.of();
		}
		Map<String, List<Transaction>> grupos = transactions.stream()
				.filter(t -> !t.isReceita())
				.collect(Collectors.groupingBy(Transaction::grupoMensal));
		return grupos.entrySet().stream()
				.map(entry -> {
					String nome = entry.getValue().getFirst().categoria();
					BigDecimal valor = HomeController.despesas(entry.getValue());
					BigDecimal percentual = valor.movePointRight(2).divide(despesas, 1, RoundingMode.HALF_UP);
					return new Fatia(entry.getKey(), nome == null ? "Sem categoria" : nome, valor, percentual);
				})
				.sorted(java.util.Comparator.comparing(Fatia::valor).reversed().thenComparing(Fatia::nome))
				.toList();
	}

	private static YearMonth parse(String mes) {
		try {
			return YearMonth.parse(mes);
		} catch (DateTimeParseException e) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Mês inválido: " + mes);
		}
	}

	private static String capitalizar(String texto) {
		return texto.substring(0, 1).toUpperCase(PT_BR) + texto.substring(1);
	}
}
