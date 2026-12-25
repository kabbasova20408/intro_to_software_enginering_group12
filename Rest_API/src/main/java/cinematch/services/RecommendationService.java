package cinematch.services;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import cinematch.ApiException;
import cinematch.Movie;
import cinematch.Rating;
public class RecommendationService {

    private final String baseUrl;

    private final HttpClient httpClient;

    private final ObjectMapper mapper;

    public RecommendationService() {

        // Read the FastAPI URL from an environment variable.
        // Use localhost:8000 when no variable is configured.
        String configuredUrl = System.getenv("AI_SERVICE_URL");

        if (configuredUrl == null || configuredUrl.isBlank()) {
            configuredUrl = "http://localhost:8000";
        }

        // Remove a trailing slash if one exists.
        this.baseUrl = configuredUrl.replaceAll("/+$", "");

        this.mapper = new ObjectMapper();

        
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
            
    }

    /**
 * Sends the complete movie catalogue from PostgreSQL to FastAPI.
 */
    public JsonNode synchronizeCatalogue(List<Movie> movies) {

        if (movies == null || movies.isEmpty()) {
            throw new IllegalArgumentException(
                    "Cannot synchronize an empty movie catalogue."
            );
        }

        String apiKey = System.getenv("AI_INTERNAL_API_KEY");

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "Missing required environment variable: AI_INTERNAL_API_KEY"
            );
        }

        // Create the request body: { "movies": [...] }
        ObjectNode requestBody = mapper.createObjectNode();

        requestBody.set(
                "movies",
                mapper.valueToTree(movies)
        );

        return sendRequest(
                "/internal/catalogue",
                "PUT",
                requestBody,
                apiKey
        );
    }

    /**
     * Sends the authenticated user's ratings to FastAPI
     * and retrieves personalized recommendations.
     */
    public JsonNode recommend(
            List<Rating> ratings,
            int limit,
            boolean explain) {

        if (limit < 1 || limit > 50) {
            throw new IllegalArgumentException(
                    "Recommendation limit must be between 1 and 50."
            );
        }

        // Build the JSON request expected by FastAPI.
        ObjectNode requestBody = mapper.createObjectNode();

        ArrayNode items = requestBody.putArray("items");

        for (Rating rating : ratings) {

            ObjectNode item = items.addObject();

            item.put("movie_id", rating.movieId());
            item.put("rating", rating.score());
        }

        requestBody.put("limit", limit);
        requestBody.put("explain", explain);

        return sendRequest(
                "/recommend",
                "POST",
                requestBody
        );
    }

    public JsonNode search(String query, int limit) {

        if (query == null || query.isBlank() || query.length() < 3) {
            throw ApiException.validation(
                    "query",
                    "Description must contain at least 3 characters."
            );
        }
    
        if (limit < 1 || limit > 50) {
            throw new IllegalArgumentException(
                    "Search limit must be between 1 and 50."
            );
        }
    
        String encodedQuery = URLEncoder.encode(
                query.trim(),
                StandardCharsets.UTF_8
        );
    
        return sendRequest(
                "/search?q=" + encodedQuery + "&limit=" + limit,
                "GET",
                null
        );
    }

    /**
     * Requests movies similar to the specified movie.
     */
    public JsonNode similar(int movieId, int limit) {

        if (movieId <= 0) {
            throw new IllegalArgumentException(
                    "Movie ID must be positive."
            );
        }

        if (limit < 1 || limit > 50) {
            throw new IllegalArgumentException(
                    "Similar movie limit must be between 1 and 50."
            );
        }

        String path = "/movies/" + movieId + "/similar"
                + "?limit=" + limit;

        return sendRequest(path, "GET", null);
    }

    /**
     * Sends an HTTP request to the FastAPI service.
     */
    
    private JsonNode sendRequest(
            String path,
            String method,
            JsonNode body) {

        return sendRequest(path, method, body, null);
    }


    private JsonNode sendRequest(
            String path,
            String method,
            JsonNode body,
            String apiKey) {

        try {

            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(120))
                    .header("Accept", "application/json");

            // Add internal API key when provided.
            if (apiKey != null && !apiKey.isBlank()) {
                builder.header("X-Internal-API-Key", apiKey);
            }

            if ("POST".equals(method) || "PUT".equals(method)) {

                String jsonBody = mapper.writeValueAsString(body);

                builder.header(
                        "Content-Type",
                        "application/json"
                );

                if ("POST".equals(method)) {
                    builder.POST(
                            HttpRequest.BodyPublishers.ofString(jsonBody)
                    );
                } else {
                    builder.PUT(
                            HttpRequest.BodyPublishers.ofString(jsonBody)
                    );
                }

            } else if ("GET".equals(method)) {

                builder.GET();

            } else {
                throw new IllegalArgumentException(
                        "Unsupported HTTP method: " + method
                );
            }

            HttpRequest request = builder.build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            int statusCode = response.statusCode();

            if (statusCode < 200 || statusCode >= 300) {

                throw new ApiException(
                        502,
                        "AI_SERVICE_ERROR",
                        "AI service returned HTTP " + statusCode
                                + ": " + response.body()
                );
            }

            return mapper.readTree(response.body());

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new ApiException(
                    502,
                    "AI_SERVICE_INTERRUPTED",
                    "Connection to AI service was interrupted."
            );

        } catch (IOException e) {

            throw new ApiException(
                    502,
                    "AI_SERVICE_UNAVAILABLE",
                    "Could not communicate with AI service."
            );
        }
    }

}
