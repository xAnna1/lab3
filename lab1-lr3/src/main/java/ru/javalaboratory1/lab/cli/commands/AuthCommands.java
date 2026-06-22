package ru.javalaboratory1.lab.cli.commands;

import ru.javalaboratory1.lab.cli.ConsoleIO;
import ru.javalaboratory1.lab.domain.User;
import ru.javalaboratory1.lab.service.UserService;

/**
 * Команды управления сессией пользователя: register, login, logout, whoami.
 * Сами с файлом/БД не работают — всё делегируют {@link UserService}.
 */
public class AuthCommands {

    private final ConsoleIO io;
    private final UserService userService;

    public AuthCommands(ConsoleIO io, UserService userService) {
        this.io = io;
        this.userService = userService;
    }

    public void runRegister() {
        String login = io.readNonEmpty("Логин: ");
        String password = io.readNonEmpty("Пароль: ");
        User user = userService.register(login, password);
        io.println("OK зарегистрирован пользователь: " + user.getLogin());
    }

    public void runLogin() {
        String login = io.readNonEmpty("Логин: ");
        String password = io.readNonEmpty("Пароль: ");
        User user = userService.login(login, password);
        io.println("OK добро пожаловать, " + user.getLogin());
    }

    public void runLogout() {
        if (!userService.isAuthenticated()) {
            io.println("Вы не были авторизованы.");
            return;
        }
        String name = userService.getCurrentUser().getLogin();
        userService.logout();
        io.println("Пользователь " + name + " вышел.");
    }

    public void runWhoami() {
        User user = userService.getCurrentUser();
        if (user == null) {
            io.println("не авторизован");
        } else {
            io.println(user.getLogin());
        }
    }
}
