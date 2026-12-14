package com.guilhermemarx14.my_grana_2;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.guilhermemarx14.my_grana_2.category.Category;
import com.guilhermemarx14.my_grana_2.category.CategoryRepository;
import com.guilhermemarx14.my_grana_2.category.TipoCategoria;
import com.guilhermemarx14.my_grana_2.transaction.Transaction;
import com.guilhermemarx14.my_grana_2.transaction.TransactionRepository;

@Controller
public class HomeController {

	private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
	private static final DateTimeFormatter ROTULO_MES = DateTimeFormatter.ofPattern("MMM/yy", PT_BR);

	// A barra representa as despesas do mes; altura e o percentual (0-100) em relacao ao mes de maior
	// despesa. mes e a chave da URL (yyyy-MM).
	public record Barra(String rotulo, String mes, BigDecimal despesas, BigDecimal receitas, BigDecimal saldo,
			int quantidade, int altura) {
	}

	private final TransactionRepository transactionRepository;
	private final CategoryRepository categoryRepository;

	public HomeController(TransactionRepository transactionRepository, CategoryRepository categoryRepository) {
		this.transactionRepository = transactionRepository;
		this.categoryRepository = categoryRepository;
	}

	@GetMapping("/")
	public String home(Model model) {
		List<Transaction> transactions = transactionRepository.findAll();
		LocalDate hoje = LocalDate.now();
		List<Category> categorias = categoryRepository.findAll();
		BigDecimal receitas = receitas(transactions.stream().filter(t -> !t.ajusteAutomatico()).toList());
		BigDecimal despesas = despesas(transactions);

		model.addAttribute("barras", montarBarras(transactions, hoje));
		model.addAttribute("totalReceitas", receitas);
		model.addAttribute("totalDespesas", despesas);
		model.addAttribute("saldo", receitas.subtract(despesas));
		model.addAttribute("categoriasDespesa", categorias.stream()
				.filter(c -> c.tipo() == TipoCategoria.DESPESA).toList());
		model.addAttribute("categoriasReceita", categorias.stream()
				.filter(c -> c.tipo() == TipoCategoria.RECEITA).toList());
		model.addAttribute("hoje", hoje);
		return "index";
	}

	// Uma barra por mes que tenha transacoes, do mais antigo ao mais recente.
	private static List<Barra> montarBarras(List<Transaction> transactions, LocalDate hoje) {
		if (transactions.isEmpty()) {
			return List.of();
		}

		Map<YearMonth, List<Transaction>> porMes = transactions.stream()
				.collect(Collectors.groupingBy(
						t -> t.mesReferencia(hoje),
						TreeMap::new,
						Collectors.toList()));

		BigDecimal maiorDespesa = porMes.values().stream()
				.map(HomeController::despesas)
				.max(BigDecimal::compareTo)
				.orElse(BigDecimal.ZERO);

		return porMes.entrySet().stream()
				.map(e -> {
					BigDecimal despesas = despesas(e.getValue());
					BigDecimal receitas = receitas(e.getValue());
					return new Barra(rotulo(e.getKey()), e.getKey().toString(), despesas, receitas,
							receitas.subtract(despesas), e.getValue().size(), altura(despesas, maiorDespesa));
				})
				.toList();
	}

	private static int altura(BigDecimal despesas, BigDecimal maior) {
		if (despesas.signum() <= 0 || maior.signum() <= 0) {
			return 0;
		}
		int percentual = despesas.multiply(BigDecimal.valueOf(100)).divide(maior, 0, RoundingMode.HALF_UP).intValue();
		return Math.max(percentual, 1);
	}

	private static String rotulo(YearMonth mes) {
		String texto = mes.format(ROTULO_MES).replace(".", "");
		return texto.substring(0, 1).toUpperCase(PT_BR) + texto.substring(1);
	}

	static BigDecimal receitas(List<Transaction> transactions) {
		return transactions.stream()
				.filter(Transaction::isReceita)
				.map(Transaction::valor)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	static BigDecimal despesas(List<Transaction> transactions) {
		return transactions.stream()
				.filter(t -> !t.isReceita())
				.map(Transaction::valor)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
	}
}
