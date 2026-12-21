package ru.yandex.practicum.filmorate.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;
import ru.yandex.practicum.filmorate.validator.FilmValidator;

import java.util.List;

@Service
public class FilmService {

    private final FilmStorage filmStorage;
    private final UserStorage userStorage;

    public FilmService(
            @Qualifier("filmDbStorage") FilmStorage filmStorage,
            @Qualifier("userDbStorage") UserStorage userStorage
    ) {
        this.filmStorage = filmStorage;
        this.userStorage = userStorage;
    }

    public List<Film> getAllFilms() {
        return filmStorage.findAll();
    }

    public Film getFilmById(int id) {
        Film film = filmStorage.findById(id);

        if (film == null) {
            throw new NotFoundException(
                    "Фильм с id " + id + " не найден"
            );
        }

        return film;
    }

    public Film createFilm(Film film) {
        FilmValidator.validate(film);
        return filmStorage.create(film);
    }

    public Film updateFilm(Film film) {
        getFilmById(film.getId());
        FilmValidator.validate(film);
        return filmStorage.update(film);
    }

    @Transactional
    public Film addLike(int filmId, int userId) {
        getFilmById(filmId);
        checkUser(userId);

        filmStorage.addLike(filmId, userId);

        return getFilmById(filmId);
    }

    @Transactional
    public Film removeLike(int filmId, int userId) {
        getFilmById(filmId);
        checkUser(userId);

        filmStorage.removeLike(filmId, userId);

        return getFilmById(filmId);
    }

    public List<Film> getPopularFilms(int count) {
        if (count < 0) {
            throw new ValidationException(
                    "Количество фильмов не может быть отрицательным"
            );
        }

        return filmStorage.findPopular(count);
    }

    private void checkUser(int userId) {
        if (userStorage.findById(userId) == null) {
            throw new NotFoundException(
                    "Пользователь с id " + userId + " не найден"
            );
        }
    }
}