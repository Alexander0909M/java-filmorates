package ru.yandex.practicum.filmorate.storage.user;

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
import ru.yandex.practicum.filmorate.model.User;

import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class UserDbStorage implements UserStorage {

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;

    private final RowMapper<User> mapper = (rs, rowNum) -> {
        User user = new User();
        user.setId(rs.getInt("id"));
        user.setEmail(rs.getString("email"));
        user.setLogin(rs.getString("login"));
        user.setName(rs.getString("name"));
        user.setBirthday(rs.getObject("birthday", LocalDate.class));
        return user;
    };

    @Override
    public List<User> findAll() {
        String sql = "SELECT * FROM users ORDER BY id";
        return loadFriends(jdbcTemplate.query(sql, mapper));
    }

    @Override
    public User findById(int id) {
        String sql = "SELECT * FROM users WHERE id = ?";

        List<User> users = loadFriends(
                jdbcTemplate.query(sql, mapper, id)
        );

        return users.isEmpty() ? null : users.getFirst();
    }

    @Override
    @Transactional
    public User create(User user) {
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    """
                    INSERT INTO users (email, login, name, birthday)
                    VALUES (?, ?, ?, ?)
                    """,
                    new String[]{"ID"}
            );

            statement.setString(1, user.getEmail());
            statement.setString(2, user.getLogin());
            statement.setString(3, user.getName());
            statement.setObject(4, user.getBirthday());

            return statement;
        }, keyHolder);

        return findById(keyHolder.getKey().intValue());
    }

    @Override
    @Transactional
    public User update(User user) {
        String sql = """
                UPDATE users
                SET email = ?, login = ?, name = ?, birthday = ?
                WHERE id = ?
                """;

        int updated = jdbcTemplate.update(
                sql,
                user.getEmail(),
                user.getLogin(),
                user.getName(),
                user.getBirthday(),
                user.getId()
        );

        if (updated == 0) {
            throw new NotFoundException(
                    "Пользователь с id " + user.getId() + " не найден"
            );
        }

        return findById(user.getId());
    }

    @Override
    public void addFriend(int userId, int friendId) {
        if (userId == friendId) {
            throw new ValidationException(
                    "Нельзя добавить себя в друзья"
            );
        }

        String sql = """
                MERGE INTO friendships (user_id, friend_id)
                KEY(user_id, friend_id)
                VALUES (?, ?)
                """;

        jdbcTemplate.update(sql, userId, friendId);
    }

    @Override
    public void removeFriend(int userId, int friendId) {
        String sql = """
                DELETE FROM friendships
                WHERE user_id = ? AND friend_id = ?
                """;

        jdbcTemplate.update(sql, userId, friendId);
    }

    @Override
    public List<User> findFriends(int userId) {
        String sql = """
                SELECT u.*
                FROM users u
                JOIN friendships f ON f.friend_id = u.id
                WHERE f.user_id = ?
                ORDER BY u.id
                """;

        return loadFriends(
                jdbcTemplate.query(sql, mapper, userId)
        );
    }

    @Override
    public List<User> findCommonFriends(int userId, int otherUserId) {
        String sql = """
                SELECT u.*
                FROM users u
                JOIN friendships f1 ON f1.friend_id = u.id
                JOIN friendships f2 ON f2.friend_id = u.id
                WHERE f1.user_id = ? AND f2.user_id = ?
                ORDER BY u.id
                """;

        return loadFriends(
                jdbcTemplate.query(sql, mapper, userId, otherUserId)
        );
    }

    private List<User> loadFriends(List<User> users) {
        if (users.isEmpty()) {
            return users;
        }

        Map<Integer, User> byId = new LinkedHashMap<>();

        users.forEach(user -> byId.put(user.getId(), user));

        String sql = """
                SELECT user_id, friend_id
                FROM friendships
                WHERE user_id IN (:ids)
                """;

        namedJdbcTemplate.query(
                sql,
                Map.of("ids", byId.keySet()),
                rs -> {
                    byId.get(rs.getInt("user_id"))
                            .getFriends()
                            .add(rs.getInt("friend_id"));
                }
        );

        return users;
    }
}