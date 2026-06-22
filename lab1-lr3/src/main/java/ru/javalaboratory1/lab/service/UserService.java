package ru.javalaboratory1.lab.service;

import ru.javalaboratory1.lab.domain.User;
import ru.javalaboratory1.lab.validation.UserValidator;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Регистрация, вход, проверка прав. Хранит текущего пользователя сессии.
 *
 * Пользователи хранятся в памяти (список) и в персистентном слое
 * через {@link UserStore} — это либо файл (этап 5), либо БД (этап 6).
 * Сервис не знает, какая именно реализация подсунута.
 */
public class UserService {

    private final UserStore store;
    private final List<User> users = new ArrayList<>();
    private User currentUser;

    public UserService(UserStore store) {
        this.store = store;
        this.users.addAll(store.findAll());
    }

    // ---------- Регистрация и вход ----------

    public User register(String login, String password) {
        UserValidator.validateLogin(login);
        UserValidator.validatePassword(password);
        if (findByLogin(login) != null) {
            throw new IllegalArgumentException("логин уже занят");
        }
        User user = new User();
        user.setLogin(login);
        user.setPasswordHash(PasswordHasher.hash(password));
        user.setCreatedAt(Instant.now());
        store.insert(user);
        users.add(user);
        return user;
    }

    public User login(String login, String password) {
        // Сообщение одинаковое для несуществующего логина и неверного пароля —
        // чтобы атакующий не мог по тексту ошибки понять, какие логины существуют.
        User user = findByLogin(login);
        if (user == null || !PasswordHasher.matches(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("неверный логин или пароль");
        }
        currentUser = user;
        return user;
    }

    public void logout() {
        currentUser = null;
    }

    // ---------- Состояние сессии ----------

    public User getCurrentUser() {
        return currentUser;
    }

    public boolean isAuthenticated() {
        return currentUser != null;
    }

    public User requireAuthenticated() {
        if (currentUser == null) {
            throw new IllegalStateException("требуется вход (login)");
        }
        return currentUser;
    }

    /** Текущий пользователь действительно владелец объекта? */
    public boolean isOwner(String ownerUsername) {
        return currentUser != null && currentUser.getLogin().equals(ownerUsername);
    }

    /**
     * Бросает исключение, если текущий пользователь — не владелец объекта.
     * Сообщение «у вас нет прав на изменение этого объекта» (без stacktrace).
     */
    public void requireOwner(String ownerUsername) {
        requireAuthenticated();
        if (!currentUser.getLogin().equals(ownerUsername)) {
            throw new IllegalStateException("у вас нет прав на изменение этого объекта");
        }
    }

    // ---------- Прочее ----------

    public List<User> listAll() {
        return new ArrayList<>(users);
    }

    private User findByLogin(String login) {
        for (User user : users) {
            if (user.getLogin().equals(login)) {
                return user;
            }
        }
        return null;
    }
}
