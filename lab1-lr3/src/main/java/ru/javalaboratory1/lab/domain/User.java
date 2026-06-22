package ru.javalaboratory1.lab.domain;

import java.time.Instant;

/**
 * Пользователь системы.
 * Пароль никогда не хранится в открытом виде — только {@code passwordHash}.
 */
public class User {

    private long id;
    private String login;
    private String passwordHash;
    private Instant createdAt;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getLogin() { return login; }
    public void setLogin(String login) { this.login = login; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
