package cinematch.repositories;
import java.util.List;

import org.jdbi.v3.core.Jdbi;

import cinematch.Rating;

public class RatingRepository {

    private final Jdbi jdbi;

    public RatingRepository(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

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
                                String.valueOf(rs.getLong("id")),
                                rs.getInt("movie_id"),
                                rs.getInt("score"),
                                rs.getString("comment"),
                                String.valueOf(rs.getLong("user_id"))
                        ))
                        .one()
        );
    }

    public List<Rating> findAllByUser(String userId) {

        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT id, user_id, movie_id, score, comment
                        FROM user_ratings
                        WHERE user_id = :userId
                        ORDER BY created_at DESC
                        """)
                        .bind("userId", Long.parseLong(userId))
                        .map((rs, ctx) -> new Rating(
                                String.valueOf(rs.getLong("id")),
                                rs.getInt("movie_id"),
                                rs.getInt("score"),
                                rs.getString("comment"),
                                String.valueOf(rs.getLong("user_id"))
                        ))
                        .list()
        );
    }

}