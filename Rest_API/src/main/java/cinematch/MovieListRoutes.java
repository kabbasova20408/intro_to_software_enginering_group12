package cinematch;

import cinematch.repositories.MovieListRepository;
import cinematch.repositories.MovieRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import cinematch.services.JwtService;

public class MovieListRoutes {

    private final MovieListRepository movieListRepository;
    private final MovieRepository movieRepository;
    private final JwtService jwtService;
    private final ObjectMapper mapper = new ObjectMapper();

    public MovieListRoutes(
            MovieListRepository movieListRepository,
            MovieRepository movieRepository,
            JwtService jwtService
    ) {
        this.movieListRepository = movieListRepository;
        this.movieRepository = movieRepository;
        this.jwtService = jwtService;
    }

    public void register(Javalin app) {

        app.before("/api/v1/lists", ctx -> Auth.check(ctx, jwtService));
        app.before("/api/v1/lists/*", ctx -> Auth.check(ctx, jwtService));

        // Endpoints will be added here.
    }
}