package ru.yandex.practicum.filmorate.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;
import ru.yandex.practicum.filmorate.validator.UserValidator;

import java.util.List;

@Service
public class UserService {

    private final UserStorage userStorage;

    public UserService(
            @Qualifier("userDbStorage") UserStorage userStorage
    ) {
        this.userStorage = userStorage;
    }

    public List<User> getAllUsers() {
        return userStorage.findAll();
    }

    public User getUserById(int id) {
        User user = userStorage.findById(id);

        if (user == null) {
            throw new NotFoundException(
                    "Пользователь с id " + id + " не найден"
            );
        }

        return user;
    }

    public User createUser(User user) {
        UserValidator.validate(user);
        return userStorage.create(user);
    }

    public User updateUser(User user) {
        getUserById(user.getId());
        UserValidator.validate(user);
        return userStorage.update(user);
    }

    @Transactional
    public User addFriend(int userId, int friendId) {
        getUserById(userId);
        getUserById(friendId);

        if (userId == friendId) {
            throw new ValidationException(
                    "Нельзя добавить себя в друзья"
            );
        }

        userStorage.addFriend(userId, friendId);
        return getUserById(userId);
    }

    @Transactional
    public User removeFriend(int userId, int friendId) {
        getUserById(userId);
        getUserById(friendId);

        userStorage.removeFriend(userId, friendId);
        return getUserById(userId);
    }

    public List<User> getFriends(int userId) {
        getUserById(userId);
        return userStorage.findFriends(userId);
    }

    public List<User> getCommonFriends(int userId, int otherUserId) {
        getUserById(userId);
        getUserById(otherUserId);

        return userStorage.findCommonFriends(userId, otherUserId);
    }
}