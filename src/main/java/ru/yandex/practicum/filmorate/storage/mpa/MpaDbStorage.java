package ru.yandex.practicum.filmorate.storage.mpa;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Mpa;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class MpaDbStorage {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Mpa> mapper = (rs, rowNum) ->
            new Mpa(
                    rs.getInt("id"),
                    rs.getString("name")
            );

    public List<Mpa> findAll() {
        String sql = "SELECT id, name FROM mpa ORDER BY id";
        return jdbcTemplate.query(sql, mapper);
    }

    public Mpa findById(int id) {
        String sql = "SELECT id, name FROM mpa WHERE id = ?";

        return jdbcTemplate.query(sql, mapper, id)
                .stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Рейтинг с id " + id + " не найден"
                ));
    }
}