
package cinematch.repositories;

import cinematch.Rating;
import org.jdbi.v3.core.Jdbi;

import java.util.List;
import java.util.Optional;

public class RatingRepository {

    private final Jdbi jdbi;

    public RatingRepository(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    // Create a rating
    public Rating create(Rating rating) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        INSERT INTO user_ratings (
                            user_id, movie_id, score, comment
                        )
                        VALUES (
                            :userId, :movieId, :score, :comment
                        )
                        RETURNING id, user_id, movie_id, score, comment
                        """)
                        .bind("userId", Long.parseLong(rating.ownerId()))
                        .bind("movieId", rating.movieId())
                        .bind("score", rating.score())
                        .bind("comment", rating.comment())
                        .map((rs, ctx) -> new Rating(
                                "rating_" + rs.getLong("id"),
                                rs.getInt("movie_id"),
                                rs.getInt("score"),
                                rs.getString("comment"),
                                String.valueOf(rs.getLong("user_id"))
                        ))
                        .one()
        );
    }

    // Get all ratings (admin)
    public List<Rating> findAll() {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT id, user_id, movie_id, score, comment
                        FROM user_ratings
                        ORDER BY created_at DESC
                        """)
                        .map((rs, ctx) -> mapRating(rs.getLong("id"),
                                rs.getInt("movie_id"), rs.getInt("score"),
                                rs.getString("comment"), rs.getLong("user_id")))
                        .list()
        );
    }

    // Get all ratings belonging to one user
    public List<Rating> findAllByUser(String userId) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT id, user_id, movie_id, score, comment
                        FROM user_ratings
                        WHERE user_id = :userId
                        ORDER BY created_at DESC
                        """)
                        .bind("userId", Long.parseLong(userId))
                        .map((rs, ctx) -> mapRating(rs.getLong("id"),
                                rs.getInt("movie_id"), rs.getInt("score"),
                                rs.getString("comment"), rs.getLong("user_id")))
                        .list()
        );
    }

    // Find a rating by ID
    public Optional<Rating> findById(long ratingId) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT id, user_id, movie_id, score, comment
                        FROM user_ratings
                        WHERE id = :ratingId
                        """)
                        .bind("ratingId", ratingId)
                        .map((rs, ctx) -> mapRating(rs.getLong("id"),
                                rs.getInt("movie_id"), rs.getInt("score"),
                                rs.getString("comment"), rs.getLong("user_id")))
                        .findOne()
        );
    }

    // Find a rating only if it belongs to the specified user
    public Optional<Rating> findByIdAndUser(long ratingId, long userId) {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT id, user_id, movie_id, score, comment
                        FROM user_ratings
                        WHERE id = :ratingId AND user_id = :userId
                        """)
                        .bind("ratingId", ratingId)
                        .bind("userId", userId)
                        .map((rs, ctx) -> mapRating(rs.getLong("id"),
                                rs.getInt("movie_id"), rs.getInt("score"),
                                rs.getString("comment"), rs.getLong("user_id")))
                        .findOne()
        );
    }

    // Check whether the user has already rated this movie
    public boolean existsByUserAndMovie(
            long userId, int movieId, Long ignoreRatingId) {

        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT EXISTS (
                            SELECT 1
                            FROM user_ratings
                            WHERE user_id = :userId
                              AND movie_id = :movieId
                              AND (:ignoreId::BIGINT IS NULL OR id <> :ignoreId)
                        )
                        """)
                        .bind("userId", userId)
                        .bind("movieId", movieId)
                        .bind("ignoreId", ignoreRatingId)
                        .mapTo(Boolean.class)
                        .one()
        );
    }

    // Update a rating belonging to the specified user
    public Optional<Rating> update(
            long ratingId, long userId,
            int movieId, int score, String comment) {

        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        UPDATE user_ratings
                        SET movie_id = :movieId,
                            score = :score,
                            comment = :comment,
                            updated_at = CURRENT_TIMESTAMP
                        WHERE id = :ratingId AND user_id = :userId
                        RETURNING id, user_id, movie_id, score, comment
                        """)
                        .bind("ratingId", ratingId)
                        .bind("userId", userId)
                        .bind("movieId", movieId)
                        .bind("score", score)
                        .bind("comment", comment)
                        .map((rs, ctx) -> mapRating(rs.getLong("id"),
                                rs.getInt("movie_id"), rs.getInt("score"),
                                rs.getString("comment"), rs.getLong("user_id")))
                        .findOne()
        );
    }

    // Delete a rating belonging to the specified user
    public boolean delete(long ratingId, long userId) {
        return jdbi.withHandle(handle ->
                handle.createUpdate("""
                        DELETE FROM user_ratings
                        WHERE id = :ratingId AND user_id = :userId
                        """)
                        .bind("ratingId", ratingId)
                        .bind("userId", userId)
                        .execute() > 0
        );
    }

    // Convert a database row into a Rating object
    private Rating mapRating(
            long id, int movieId, int score, String comment, long userId) {

        return new Rating(
                "rating_" + id,
                movieId,
                score,
                comment,
                String.valueOf(userId)
        );
    }
}
