package com.guilhermemarx14.my_grana_2.transaction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import com.guilhermemarx14.my_grana_2.category.Category;
import com.guilhermemarx14.my_grana_2.category.CategoryRepository;

@Controller
public class TransactionController {

	private static final int MAX_PARCELAS = 12;

	private final TransactionRepository transactionRepository;
	private final CategoryRepository categoryRepository;

	public TransactionController(TransactionRepository transactionRepository, CategoryRepository categoryRepository) {
		this.transactionRepository = transactionRepository;
		this.categoryRepository = categoryRepository;
	}

	// O valor total e dividido em N parcelas mensais (1..N); a primeira absorve os centavos que sobram.
	// Somente a primeira parcela pode nascer paga. Receita ou despesa vem da categoria escolhida.
	@PostMapping("/transactions")
	public String criar(
			@RequestParam("idCategory") long idCategory,
			@RequestParam("descricao") String descricao,
			@RequestParam("valorTotal") BigDecimal valorTotal,
			@RequestParam(name = "numeroTotalParcelas", defaultValue = "1") int numeroTotalParcelas,
			@RequestParam("dataAdicionada") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataAdicionada,
			@RequestParam(name = "dataLimite", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataLimite,
			@RequestParam(name = "pago", defaultValue = "false") boolean pago) {

		Category categoria = validarDados(idCategory, descricao, dataAdicionada, dataLimite);
		if (numeroTotalParcelas < 1 || numeroTotalParcelas > MAX_PARCELAS) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"O número de parcelas deve estar entre 1 e " + MAX_PARCELAS);
		}
		BigDecimal total = valorTotal.setScale(2, RoundingMode.HALF_UP);
		BigDecimal valorParcela = total.divide(BigDecimal.valueOf(numeroTotalParcelas), 2, RoundingMode.DOWN);
		if (valorParcela.signum() <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"O valor total é pequeno demais para " + numeroTotalParcelas + " parcelas");
		}
		BigDecimal sobra = total.subtract(valorParcela.multiply(BigDecimal.valueOf(numeroTotalParcelas)));

		List<Transaction> parcelas = new ArrayList<>();
		LocalDate hoje = LocalDate.now();
		for (int i = 0; i < numeroTotalParcelas; i++) {
			parcelas.add(new Transaction(
					0,
					descricao.trim(),
					i == 0 ? valorParcela.add(sobra) : valorParcela,
					i + 1,
					numeroTotalParcelas,
					dataAdicionada.plusMonths(i),
					dataLimite == null ? null : dataLimite.plusMonths(i),
					pago && i == 0,
					pago && i == 0 ? hoje : null,
					categoria.id(),
					categoria.nome(),
					categoria.tipo(), false));
		}
		transactionRepository.saveAll(parcelas);
		return "redirect:/";
	}

	@PostMapping("/transactions/{id}/editar")
	public String editar(
			@PathVariable("id") long id,
			@RequestParam("idCategory") long idCategory,
			@RequestParam("descricao") String descricao,
			@RequestParam("valor") BigDecimal valor,
			@RequestParam("dataAdicionada") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataAdicionada,
			@RequestParam(name = "dataLimite", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataLimite,
			@RequestParam(name = "pago", defaultValue = "false") boolean pago) {
		Transaction original = transactionRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transação inexistente"));
		if (original.ajusteAutomatico()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "O ajuste de saldo é automático e não pode ser editado");
		}
		Category categoria = validarDados(idCategory, descricao, dataAdicionada, dataLimite);
		BigDecimal valorParcela = valor.setScale(2, RoundingMode.HALF_UP);
		if (valorParcela.signum() <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O valor da parcela deve ser positivo");
		}

		LocalDate hoje = LocalDate.now();
		LocalDate pagamento = original.pago() ? original.dataPagamento() : hoje;
		Transaction editada = new Transaction(id, descricao.trim(), valorParcela,
				original.parcela(), original.numeroTotalParcelas(), dataAdicionada, dataLimite,
				pago, pago ? pagamento : null, categoria.id(), categoria.nome(), categoria.tipo(), false);
		if (!transactionRepository.atualizar(editada)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Transação inexistente");
		}
		return "redirect:/meses/" + editada.mesReferencia(hoje);
	}

	private Category validarDados(long idCategory, String descricao, LocalDate dataAdicionada, LocalDate dataLimite) {
		if (descricao.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A descrição é obrigatória");
		}
		if (dataLimite != null && dataLimite.isBefore(dataAdicionada)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"A data limite não pode ser anterior à data adicionada");
		}
		return categoryRepository.findById(idCategory)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Categoria inexistente"));
	}

	@PostMapping("/transactions/{id}/pagar")
	public String pagar(@PathVariable("id") long id) {
		LocalDate hoje = LocalDate.now();
		if (!transactionRepository.marcarPago(id, hoje)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Transação inexistente ou já paga");
		}
		return "redirect:/meses/" + YearMonth.from(hoje);
	}
}
