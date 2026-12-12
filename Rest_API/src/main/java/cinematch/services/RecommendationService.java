package cinematch.services;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import cinematch.ApiException;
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
                .connectTimeout(Duration.ofSeconds(5))
                .build();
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

        try {

            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(60))
                    .header("Accept", "application/json");

            if ("POST".equals(method)) {

                String jsonBody = mapper.writeValueAsString(body);

                builder.header(
                        "Content-Type",
                        "application/json"
                );

                builder.POST(
                        HttpRequest.BodyPublishers.ofString(jsonBody)
                );

            } else {

                builder.GET();
            }

            HttpRequest request = builder.build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            int statusCode = response.statusCode();

            // Handle unsuccessful responses from FastAPI.
            if (statusCode < 200 || statusCode >= 300) {

                if (statusCode == 404) {
                    throw new ApiException(
                            404,
                            "MOVIE_NOT_FOUND",
                            "The requested movie was not found by the AI service."
                    );
                }

                throw new ApiException(
                        502,
                        "AI_SERVICE_ERROR",
                        "The AI service returned an unsuccessful response."
                );
            }

            // Convert the response JSON into a JsonNode.
            return mapper.readTree(response.body());

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new ApiException(
                    502,
                    "AI_SERVICE_INTERRUPTED",
                    "The connection to the AI service was interrupted."
            );

        } catch (IOException e) {

            throw new ApiException(
                    502,
                    "AI_SERVICE_UNAVAILABLE",
                    "Could not communicate with the AI service."
            );
        }
    }
}
