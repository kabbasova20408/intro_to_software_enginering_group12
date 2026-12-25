package cinematch;

import cinematch.repositories.MovieRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MovieRoutesTest {
    private MovieRepository movies;
    private Javalin app;
    private HttpClient client;
    private ObjectMapper mapper;
    private String baseUrl;

    @BeforeEach
    void setUp() {
        movies = mock(MovieRepository.class);
        client = HttpClient.newHttpClient();
        mapper = new ObjectMapper();

        Movie inception = new Movie(1, "Inception", "Inception", "Dream heist", "Your mind is the scene", List.of("Action", "Sci-Fi"), List.of("dream"), "2010-07-15", 2010, 148, 8.8, 20000, 100.0, "en", 160000000L, 800000000L, null, "Released", null);
        Movie interstellar = new Movie(2, "Interstellar", "Interstellar", "Space travel", null, List.of("Adventure", "Sci-Fi"), List.of("space"), "2014-11-07", 2014, 169, 8.6, 18000, 90.0, "en", 165000000L, 700000000L, null, "Released", null);
        when(movies.findAll()).thenReturn(List.of(inception, interstellar));
        when(movies.findById(1)).thenReturn(inception);
        when(movies.findById(2)).thenReturn(interstellar);
        when(movies.findById(999)).thenReturn(null);

        app = Javalin.create(config -> config.showJavalinBanner = false);
        app.exception(ApiException.class, (e, ctx) -> Respond.error(ctx, e.status, e.code, e.getMessage(), e.details));
        new MovieRoutes(movies).register(app);
        app.start(0);
        baseUrl = "http://localhost:" + app.port();
    }

    @AfterEach
    void tearDown() { if (app != null) app.stop(); }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(baseUrl + path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test void returnsAllMovies() throws Exception {
        var response = get("/api/v1/movies");
        JsonNode body = mapper.readTree(response.body());
        assertEquals(200, response.statusCode());
        assertTrue(body.get("success").asBoolean());
        assertEquals(2, body.get("data").size());
        assertEquals(2, body.get("meta").get("total").asInt());
    }

    @Test void searchesTitleCaseInsensitively() throws Exception {
        var response = get("/api/v1/movies?search=inception");
        JsonNode body = mapper.readTree(response.body());
        assertEquals(200, response.statusCode());
        assertEquals(1, body.get("data").size());
        assertEquals("Inception", body.get("data").get(0).get("title").asText());
    }

    @Test void filtersByGenre() throws Exception {
        var response = get("/api/v1/movies?genre=Adventure");
        JsonNode body = mapper.readTree(response.body());
        assertEquals(200, response.statusCode());
        assertEquals(1, body.get("data").size());
        assertEquals("Interstellar", body.get("data").get(0).get("title").asText());
    }

    @Test void filtersByYear() throws Exception {
        var response = get("/api/v1/movies?year=2010");
        JsonNode body = mapper.readTree(response.body());
        assertEquals(200, response.statusCode());
        assertEquals(1, body.get("data").size());
        assertEquals(2010, body.get("data").get(0).get("year").asInt());
    }

    @Test void combinesSearchGenreAndYearFilters() throws Exception {
        var response = get("/api/v1/movies?search=dream&genre=Sci-Fi&year=2010");
        JsonNode body = mapper.readTree(response.body());
        assertEquals(200, response.statusCode());
        assertEquals(1, body.get("data").size());
    }

    @Test void returnsEmptyArrayWhenNothingMatches() throws Exception {
        var response = get("/api/v1/movies?search=not-a-real-film");
        JsonNode body = mapper.readTree(response.body());
        assertEquals(200, response.statusCode());
        assertEquals(0, body.get("data").size());
    }

    @Test void returnsMovieDetails() throws Exception {
        var response = get("/api/v1/movies/1");
        JsonNode body = mapper.readTree(response.body());
        assertEquals(200, response.statusCode());
        assertEquals("Inception", body.get("data").get("title").asText());
    }

    @Test void returns404ForUnknownMovie() throws Exception {
        var response = get("/api/v1/movies/999");
        JsonNode body = mapper.readTree(response.body());
        assertEquals(404, response.statusCode());
        assertFalse(body.get("success").asBoolean());
        assertEquals("NOT_FOUND", body.get("error").get("code").asText());
    }

    @Test void rejectsNonNumericMovieId() throws Exception {
        var response = get("/api/v1/movies/abc");
        assertEquals(400, response.statusCode());
    }

    @Test void rejectsNonNumericYear() throws Exception {
        var response = get("/api/v1/movies?year=twenty");
        assertEquals(400, response.statusCode());
    }

    @Test void rejectsPageZero() throws Exception {
        var response = get("/api/v1/movies?page=0");
        assertEquals(400, response.statusCode());
    }

    @Test void rejectsPerPageAboveMaximum() throws Exception {
        var response = get("/api/v1/movies?perPage=101");
        assertEquals(400, response.statusCode());
    }

    @Test void paginatesResults() throws Exception {
        var response = get("/api/v1/movies?page=2&perPage=1");
        JsonNode body = mapper.readTree(response.body());
        assertEquals(200, response.statusCode());
        assertEquals(1, body.get("data").size());
        assertEquals(2, body.get("meta").get("page").asInt());
    }
}
