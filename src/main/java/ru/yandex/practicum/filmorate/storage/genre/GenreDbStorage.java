package ru.yandex.practicum.filmorate.storage.genre;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Genre;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class GenreDbStorage {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Genre> mapper = (rs, rowNum) ->
            new Genre(
                    rs.getInt("id"),
                    rs.getString("name")
            );

    public List<Genre> findAll() {
        String sql = "SELECT id, name FROM genres ORDER BY id";
        return jdbcTemplate.query(sql, mapper);
    }

    public Genre findById(int id) {
        String sql = "SELECT id, name FROM genres WHERE id = ?";

        return jdbcTemplate.query(sql, mapper, id)
                .stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Жанр с id " + id + " не найден"
                ));
    }
}