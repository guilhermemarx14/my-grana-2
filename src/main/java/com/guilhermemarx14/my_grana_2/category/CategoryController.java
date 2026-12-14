package com.guilhermemarx14.my_grana_2.category;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class CategoryController {

	private final CategoryRepository categoryRepository;

	public CategoryController(CategoryRepository categoryRepository) {
		this.categoryRepository = categoryRepository;
	}

	@PostMapping("/categories")
	public String criar(@RequestParam(name = "nome", defaultValue = "") String nome,
			@RequestParam(name = "tipo", defaultValue = "") String tipo,
			RedirectAttributes redirectAttributes) {
		String nomeNormalizado = nome.strip();
		String erro = null;
		TipoCategoria tipoCategoria = null;

		if (nomeNormalizado.isBlank() || nomeNormalizado.length() > 120) {
			erro = "Informe um nome com até 120 caracteres.";
		} else {
			try {
				tipoCategoria = TipoCategoria.valueOf(tipo);
			} catch (IllegalArgumentException e) {
				erro = "Selecione um tipo válido.";
			}
		}

		if (erro == null && !categoryRepository.create(nomeNormalizado, tipoCategoria)) {
			erro = "Já existe uma categoria com esse nome e tipo.";
		}

		if (erro != null) {
			redirectAttributes.addFlashAttribute("erroCategoria", erro);
			redirectAttributes.addFlashAttribute("nomeCategoria", nome);
			redirectAttributes.addFlashAttribute("tipoCategoria", tipo);
		} else {
			redirectAttributes.addFlashAttribute("sucessoCategoria", "Categoria cadastrada com sucesso.");
		}
		return "redirect:/";
	}
}
