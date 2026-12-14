package com.guilhermemarx14.my_grana_2.transaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import org.junit.jupiter.api.Test;

import com.guilhermemarx14.my_grana_2.category.TipoCategoria;

class TransactionMonthTest {

	private Transaction transacao(LocalDate adicionada, LocalDate limite, boolean pago,
			LocalDate pagamento, TipoCategoria tipo) {
		return new Transaction(1, "Teste", BigDecimal.TEN, 1, 1, adicionada, limite, pago,
				pagamento, null, null, tipo, false);
	}

	@Test
	void pendentePassaParaMesAtualSomenteDepoisDaVirada() {
		Transaction despesa = transacao(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15),
				false, null, TipoCategoria.DESPESA);
		assertEquals(YearMonth.of(2026, 12), despesa.mesReferencia(LocalDate.of(2026, 12, 31)));
		assertEquals(YearMonth.of(2027, 1), despesa.mesReferencia(LocalDate.of(2027, 1, 1)));
		assertEquals(YearMonth.of(2027, 3), despesa.mesReferencia(LocalDate.of(2027, 3, 1)));
	}

	@Test
	void receitaSemVencimentoUsaMesDoCadastroEAcompanhaAVirada() {
		Transaction receita = transacao(LocalDate.of(2026, 1, 15), null, false, null, TipoCategoria.RECEITA);
		assertFalse(receita.isAtrasada(LocalDate.of(2026, 1, 31)));
		assertEquals(YearMonth.of(2026, 2), receita.mesReferencia(LocalDate.of(2026, 2, 1)));
		assertTrue(receita.isAtrasada(LocalDate.of(2026, 2, 1)));
	}

	@Test
	void pagoFicaNoMesDoPagamentoERegistroAntigoMantemMesOriginal() {
		LocalDate hoje = LocalDate.of(2027, 4, 1);
		Transaction pago = transacao(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 15),
				true, LocalDate.of(2026, 3, 2), TipoCategoria.DESPESA);
		Transaction antigo = transacao(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 15),
				true, null, TipoCategoria.DESPESA);
		assertEquals(YearMonth.of(2026, 3), pago.mesReferencia(hoje));
		assertEquals(YearMonth.of(2026, 1), antigo.mesReferencia(hoje));
	}

	@Test
	void pendenteFuturoPermaneceNoMesPrevisto() {
		Transaction receita = transacao(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 5, 15),
				false, null, TipoCategoria.RECEITA);
		assertEquals(YearMonth.of(2026, 5), receita.mesReferencia(LocalDate.of(2026, 2, 1)));
	}
}
