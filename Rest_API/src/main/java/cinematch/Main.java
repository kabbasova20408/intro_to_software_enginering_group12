package cinematch;

import java.util.Map;

import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.postgres.PostgresPlugin;

import com.zaxxer.hikari.HikariDataSource;

import cinematch.config.DatabaseConfig;
import cinematch.db.DatabaseInitializer;
import cinematch.repositories.MovieListRepository;
import cinematch.repositories.MovieRepository;
import cinematch.repositories.RatingRepository;
import cinematch.repositories.UserRepository;
import cinematch.services.JwtService;
import cinematch.services.MovieImporter;
import cinematch.services.RecommendationService;
import cinematch.services.TelegramNotificationService;
import io.javalin.Javalin;
import io.javalin.http.HttpResponseException;

public class Main {

    public static void main(String[] args) {
        // Initialize PostgreSQL connection
        HikariDataSource dataSource = DatabaseConfig.createDataSource();

        // Create database tables through Flyway
        DatabaseInitializer.initialize(dataSource);

        // Initialize JDBI
        Jdbi jdbi = Jdbi.create(dataSource)
        .installPlugin(new PostgresPlugin());
        
        RatingRepository ratingRepository = new RatingRepository(jdbi);
        UserRepository userRepository = new UserRepository(jdbi);
        JwtService jwtService = new JwtService();
        TelegramNotificationService telegramNotificationService =
        new TelegramNotificationService();
        MovieListRepository movieListRepository = new MovieListRepository(jdbi);

        

        MovieRepository movieRepository = new MovieRepository(jdbi);
        RecommendationService recommendationService =
        new RecommendationService();

        MovieImporter movieImporter = new MovieImporter(movieRepository);

        if (!movieRepository.hasMovies()) {
            System.out.println("Movies table is empty. Starting movie import...");
        
            int importedCount = movieImporter.importAll();
        
            System.out.println("Movie import completed. Total movies: " + importedCount);
        } else {
            System.out.println("Movies already exist in database. Skipping import.");
        }
        int postersFilled = movieImporter.fillMissingPosters();
        if (postersFilled > 0) {
            System.out.println("Poster URLs added to " + postersFilled + " movies.");
        }

        System.out.println("CineMatch database initialized successfully!");
        // Synchronize PostgreSQL movie catalogue with FastAPI.
        System.out.println("Synchronizing movie catalogue with AI service...");
            
        var syncResult = recommendationService.synchronizeCatalogue(
                movieRepository.findAll()
        );
        
        System.out.println(
                "AI catalogue synchronization completed. Movies loaded: "
                        + syncResult.path("movies_loaded").asInt()
        );

        Javalin app = Javalin.create(config -> {
                    config.http.prefer405over404 = true;
                });
                // Start measuring backend request duration.
        app.before(ctx -> {
            ctx.attribute("requestStartTime", System.nanoTime());
        });

        // Record completed backend requests.
        app.after(ctx -> {
            Long start = ctx.attribute("requestStartTime");
        
            if (start != null) {
                long durationMs =
                        (System.nanoTime() - start) / 1_000_000;
            
                BackendMonitoringStats.record(
                        ctx.statusCode(),
                        durationMs
                );
            }
        });

        app.get("/monitoring/stats", ctx -> {
            Respond.ok(
                    ctx,
                    200,
                    "Backend monitoring statistics.",
                    Map.of(
                            "errors_5xx_last_5m",
                            BackendMonitoringStats.getErrors5xxLast5m(),
                    
                            "backend_latency_ms_avg_5m",
                            BackendMonitoringStats.getAverageLatencyLast5m(),

                            "accounts_over_failed_login_threshold",
                            FailedLoginStats.getAccountsOverThreshold(),

                            "total_failed_logins_last_5m",
                            FailedLoginStats.getTotalFailedAttempts(),

                            "recommendation_requests_last_24h",
                            BusinessMonitoringStats.getRecommendationRequestsLast24h()
                    )
            );
        });

        app.get("/health/db", ctx -> {

            Integer result = jdbi.withHandle(handle ->
                    handle.createQuery("SELECT 1")
                            .mapTo(Integer.class)
                            .one()
            );
        
            Respond.ok(
                    ctx,
                    200,
                    "Database connection is healthy.",
                    Map.of(
                            "status", "UP",
                            "database", "CONNECTED"
                    )
            );
        });

        
        Greeting.register(app);
        new MovieRoutes(movieRepository).register(app);
        new RatingRoutes(movieRepository, ratingRepository, jwtService).register(app);
        new RecommendationRoutes(
                ratingRepository,
                movieRepository,
                recommendationService,
                jwtService
        ).register(app);
        new AuthRoutes(
                userRepository,
                movieListRepository,
                jwtService
        ).register(app);
        new MovieListRoutes(
                movieListRepository,
                movieRepository,
                jwtService
        ).register(app);
        app.get("/health", ctx -> Respond.ok(ctx, 200, "Service is healthy.", Map.of("status", "UP")));


        app.exception(ApiException.class, (e, ctx) ->
                Respond.error(ctx, e.status, e.code, e.getMessage(), e.details));

        app.exception(HttpResponseException.class, (e, ctx) -> {
            int status = e.getStatus();
            if (status == 404) {
                Respond.error(ctx, 404, "NOT_FOUND", "Endpoint not found.", null);
            } else if (status == 405) {
                Respond.error(ctx, 405, "METHOD_NOT_ALLOWED",
                        "This HTTP method is not supported for this endpoint.", null);
            } else {
                Respond.error(ctx, status, "BAD_REQUEST", "The request could not be processed.", null);
            }
        });

        app.exception(Exception.class, (e, ctx) -> {
            e.printStackTrace(); // goes to the server console only, never to the client
            Respond.error(ctx, 500, "INTERNAL_ERROR", "An unexpected error occurred.", null);
        });

        app.error(404, ctx -> {
            if (ctx.attribute("errorHandled") == null) {
                Respond.error(ctx, 404, "NOT_FOUND", "Endpoint not found.", null);
            }
        });
        app.error(405, ctx -> {
            if (ctx.attribute("errorHandled") == null) {
                Respond.error(ctx, 405, "METHOD_NOT_ALLOWED",
                        "This HTTP method is not supported for this endpoint.", null);
            }
        });

        app.start(8080);
    }
}
