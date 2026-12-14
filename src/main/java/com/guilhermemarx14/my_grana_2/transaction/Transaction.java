package com.guilhermemarx14.my_grana_2.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import com.guilhermemarx14.my_grana_2.category.TipoCategoria;

// valor e sempre positivo; se e receita ou despesa vem da categoria (sem categoria conta como despesa).
public record Transaction(
		long id,
		String descricao,
		BigDecimal valor,
		int parcela,
		int numeroTotalParcelas,
		LocalDate dataAdicionada,
		LocalDate dataLimite,
		boolean pago,
		LocalDate dataPagamento,
		Long idCategory,
		String categoria,
		TipoCategoria tipo,
		boolean ajusteAutomatico) {

	public boolean isReceita() {
		return tipo == TipoCategoria.RECEITA;
	}

	public String grupoMensal() {
		return isReceita() ? "receitas" : idCategory == null ? "sem-categoria" : "categoria-" + idCategory;
	}

	// Despesas aparecem negativas e receitas positivas
	public BigDecimal valorAssinado() {
		return isReceita() ? valor : valor.negate();
	}

	public boolean isAtrasada(LocalDate hoje) {
		return !pago && (dataLimite != null
				? dataLimite.isBefore(hoje)
				: YearMonth.from(dataAdicionada).isBefore(YearMonth.from(hoje)));
	}

	public YearMonth mesReferencia(LocalDate hoje) {
		if (pago && dataPagamento != null) {
			return YearMonth.from(dataPagamento);
		}
		YearMonth mesOriginal = YearMonth.from(dataLimite != null ? dataLimite : dataAdicionada);
		YearMonth mesAtual = YearMonth.from(hoje);
		return !pago && mesOriginal.isBefore(mesAtual) ? mesAtual : mesOriginal;
	}
}
