package ru.yandex.practicum.filmorate.storage.user;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.filmorate.model.User;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@Component
public class InMemoryUserStorage implements UserStorage {

    private final Map<Integer, User> users = new HashMap<>();
    private int nextId = 1;

    @Override
    public List<User> findAll() {
        return new ArrayList<>(users.values());
    }

    @Override
    public User findById(int id) {
        return users.get(id);
    }

    @Override
    public User create(User user) {
        user.setId(nextId++);
        user.setFriends(new HashSet<>());
        users.put(user.getId(), user);
        return user;
    }

    @Override
    public User update(User user) {
        User existing = users.get(user.getId());

        if (existing != null) {
            user.setFriends(existing.getFriends());
        }

        users.put(user.getId(), user);
        return user;
    }

    @Override
    public void addFriend(int userId, int friendId) {
        users.get(userId).getFriends().add(friendId);
    }

    @Override
    public void removeFriend(int userId, int friendId) {
        users.get(userId).getFriends().remove(friendId);
    }

    @Override
    public List<User> findFriends(int userId) {
        return users.get(userId).getFriends().stream()
                .sorted()
                .map(users::get)
                .toList();
    }

    @Override
    public List<User> findCommonFriends(int userId, int otherUserId) {
        return users.get(userId).getFriends().stream()
                .filter(users.get(otherUserId).getFriends()::contains)
                .sorted()
                .map(users::get)
                .toList();
    }
}