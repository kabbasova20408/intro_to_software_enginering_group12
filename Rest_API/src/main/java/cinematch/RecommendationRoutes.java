
package cinematch;

import cinematch.repositories.RatingRepository;
import cinematch.repositories.MovieRepository;
import cinematch.services.JwtService;
import cinematch.services.RecommendationService;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.javalin.Javalin;
import io.javalin.http.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class RecommendationRoutes {

    private final RatingRepository ratingRepository;
    private final MovieRepository movieRepository;
    private final RecommendationService recommendationService;
    private final JwtService jwtService;

    private final ObjectMapper mapper = new ObjectMapper();

    public RecommendationRoutes(
            RatingRepository ratingRepository,
            MovieRepository movieRepository,
            RecommendationService recommendationService,
            JwtService jwtService) {

        this.ratingRepository = ratingRepository;
        this.movieRepository = movieRepository;
        this.recommendationService = recommendationService;
        this.jwtService = jwtService;
    }

    public void register(Javalin app) {

        // Personalized recommendations require authentication.
        app.before(
                "/api/v1/recommendations",
                ctx -> Auth.check(ctx, jwtService)
        );

        app.get(
                "/api/v1/recommendations",
                this::recommendations
        );

        app.get(
            "/api/v1/search/description",
            this::descriptionSearch
        );
        // Similar movies are publicly accessible.
        app.get(
                "/api/v1/movies/{id}/similar",
                this::similar
        );
    }

    /**
     * Retrieves the current user's ratings and requests
     * personalized recommendations from FastAPI.
     */
    private void recommendations(Context ctx) {

        Auth.User user = ctx.attribute("user");

        // Retrieve this user's ratings from PostgreSQL.
        List<Rating> ratings =
                ratingRepository.findAllByUser(user.id());

        // Ask FastAPI to calculate recommendations.
        JsonNode response = recommendationService.recommend(
                ratings,
                10,
                true
        );

        // Extract the items array and adapt it for React.
        List<Map<String, Object>> movies = extractItems(response);
        BusinessMonitoringStats.recordRecommendationRequest();

        Respond.ok(
                ctx,
                200,
                "Recommendations retrieved successfully.",
                movies
        );
    }

    private void descriptionSearch(Context ctx) {

        String query = ctx.queryParam("q");
        
        if (query == null || query.isBlank() || query.trim().length() < 3) {
            throw ApiException.validation(
                    "q",
                    "Description must contain at least 3 characters."
            );
        }
    
        JsonNode response = recommendationService.search(
                query.trim(),
                10
        );
    
        List<Map<String, Object>> movies = extractItems(response);
    
        Respond.ok(
                ctx,
                200,
                "Description search completed successfully.",
                movies
        );
    }

    /**
     * Retrieves movies similar to a specified movie.
     */
    private void similar(Context ctx) {

        int movieId;

        try {
            movieId = Integer.parseInt(ctx.pathParam("id"));

            if (movieId < 1) {
                throw new NumberFormatException();
            }

        } catch (NumberFormatException e) {

            throw ApiException.validation(
                    "id",
                    "Movie ID must be a positive integer."
            );
        }

        // Ask FastAPI for similar movies.
        JsonNode response = recommendationService.similar(
                movieId,
                10
        );

        List<Map<String, Object>> movies = extractItems(response);

        Respond.ok(
                ctx,
                200,
                "Similar movies retrieved successfully.",
                movies
        );
    }

    /**
     * Extracts FastAPI's items array and converts
     * its field names into the format expected by React.
     */
    private List<Map<String, Object>> extractItems(JsonNode response) {

        JsonNode items = response.path("items");

        if (!items.isArray()) {
            throw new ApiException(
                    502,
                    "INVALID_AI_RESPONSE",
                    "The AI service returned an invalid recommendation response."
            );
        }

        List<Map<String, Object>> movies = new ArrayList<>();

        for (JsonNode item : items) {

            Map<String, Object> movie = mapper.convertValue(
                    item,
                    new TypeReference<Map<String, Object>>() {}
            );
            // Retrieve the complete movie from PostgreSQL.
            // FastAPI returns recommendation data but does not include posterUrl.
            int movieId = item.path("id").asInt();
                    
            Movie fullMovie = movieRepository.findById(movieId);
                    
            if (fullMovie != null) {
                movie.put("posterUrl", fullMovie.posterUrl());
            }

            // Convert Python's snake_case to React's camelCase.
            Object voteAverage = movie.remove("vote_average");

            if (voteAverage != null) {
                movie.put("voteAverage", voteAverage);
            }

            Object basedOn = movie.remove("based_on");

            if (basedOn != null) {
                movie.put("basedOn", basedOn);
            }

            movies.add(movie);
        }

        return movies;
    }
}
