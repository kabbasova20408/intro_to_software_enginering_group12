package cinematch.repositories;

import cinematch.Movie;

import org.jdbi.v3.core.Jdbi;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.jdbi.v3.core.Handle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public class MovieRepository {

    private final Jdbi jdbi;

    public MovieRepository(Jdbi jdbi) {
        this.jdbi = jdbi;
    }


public List<Movie> findAll() {
    return loadMovies(null);
}

public Movie findById(int id) {
    List<Movie> result = loadMovies(id);
    return result.isEmpty() ? null : result.get(0);
}

public boolean exists(int id) {
    return jdbi.withHandle(handle ->
            handle.createQuery("""
                    SELECT EXISTS (
                        SELECT 1 FROM movies WHERE id = :id
                    )
                    """)
                    .bind("id", id)
                    .mapTo(Boolean.class)
                    .one()
    );
}

private List<Movie> loadMovies(Integer movieId) {

    return jdbi.withHandle(handle -> {

        // 1. Retrieve the main movie information.
        String sql = """
                SELECT
                    id, title, original_title, overview, tagline,
                    release_date, year, runtime, vote_average,
                    vote_count, popularity, original_language,
                    budget, revenue, homepage, status, poster_url
                FROM movies
                """ + (movieId != null ? " WHERE id = :movieId" : "")
                    + " ORDER BY id";

        var query = handle.createQuery(sql);

        if (movieId != null) {
            query.bind("movieId", movieId);
        }

        List<Movie> baseMovies = query.map((rs, ctx) -> {
            var date = rs.getDate("release_date");

            Double voteAverage = rs.getBigDecimal("vote_average") == null
                    ? null : rs.getBigDecimal("vote_average").doubleValue();
                    
            Double popularity = rs.getBigDecimal("popularity") == null
                    ? null : rs.getBigDecimal("popularity").doubleValue();
                    
            return new Movie(
                    rs.getInt("id"),
                    rs.getString("title"),
                    rs.getString("original_title"),
                    rs.getString("overview"),
                    rs.getString("tagline"),
                    new ArrayList<>(),
                    new ArrayList<>(),
                    date == null ? null : date.toString(),
                    rs.getObject("year", Integer.class),
                    rs.getObject("runtime", Integer.class),
                    voteAverage,
                    rs.getObject("vote_count", Integer.class),
                    popularity,
                    rs.getString("original_language"),
                    rs.getObject("budget", Long.class),
                    rs.getObject("revenue", Long.class),
                    rs.getString("homepage"),
                    rs.getString("status"),
                    rs.getString("poster_url")
            );
        }).list();

        if (baseMovies.isEmpty()) {
            return baseMovies;
        }

        // 2. Prepare collections for genres and keywords.
        Map<Integer, List<String>> genres = new LinkedHashMap<>();
        Map<Integer, List<String>> keywords = new LinkedHashMap<>();

        for (Movie movie : baseMovies) {
            genres.put(movie.id(), new ArrayList<>());
            keywords.put(movie.id(), new ArrayList<>());
        }

        // 3. Retrieve genres belonging to these movies.
        handle.createQuery("""
                SELECT mg.movie_id, g.name
                FROM movie_genres mg
                JOIN genres g ON g.id = mg.genre_id
                WHERE mg.movie_id IN (<movieIds>)
                ORDER BY mg.movie_id, g.name
                """)
                .bindList("movieIds",
                        baseMovies.stream().map(Movie::id).toList())
                .map((rs, ctx) -> {
                    genres.get(rs.getInt("movie_id"))
                            .add(rs.getString("name"));
                    return true;
                }).list();

        // 4. Retrieve keywords belonging to these movies.
        handle.createQuery("""
                SELECT mk.movie_id, k.name
                FROM movie_keywords mk
                JOIN keywords k ON k.id = mk.keyword_id
                WHERE mk.movie_id IN (<movieIds>)
                ORDER BY mk.movie_id, k.name
                """)
                .bindList("movieIds",
                        baseMovies.stream().map(Movie::id).toList())
                .map((rs, ctx) -> {
                    keywords.get(rs.getInt("movie_id"))
                            .add(rs.getString("name"));
                    return true;
                }).list();

        // 5. Reconstruct the complete Movie records.
        List<Movie> result = new ArrayList<>();

        for (Movie movie : baseMovies) {
            result.add(new Movie(
                    movie.id(),
                    movie.title(),
                    movie.originalTitle(),
                    movie.overview(),
                    movie.tagline(),
                    genres.get(movie.id()),
                    keywords.get(movie.id()),
                    movie.releaseDate(),
                    movie.year(),
                    movie.runtime(),
                    movie.voteAverage(),
                    movie.voteCount(),
                    movie.popularity(),
                    movie.originalLanguage(),
                    movie.budget(),
                    movie.revenue(),
                    movie.homepage(),
                    movie.status(),
                    movie.posterUrl()
            ));
        }

        return result;
    });
}


    public void importMovie(Movie movie, List<String> genres, List<String> keywords) {

    jdbi.useTransaction(handle -> {

        upsertMovie(handle, movie);

        for (String genre : genres) {
            long genreId = upsertGenre(handle, genre);
            addGenreToMovie(handle, movie.id(), genreId);
        }

        for (String keyword : keywords) {
            long keywordId = upsertKeyword(handle, keyword);
            addKeywordToMovie(handle, movie.id(), keywordId);
        }
    });
}

    private void upsertMovie(Handle handle, Movie movie) {
        


            LocalDate releaseDate = null;

            if (movie.releaseDate() != null
                    && !movie.releaseDate().isBlank()) {

                try {
                    releaseDate = LocalDate.parse(movie.releaseDate());
                } catch (Exception ignored) {
                    // Invalid dates are stored as NULL.
                }
            }

            handle.createUpdate("""
                INSERT INTO movies (
                    id, title, original_title, overview, tagline,
                    release_date, year, runtime, vote_average,
                    vote_count, popularity, original_language,
                    budget, revenue, homepage, status, poster_url
                )
                VALUES (
                    :id, :title, :originalTitle, :overview, :tagline,
                    :releaseDate, :year, :runtime, :voteAverage,
                    :voteCount, :popularity, :originalLanguage,
                    :budget, :revenue, :homepage, :status, :posterUrl
                )
                ON CONFLICT (id) DO UPDATE SET
                    title = EXCLUDED.title,
                    original_title = EXCLUDED.original_title,
                    overview = EXCLUDED.overview,
                    tagline = EXCLUDED.tagline,
                    release_date = EXCLUDED.release_date,
                    year = EXCLUDED.year,
                    runtime = EXCLUDED.runtime,
                    vote_average = EXCLUDED.vote_average,
                    vote_count = EXCLUDED.vote_count,
                    popularity = EXCLUDED.popularity,
                    original_language = EXCLUDED.original_language,
                    budget = EXCLUDED.budget,
                    revenue = EXCLUDED.revenue,
                    homepage = EXCLUDED.homepage,
                    status = EXCLUDED.status,
                    poster_url = COALESCE(movies.poster_url, EXCLUDED.poster_url)
                """)
                .bind("id", movie.id())
                .bind("title", movie.title())
                .bind("originalTitle", movie.originalTitle())
                .bind("overview", movie.overview())
                .bind("tagline", movie.tagline())
                .bind("releaseDate", releaseDate == null
                        ? null : Date.valueOf(releaseDate))
                .bind("year", movie.year())
                .bind("runtime", movie.runtime())
                .bind("voteAverage", movie.voteAverage())
                .bind("voteCount", movie.voteCount())
                .bind("popularity", movie.popularity())
                .bind("originalLanguage", movie.originalLanguage())
                .bind("budget", movie.budget())
                .bind("revenue", movie.revenue())
                .bind("homepage", movie.homepage())
                .bind("status", movie.status())
                .bind("posterUrl", movie.posterUrl())
                .execute();
        
    }

    private long upsertGenre(Handle handle,String name) {

        
        return handle.createQuery("""
                INSERT INTO genres (name)
                VALUES (:name)
                ON CONFLICT (name)
                DO UPDATE SET name = EXCLUDED.name
                RETURNING id
                """)
                .bind("name", name)
                .mapTo(Long.class)
                .one();
    }

    private long upsertKeyword(Handle handle,String name) {

        return handle.createQuery("""
                INSERT INTO keywords (name)
                VALUES (:name)
                ON CONFLICT (name)
                DO UPDATE SET name = EXCLUDED.name
                RETURNING id
                """)
                .bind("name", name)
                .mapTo(Long.class)
                .one();
    }

    private void addGenreToMovie(Handle handle, int movieId, long genreId) {

        handle.createUpdate("""
                INSERT INTO movie_genres (movie_id, genre_id)
                VALUES (:movieId, :genreId)
                ON CONFLICT DO NOTHING
                """)
                .bind("movieId", movieId)
                .bind("genreId", genreId)
                .execute();
    }

    private void addKeywordToMovie(Handle handle, int movieId, long keywordId) {

            handle.createUpdate("""
                INSERT INTO movie_keywords (movie_id, keyword_id)
                VALUES (:movieId, :keywordId)
                ON CONFLICT DO NOTHING
                """)
                .bind("movieId", movieId)
                .bind("keywordId", keywordId)
                .execute();
    }

    public boolean hasMovies() {
        return jdbi.withHandle(handle ->
                handle.createQuery("""
                        SELECT EXISTS (
                            SELECT 1 FROM movies
                        )
                        """)
                        .mapTo(Boolean.class)
                        .one()
        );
    }
    

    public int fillMissingPosterUrls(Map<Integer, String> posterUrls) {
        return jdbi.inTransaction(handle -> {
            List<Integer> missingIds = handle.createQuery(
                            "SELECT id FROM movies WHERE poster_url IS NULL")
                    .mapTo(Integer.class)
                    .list();

            var batch = handle.prepareBatch("""
                    UPDATE movies SET poster_url = :url
                    WHERE id = :id AND poster_url IS NULL
                    """);

            int count = 0;
            for (Integer id : missingIds) {
                String url = posterUrls.get(id);
                if (url != null) {
                    batch.bind("id", id).bind("url", url).add();
                    count++;
                }
            }
            if (count > 0) {
                batch.execute();
            }
            return count;
        });
    }
}
