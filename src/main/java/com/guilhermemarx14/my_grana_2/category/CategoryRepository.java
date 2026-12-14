package com.guilhermemarx14.my_grana_2.category;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CategoryRepository {

	private final JdbcClient jdbcClient;

	public CategoryRepository(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	public List<Category> findAll() {
		return jdbcClient
				.sql("SELECT id, nome, tipo FROM categories ORDER BY nome")
				.query(CategoryRepository::map)
				.list();
	}

	public Optional<Category> findById(long id) {
		return jdbcClient
				.sql("SELECT id, nome, tipo FROM categories WHERE id = :id")
				.param("id", id)
				.query(CategoryRepository::map)
				.optional();
	}

	public boolean create(String nome, TipoCategoria tipo) {
		return jdbcClient
				.sql("INSERT INTO categories (nome, tipo) VALUES (:nome, :tipo) ON CONFLICT (nome, tipo) DO NOTHING")
				.param("nome", nome)
				.param("tipo", tipo.name())
				.update() == 1;
	}

	private static Category map(ResultSet rs, int rowNum) throws SQLException {
		return new Category(rs.getLong("id"), rs.getString("nome"), TipoCategoria.valueOf(rs.getString("tipo")));
	}
}
