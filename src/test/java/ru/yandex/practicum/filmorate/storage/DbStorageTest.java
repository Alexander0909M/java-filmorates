package ru.yandex.practicum.filmorate.storage;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.film.FilmDbStorage;
import ru.yandex.practicum.filmorate.storage.genre.GenreDbStorage;
import ru.yandex.practicum.filmorate.storage.mpa.MpaDbStorage;
import ru.yandex.practicum.filmorate.storage.user.UserDbStorage;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@JdbcTest
@AutoConfigureTestDatabase
@Import({
        UserDbStorage.class,
        FilmDbStorage.class,
        GenreDbStorage.class,
        MpaDbStorage.class
})
class DbStorageTest {

    private final UserDbStorage users;
    private final FilmDbStorage films;
    private final GenreDbStorage genres;
    private final MpaDbStorage mpa;

    @Autowired
    DbStorageTest(
            UserDbStorage users,
            FilmDbStorage films,
            GenreDbStorage genres,
            MpaDbStorage mpa
    ) {
        this.users = users;
        this.films = films;
        this.genres = genres;
        this.mpa = mpa;
    }

    @Test
    void createsAndReadsUsers() {
        assertThat(users.findAll()).isEmpty();

        User first = users.create(user("first"));
        User second = users.create(user("second"));

        assertThat(first.getId()).isPositive();
        assertThat(second.getId()).isGreaterThan(first.getId());
        assertThat(users.findById(first.getId())).isEqualTo(first);
        assertThat(users.findAll()).containsExactly(first, second);
        assertThat(users.findById(-1)).isNull();
    }

    @Test
    void updatesUserWithoutDeletingFriends() {
        User first = users.create(user("first"));
        User friend = users.create(user("friend"));

        users.addFriend(first.getId(), friend.getId());

        User replacement = user("updated");
        replacement.setId(first.getId());

        User updated = users.update(replacement);

        assertThat(updated.getName()).isEqualTo("updated");
        assertThat(updated.getEmail()).isEqualTo("updated@example.com");
        assertThat(updated.getLogin()).isEqualTo("updated");
        assertThat(updated.getBirthday())
                .isEqualTo(replacement.getBirthday());
        assertThat(updated.getFriends())
                .containsExactly(friend.getId());
        assertThat(users.findById(first.getId()))
                .isEqualTo(updated);
    }

    @Test
    void rejectsUnknownUserUpdate() {
        User unknown = user("missing");
        unknown.setId(-1);

        assertThatThrownBy(() -> users.update(unknown))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void handlesDirectedFriendshipAndConfirmation() {
        User a = users.create(user("a"));
        User b = users.create(user("b"));
        User c = users.create(user("c"));

        users.addFriend(a.getId(), b.getId());
        users.addFriend(a.getId(), b.getId());

        assertThat(users.findFriends(a.getId()))
                .extracting(User::getId)
                .containsExactly(b.getId());

        assertThat(users.findFriends(b.getId())).isEmpty();

        users.addFriend(b.getId(), a.getId());

        assertThat(users.findFriends(b.getId()))
                .extracting(User::getId)
                .containsExactly(a.getId());

        users.addFriend(a.getId(), c.getId());
        users.addFriend(b.getId(), c.getId());

        assertThat(users.findCommonFriends(a.getId(), b.getId()))
                .extracting(User::getId)
                .containsExactly(c.getId());

        users.removeFriend(a.getId(), b.getId());
        users.removeFriend(a.getId(), b.getId());

        assertThat(users.findFriends(a.getId()))
                .extracting(User::getId)
                .containsExactly(c.getId());

        assertThat(users.findFriends(b.getId()))
                .extracting(User::getId)
                .containsExactly(a.getId(), c.getId());

        assertThatThrownBy(() ->
                users.addFriend(a.getId(), a.getId()))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void readsCatalogsAndRejectsUnknownIds() {
        assertThat(genres.findAll())
                .extracting(Genre::getId)
                .containsExactly(1, 2, 3, 4, 5, 6);

        assertThat(genres.findById(1))
                .isEqualTo(new Genre(1, "Комедия"));

        assertThatThrownBy(() -> genres.findById(999))
                .isInstanceOf(NotFoundException.class);

        assertThat(mpa.findAll())
                .extracting(Mpa::getId)
                .containsExactly(1, 2, 3, 4, 5);

        assertThat(mpa.findAll())
                .extracting(Mpa::getName)
                .containsExactly("G", "PG", "PG-13", "R", "NC-17");

        assertThat(mpa.findById(3))
                .isEqualTo(new Mpa(3, "PG-13"));

        assertThatThrownBy(() -> mpa.findById(999))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void createsAndReadsFilmWithCatalogValues() {
        assertThat(films.findAll()).isEmpty();

        Film input = film("first");

        input.setGenres(List.of(
                new Genre(2, null),
                new Genre(1, "ignored"),
                new Genre(2, "duplicate")
        ));

        Film first = films.create(input);
        Film second = films.create(film("second"));

        assertThat(first.getId()).isPositive();

        assertThat(first.getMpa())
                .isEqualTo(new Mpa(3, "PG-13"));

        assertThat(first.getGenres()).containsExactly(
                new Genre(1, "Комедия"),
                new Genre(2, "Драма")
        );

        assertThat(first.getLikes()).isEmpty();
        assertThat(films.findById(first.getId())).isEqualTo(first);
        assertThat(films.findAll()).containsExactly(first, second);
        assertThat(films.findById(-1)).isNull();
    }

    @Test
    void updatesFilmGenresAndMpaWithoutDeletingLikes() {
        Film film = films.create(film("first"));
        User user = users.create(user("viewer"));

        films.addLike(film.getId(), user.getId());

        Film input = film("updated");
        input.setId(film.getId());
        input.setDuration(120);
        input.setMpa(new Mpa(5, null));
        input.setGenres(List.of(new Genre(6, null)));

        Film updated = films.update(input);

        assertThat(updated.getName()).isEqualTo("updated");
        assertThat(updated.getDuration()).isEqualTo(120);

        assertThat(updated.getMpa())
                .isEqualTo(new Mpa(5, "NC-17"));

        assertThat(updated.getGenres())
                .containsExactly(new Genre(6, "Боевик"));

        assertThat(updated.getLikes())
                .containsExactly(user.getId());

        input.setGenres(List.of());

        assertThat(films.update(input).getGenres()).isEmpty();
    }

    @Test
    void rejectsUnknownFilmAndInvalidCatalogReferences() {
        Film missing = film("missing");
        missing.setId(-1);

        assertThatThrownBy(() -> films.update(missing))
                .isInstanceOf(NotFoundException.class);

        Film invalidMpa = film("invalid rating");
        invalidMpa.setMpa(new Mpa(999, null));

        assertThatThrownBy(() -> films.create(invalidMpa))
                .isInstanceOf(NotFoundException.class);

        Film invalidGenre = film("invalid genre");
        invalidGenre.setGenres(List.of(new Genre(999, null)));

        assertThatThrownBy(() -> films.create(invalidGenre))
                .isInstanceOf(NotFoundException.class);

        assertThat(films.findAll()).isEmpty();
    }

    @Test
    void preservesFilmIfCatalogReferenceInUpdateIsInvalid() {
        Film existing = films.create(film("original"));

        Film changed = film("changed");
        changed.setId(existing.getId());
        changed.setGenres(List.of(new Genre(999, null)));

        assertThatThrownBy(() -> films.update(changed))
                .isInstanceOf(NotFoundException.class);

        assertThat(films.findById(existing.getId()))
                .isEqualTo(existing);
    }

    @Test
    void likesAreIdempotentAndPopularityUsesSql() {
        Film first = films.create(film("first"));
        Film second = films.create(film("second"));
        Film third = films.create(film("third"));

        User a = users.create(user("a"));
        User b = users.create(user("b"));

        films.addLike(second.getId(), a.getId());
        films.addLike(second.getId(), a.getId());
        films.addLike(second.getId(), b.getId());
        films.addLike(third.getId(), a.getId());

        assertThat(films.findById(second.getId()).getLikes())
                .containsExactlyInAnyOrder(a.getId(), b.getId());

        assertThat(films.findPopular(2))
                .extracting(Film::getId)
                .containsExactly(second.getId(), third.getId());

        assertThat(films.findPopular(0)).isEmpty();

        films.removeLike(second.getId(), b.getId());
        films.removeLike(second.getId(), b.getId());

        assertThat(films.findPopular(10))
                .extracting(Film::getId)
                .containsExactly(
                        second.getId(),
                        third.getId(),
                        first.getId()
                );

        films.removeLike(second.getId(), a.getId());

        assertThat(films.findById(second.getId()).getLikes())
                .isEmpty();

        assertThat(films.findPopular(10))
                .extracting(Film::getId)
                .containsExactly(
                        third.getId(),
                        first.getId(),
                        second.getId()
                );

        assertThatThrownBy(() -> films.findPopular(-1))
                .isInstanceOf(ValidationException.class);
    }

    private User user(String login) {
        User user = new User();

        user.setEmail(login + "@example.com");
        user.setLogin(login);
        user.setName(login);
        user.setBirthday(LocalDate.of(1990, 1, 1));

        return user;
    }

    private Film film(String name) {
        Film film = new Film();

        film.setName(name);
        film.setDescription("Описание");
        film.setReleaseDate(LocalDate.of(2000, 1, 1));
        film.setDuration(100);
        film.setMpa(new Mpa(3, null));
        film.setGenres(List.of(new Genre(1, null)));

        return film;
    }
}