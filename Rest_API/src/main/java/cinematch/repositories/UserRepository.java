package cinematch.repositories;

import java.util.Optional;

import org.jdbi.v3.core.Jdbi;

import cinematch.UserAccount;

public class UserRepository {

    private final Jdbi jdbi;

    public UserRepository(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    public UserAccount create(
            String username,
            String email,
            String passwordHash
    ) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        INSERT INTO users (username, email, password_hash)
                        VALUES (:username, :email, :passwordHash)
                        RETURNING id, username, email, password_hash, role
                        """)
                        .bind("username", username)
                        .bind("email", email)
                        .bind("passwordHash", passwordHash)
                        .map((rs, ctx) -> new UserAccount(
                                rs.getLong("id"),
                                rs.getString("username"),
                                rs.getString("email"),
                                rs.getString("password_hash"),
                                rs.getString("role")
                        ))
                        .one()
        );
    }

    public Optional<UserAccount> findByEmail(String email) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT id, username, email, password_hash, role
                        FROM users
                        WHERE LOWER(email) = LOWER(:email)
                        """)
                        .bind("email", email)
                        .map((rs, ctx) -> new UserAccount(
                                rs.getLong("id"),
                                rs.getString("username"),
                                rs.getString("email"),
                                rs.getString("password_hash"),
                                rs.getString("role")
                        ))
                        .findOne()
        );
    }

    public Optional<UserAccount> findById(long id) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT id, username, email, password_hash, role
                        FROM users
                        WHERE id = :id
                        """)
                        .bind("id", id)
                        .map((rs, ctx) -> new UserAccount(
                                rs.getLong("id"),
                                rs.getString("username"),
                                rs.getString("email"),
                                rs.getString("password_hash"),
                                rs.getString("role")
                        ))
                        .findOne()
        );
    }

    public Optional<UserAccount> findByUsername(String username) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT id, username, email, password_hash, role
                        FROM users
                        WHERE LOWER(username) = LOWER(:username)
                        """)
                        .bind("username", username)
                        .map((rs, ctx) -> new UserAccount(
                                rs.getLong("id"),
                                rs.getString("username"),
                                rs.getString("email"),
                                rs.getString("password_hash"),
                                rs.getString("role")
                        ))
                        .findOne()
        );
    }

}