package ru.javalaboratory1.lab.service;

import ru.javalaboratory1.lab.domain.User;

import java.util.List;

/**
 * Хранилище пользователей. Один и тот же UserService может работать
 * с файловой реализацией (этап 5) или с реализацией поверх БД (этап 6) —
 * меняется только адаптер, передаваемый в конструктор.
 */
public interface UserStore {

    /** Прочитать всех пользователей (например, при старте программы). */
    List<User> findAll();

    /**
     * Сохранить только что зарегистрированного пользователя.
     * <p>
     * Если хранилище присваивает id само (БД с SERIAL),
     * реализация устанавливает его в переданный объект через {@link User#setId(long)}.
     */
    void insert(User user);
}
