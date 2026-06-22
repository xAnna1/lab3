package ru.javalaboratory1.lab.ui;

import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import ru.javalaboratory1.lab.repository.DatabaseException;
import ru.javalaboratory1.lab.service.UserService;

import java.util.Optional;

/**
 * Модальное окно входа. Кнопки «Войти» и «Зарегистрироваться» обрабатываются
 * без закрытия диалога при ошибке — пользователь видит Alert и пробует снова.
 * Главное окно открывается только после успешного входа.
 */
public class LoginWindow {

    private final UserService userService;

    public LoginWindow(UserService userService) {
        this.userService = userService;
    }

    /** Возвращает {@code true}, если в результате диалога пользователь авторизован. */
    public boolean showAndWait() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Вход — Учёт реактивов");
        dialog.setHeaderText("Войдите или зарегистрируйтесь");

        ButtonType loginButton = new ButtonType("Войти", ButtonBar.ButtonData.OK_DONE);
        ButtonType registerButton = new ButtonType("Зарегистрироваться", ButtonBar.ButtonData.OTHER);
        ButtonType cancelButton = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(loginButton, registerButton, cancelButton);

        TextField loginField = new TextField();
        loginField.setPromptText("логин");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("пароль");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.addRow(0, new Label("Логин:"), loginField);
        grid.addRow(1, new Label("Пароль:"), passwordField);
        dialog.getDialogPane().setContent(grid);

        // Перехватываем нажатия, чтобы при ошибке диалог не закрывался.
        Button loginBtn = (Button) dialog.getDialogPane().lookupButton(loginButton);
        loginBtn.addEventFilter(ActionEvent.ACTION, e -> {
            try {
                userService.login(loginField.getText(), passwordField.getText());
            } catch (RuntimeException ex) {
                UiAlerts.error(message(ex));
                e.consume();
            }
        });

        Button registerBtn = (Button) dialog.getDialogPane().lookupButton(registerButton);
        registerBtn.addEventFilter(ActionEvent.ACTION, e -> {
            try {
                userService.register(loginField.getText(), passwordField.getText());
                userService.login(loginField.getText(), passwordField.getText());
                UiAlerts.info("Регистрация прошла успешно. Добро пожаловать, "
                        + userService.getCurrentUser().getLogin() + "!");
            } catch (RuntimeException ex) {
                UiAlerts.error(message(ex));
                e.consume();
            }
        });

        Optional<ButtonType> result = dialog.showAndWait();
        return result.isPresent()
                && result.get() != cancelButton
                && userService.isAuthenticated();
    }

    private String message(Throwable ex) {
        if (ex instanceof DatabaseException) {
            return "Ошибка: " + ex.getMessage();
        }
        // IllegalArgumentException/IllegalStateException — обычные ошибки сервиса
        return "Ошибка: " + (ex.getMessage() == null ? "неизвестная ошибка" : ex.getMessage());
    }
}
