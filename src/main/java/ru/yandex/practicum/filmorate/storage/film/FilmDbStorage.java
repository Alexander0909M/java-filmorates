package ru.yandex.practicum.filmorate.storage.film;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.storage.genre.GenreDbStorage;
import ru.yandex.practicum.filmorate.storage.mpa.MpaDbStorage;

import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

@Repository
@RequiredArgsConstructor
public class FilmDbStorage implements FilmStorage {

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;
    private final GenreDbStorage genreStorage;
    private final MpaDbStorage mpaStorage;

    private final String selectFilms = """
            SELECT f.id, f.name, f.description,
                   f.release_date, f.duration,
                   f.mpa_id, m.name AS mpa_name
            FROM films f
            LEFT JOIN mpa m ON f.mpa_id = m.id
            """;

    private final RowMapper<Film> mapper = (rs, rowNum) -> {
        Film film = new Film();

        film.setId(rs.getInt("id"));
        film.setName(rs.getString("name"));
        film.setDescription(rs.getString("description"));
        film.setReleaseDate(
                rs.getObject("release_date", LocalDate.class)
        );
        film.setDuration(rs.getInt("duration"));

        Integer mpaId = rs.getObject("mpa_id", Integer.class);

        if (mpaId != null) {
            film.setMpa(
                    new Mpa(mpaId, rs.getString("mpa_name"))
            );
        }

        return film;
    };

    @Override
    public List<Film> findAll() {
        return loadRelations(
                jdbcTemplate.query(
                        selectFilms + " ORDER BY f.id", mapper
                )
        );
    }

    @Override
    public Film findById(int id) {
        List<Film> films = loadRelations(
                jdbcTemplate.query(
                        selectFilms + " WHERE f.id = ?", mapper, id
                )
        );

        return films.isEmpty() ? null : films.getFirst();
    }

    @Override
    @Transactional
    public Film create(Film film) {
        Integer mpaId = validateMpa(film);
        List<Integer> genres = validateGenres(film);

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    """
                    INSERT INTO films
                    (name, description, release_date, duration, mpa_id)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    new String[]{"ID"}
            );

            statement.setString(1, film.getName());
            statement.setString(2, film.getDescription());
            statement.setObject(3, film.getReleaseDate());
            statement.setInt(4, film.getDuration());
            statement.setObject(5, mpaId);

            return statement;
        }, keyHolder);

        int id = keyHolder.getKey().intValue();

        saveGenres(id, genres);

        return findById(id);
    }

    @Override
    @Transactional
    public Film update(Film film) {
        if (findById(film.getId()) == null) {
            throw new NotFoundException(
                    "Фильм с id " + film.getId() + " не найден"
            );
        }

        Integer mpaId = validateMpa(film);
        List<Integer> genres = validateGenres(film);

        String sql = """
                UPDATE films
                SET name = ?, description = ?,
                    release_date = ?, duration = ?, mpa_id = ?
                WHERE id = ?
                """;

        int updated = jdbcTemplate.update(
                sql,
                film.getName(),
                film.getDescription(),
                film.getReleaseDate(),
                film.getDuration(),
                mpaId,
                film.getId()
        );

        if (updated == 0) {
            throw new NotFoundException(
                    "Фильм с id " + film.getId() + " не найден"
            );
        }

        saveGenres(film.getId(), genres);

        return findById(film.getId());
    }

    @Override
    public void addLike(int filmId, int userId) {
        String sql = """
                MERGE INTO likes (film_id, user_id)
                KEY(film_id, user_id)
                VALUES (?, ?)
                """;

        jdbcTemplate.update(sql, filmId, userId);
    }

    @Override
    public void removeLike(int filmId, int userId) {
        String sql = """
                DELETE FROM likes
                WHERE film_id = ? AND user_id = ?
                """;

        jdbcTemplate.update(sql, filmId, userId);
    }

    @Override
    public List<Film> findPopular(int count) {
        if (count < 0) {
            throw new ValidationException(
                    "Количество фильмов не может быть отрицательным"
            );
        }

        String sql = selectFilms + """
                ORDER BY (
                    SELECT COUNT(*)
                    FROM likes l
                    WHERE l.film_id = f.id
                ) DESC, f.id
                LIMIT ?
                """;

        return loadRelations(
                jdbcTemplate.query(sql, mapper, count)
        );
    }

    private Integer validateMpa(Film film) {
        return film.getMpa() == null
                ? null
                : mpaStorage.findById(film.getMpa().getId()).getId();
    }

    private List<Integer> validateGenres(Film film) {
        TreeSet<Integer> ids = new TreeSet<>();

        if (film.getGenres() != null) {
            for (Genre genre : film.getGenres()) {
                if (genre == null) {
                    throw new ValidationException(
                            "Жанр не может быть пустым"
                    );
                }

                ids.add(genre.getId());
            }
        }

        ids.forEach(genreStorage::findById);

        return List.copyOf(ids);
    }

    private void saveGenres(int filmId, List<Integer> genreIds) {
        jdbcTemplate.update(
                "DELETE FROM film_genres WHERE film_id = ?",
                filmId
        );

        for (int genreId : genreIds) {
            jdbcTemplate.update(
                    """
                    INSERT INTO film_genres (film_id, genre_id)
                    VALUES (?, ?)
                    """,
                    filmId,
                    genreId
            );
        }
    }

    private List<Film> loadRelations(List<Film> films) {
        if (films.isEmpty()) {
            return films;
        }

        Map<Integer, Film> byId = new LinkedHashMap<>();

        films.forEach(film -> byId.put(film.getId(), film));

        Map<String, Object> params = Map.of(
                "ids", byId.keySet()
        );

        namedJdbcTemplate.query("""
                SELECT fg.film_id, g.id, g.name
                FROM film_genres fg
                JOIN genres g ON g.id = fg.genre_id
                WHERE fg.film_id IN (:ids)
                ORDER BY fg.film_id, g.id
                """, params, rs -> {
            byId.get(rs.getInt("film_id"))
                    .getGenres()
                    .add(new Genre(
                            rs.getInt("id"),
                            rs.getString("name")
                    ));
        });

        namedJdbcTemplate.query("""
                SELECT film_id, user_id
                FROM likes
                WHERE film_id IN (:ids)
                """, params, rs -> {
            byId.get(rs.getInt("film_id"))
                    .getLikes()
                    .add(rs.getInt("user_id"));
        });

        return films;
    }
}