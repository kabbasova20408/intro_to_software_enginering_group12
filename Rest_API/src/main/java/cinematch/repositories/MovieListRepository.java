package cinematch.repositories;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.jdbi.v3.core.Jdbi;

import cinematch.MovieList;
import cinematch.MovieList.ListType;

public class MovieListRepository {

    private final Jdbi jdbi;
    private static final int MAX_LISTS_PER_USER = 50;

    public MovieListRepository(Jdbi jdbi) {
        this.jdbi = jdbi;
    }
    
    public List<MovieList> findAllPublic() {
        return jdbi.withHandle(handle ->
            handle.createQuery("""
                SELECT id, user_id, name, list_type, is_public,
                       created_at, updated_at
                FROM movie_lists
                WHERE is_public = TRUE
                ORDER BY created_at DESC
                """)
                .map((rs, ctx) -> mapMovieList(
                    rs.getLong("id"),
                    rs.getLong("user_id"),
                    rs.getString("name"),
                    rs.getString("list_type"),
                    rs.getBoolean("is_public"),
                    rs.getObject("created_at", OffsetDateTime.class),
                    rs.getObject("updated_at", OffsetDateTime.class)
                ))
                .list()
        );
    }


    // Create a new movie list
    public Optional<MovieList> create(
            long userId,
            String name,
            ListType listType,
            boolean isPublic) {

        return jdbi.inTransaction(handle -> {

            // Lock the user row to prevent concurrent list creation.
            handle.createQuery("""
                    SELECT id
                    FROM users
                    WHERE id = :userId
                    FOR UPDATE
                    """)
                    .bind("userId", userId)
                    .mapTo(Long.class)
                    .one();

            // Count the user's existing lists.
            long listCount = handle.createQuery("""
                    SELECT COUNT(*)
                    FROM movie_lists
                    WHERE user_id = :userId
                    """)
                    .bind("userId", userId)
                    .mapTo(Long.class)
                    .one();

            if (listCount >= MAX_LISTS_PER_USER) {
                return Optional.<MovieList>empty();
            }

            // Insert the new list.
            return Optional.of(handle.createQuery("""
                    INSERT INTO movie_lists (
                        user_id, name, list_type, is_public
                    )
                    VALUES (
                        :userId, :name, :listType, :isPublic
                    )
                    RETURNING id, user_id, name, list_type,
                              is_public, created_at, updated_at
                    """)
                    .bind("userId", userId)
                    .bind("name", name)
                    .bind("listType", listType.name())
                    .bind("isPublic", isPublic)
                    .map((rs, ctx) -> mapMovieList(
                            rs.getLong("id"),
                            rs.getLong("user_id"),
                            rs.getString("name"),
                            rs.getString("list_type"),
                            rs.getBoolean("is_public"),
                            rs.getObject("created_at", OffsetDateTime.class),
                            rs.getObject("updated_at", OffsetDateTime.class)
                    ))
                    .one());
        });
    }
    // Retrieve all lists belonging to a user
    public List<MovieList> findAllByUser(long userId) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT id, user_id, name, list_type,
                               is_public, created_at, updated_at
                        FROM movie_lists
                        WHERE user_id = :userId
                        ORDER BY created_at DESC
                        """)
                        .bind("userId", userId)
                        .map((rs, ctx) -> mapMovieList(
                                rs.getLong("id"),
                                rs.getLong("user_id"),
                                rs.getString("name"),
                                rs.getString("list_type"),
                                rs.getBoolean("is_public"),
                                rs.getObject("created_at", OffsetDateTime.class),
                                rs.getObject("updated_at", OffsetDateTime.class)
                        ))
                        .list()
        );
    }

    // Find a list by ID
    public Optional<MovieList> findById(long listId) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT id, user_id, name, list_type,
                               is_public, created_at, updated_at
                        FROM movie_lists
                        WHERE id = :listId
                        """)
                        .bind("listId", listId)
                        .map((rs, ctx) -> mapMovieList(
                                rs.getLong("id"),
                                rs.getLong("user_id"),
                                rs.getString("name"),
                                rs.getString("list_type"),
                                rs.getBoolean("is_public"),
                                rs.getObject("created_at", OffsetDateTime.class),
                                rs.getObject("updated_at", OffsetDateTime.class)
                        ))
                        .findOne()
        );
    }

    // Find a list only if it belongs to the specified user
    public Optional<MovieList> findByIdAndUser(long listId, long userId) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT id, user_id, name, list_type,
                               is_public, created_at, updated_at
                        FROM movie_lists
                        WHERE id = :listId AND user_id = :userId
                        """)
                        .bind("listId", listId)
                        .bind("userId", userId)
                        .map((rs, ctx) -> mapMovieList(
                                rs.getLong("id"),
                                rs.getLong("user_id"),
                                rs.getString("name"),
                                rs.getString("list_type"),
                                rs.getBoolean("is_public"),
                                rs.getObject("created_at", OffsetDateTime.class),
                                rs.getObject("updated_at", OffsetDateTime.class)
                        ))
                        .findOne()
        );
    }

    // Update a list's name and visibility
    public Optional<MovieList> update(
            long listId,
            long userId,
            String name,
            boolean isPublic) {

        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        UPDATE movie_lists
                        SET name = :name,
                            is_public = :isPublic,
                            updated_at = CURRENT_TIMESTAMP
                        WHERE id = :listId AND user_id = :userId
                        RETURNING id, user_id, name, list_type,
                                  is_public, created_at, updated_at
                        """)
                        .bind("listId", listId)
                        .bind("userId", userId)
                        .bind("name", name)
                        .bind("isPublic", isPublic)
                        .map((rs, ctx) -> mapMovieList(
                                rs.getLong("id"),
                                rs.getLong("user_id"),
                                rs.getString("name"),
                                rs.getString("list_type"),
                                rs.getBoolean("is_public"),
                                rs.getObject("created_at", OffsetDateTime.class),
                                rs.getObject("updated_at", OffsetDateTime.class)
                        ))
                        .findOne()
        );
    }

    // Delete a list and its movie associations
    public boolean delete(long listId, long userId) {
        return jdbi.inTransaction(handle -> {
            boolean owned = handle.createQuery("""
                    SELECT EXISTS (
                        SELECT 1
                        FROM movie_lists
                        WHERE id = :listId AND user_id = :userId
                    )
                    """)
                    .bind("listId", listId)
                    .bind("userId", userId)
                    .mapTo(Boolean.class)
                    .one();

            if (!owned) {
                return false;
            }

            handle.createUpdate("""
                    DELETE FROM list_movies
                    WHERE list_id = :listId
                    """)
                    .bind("listId", listId)
                    .execute();

            return handle.createUpdate("""
                    DELETE FROM movie_lists
                    WHERE id = :listId AND user_id = :userId
                    """)
                    .bind("listId", listId)
                    .bind("userId", userId)
                    .execute() > 0;
        });
    }
    // Convert a database row into a MovieList object
    private MovieList mapMovieList(
            long id,
            long userId,
            String name,
            String listType,
            boolean isPublic,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {

        return new MovieList(
                id,
                userId,
                name,
                ListType.valueOf(listType),
                isPublic,
                createdAt,
                updatedAt
        );
    }

    public void createDefaultLists(long userId) {
        jdbi.useTransaction(handle -> {
            handle.createUpdate("""
                    INSERT INTO movie_lists (user_id, name, list_type, is_public)
                    VALUES
                        (:userId, 'Watched', 'WATCHED', false),
                        (:userId, 'Liked', 'LIKED', false),
                        (:userId, 'Watch Later', 'WATCH_LATER', false)
                    """)
                    .bind("userId", userId)
                    .execute();
        });
    }
    // Add a movie to a list owned by the specified user
    public boolean addMovie(long listId, long userId, int movieId) {
        return jdbi.withHandle(handle ->
                handle.createUpdate("""
                        INSERT INTO list_movies (list_id, movie_id)
                        SELECT id, :movieId
                        FROM movie_lists
                        WHERE id = :listId AND user_id = :userId
                        ON CONFLICT (list_id, movie_id) DO NOTHING
                        """)
                        .bind("listId", listId)
                        .bind("userId", userId)
                        .bind("movieId", movieId)
                        .execute() > 0
        );
    }

    // Remove a movie from a list owned by the specified user
    public boolean removeMovie(long listId, long userId, int movieId) {
        return jdbi.withHandle(handle ->
                handle.createUpdate("""
                        DELETE FROM list_movies
                        WHERE list_id = :listId
                          AND movie_id = :movieId
                          AND EXISTS (
                              SELECT 1
                              FROM movie_lists
                              WHERE id = :listId AND user_id = :userId
                          )
                        """)
                        .bind("listId", listId)
                        .bind("userId", userId)
                        .bind("movieId", movieId)
                        .execute() > 0
        );
    }


    // Retrieve all movie IDs belonging to a list
    public List<Integer> findMovieIdsByList(long listId) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT movie_id
                        FROM list_movies
                        WHERE list_id = :listId
                        ORDER BY added_at DESC
                        """)
                        .bind("listId", listId)
                        .mapTo(Integer.class)
                        .list()
        );
    }

}
