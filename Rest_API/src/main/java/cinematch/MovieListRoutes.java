package cinematch;

import java.util.Set;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import cinematch.repositories.MovieListRepository;
import cinematch.repositories.MovieRepository;
import cinematch.services.JwtService;
import io.javalin.Javalin;
import io.javalin.http.Context;

public class MovieListRoutes {

    private final MovieListRepository movieListRepository;
    private final MovieRepository movieRepository;
    private final JwtService jwtService;
    private final ObjectMapper mapper = new ObjectMapper();
    private static final Set<String> ALLOWED_CREATE_FIELDS =
        Set.of("name", "isPublic");
    private static final Set<String> ALLOWED_UPDATE_FIELDS =
        Set.of("name", "isPublic");

    public MovieListRoutes(
            MovieListRepository movieListRepository,
            MovieRepository movieRepository,
            JwtService jwtService
    ) {
        this.movieListRepository = movieListRepository;
        this.movieRepository = movieRepository;
        this.jwtService = jwtService;
    }
    private record ListDetailResponse(
        MovieList list,
        java.util.List<Movie> movies
    ) {}
    private Auth.User requireAuth(Context ctx) {
        Auth.check(ctx, jwtService);
        return ctx.attribute("user");
    }

    public void register(Javalin app) {


        
        // Endpoints will be added here.
        
        app.get("/api/v1/lists", this::getLists);
        app.post("/api/v1/lists", this::createList);
        app.get("/api/v1/lists/public", this::getPublicLists);
        app.get("/api/v1/lists/{id}", this::getList);
        app.put("/api/v1/lists/{id}", this::updateList);
        app.delete("/api/v1/lists/{id}", this::deleteList);
        app.post("/api/v1/lists/{id}/movies", this::addMovie);
        app.delete("/api/v1/lists/{id}/movies/{movieId}", this::removeMovie);


    }
    private void getPublicLists(Context ctx) {
        var lists = movieListRepository.findAllPublic();

        Respond.ok(
            ctx,
            200,
            "Public movie lists retrieved successfully.",
            lists
        );
    }

    private void getLists(Context ctx) {
        Auth.User authUser = requireAuth(ctx);

        long userId = Long.parseLong(authUser.id());

        var lists = movieListRepository.findAllByUser(userId);

        Respond.ok(
                ctx,
                200,
                "Movie lists retrieved successfully.",
                lists
        );
    }
    private void createList(Context ctx) {
        Auth.User authUser = requireAuth(ctx);

        long userId = Long.parseLong(authUser.id());

        JsonNode json;

        try {
            json = mapper.readTree(ctx.body());
        } catch (JsonProcessingException e) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "Request body is not valid JSON."
            );
        }

        if (json == null || !json.isObject()) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "Request body must be a JSON object."
            );
        }

        var fields = json.fieldNames();

        while (fields.hasNext()) {
            String field = fields.next();

            if (!ALLOWED_CREATE_FIELDS.contains(field)) {
                throw new ApiException(
                        400, "BAD_REQUEST",
                        "Unknown field: " + field
                );
            }
        }

        JsonNode nameNode = json.get("name");
        JsonNode publicNode = json.get("isPublic");

        if (nameNode == null || !nameNode.isTextual()
                || nameNode.asText().isBlank()) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "A valid list name is required."
            );
        }

        if (nameNode.asText().trim().length() > 100) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "List name must not exceed 100 characters."
            );
        }

        if (publicNode != null && !publicNode.isBoolean()) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "isPublic must be a boolean."
            );
        }

        boolean isPublic = publicNode != null && publicNode.asBoolean();

        MovieList created = movieListRepository.create(
                userId,
                nameNode.asText().trim(),
                MovieList.ListType.CUSTOM,
                isPublic
        ).orElseThrow(() -> new ApiException(
                409,
                "LIMIT_REACHED",
                "You have reached the maximum limit of 50 lists."
        ));

        Respond.ok(
                ctx,
                201,
                "Custom list created successfully.",
                created
        );
    }
    private void getList(Context ctx) {
        String authorization = ctx.header("Authorization");
        Auth.User authUser = null;

        if (authorization != null && !authorization.isBlank()) {
            authUser = requireAuth(ctx);
        }

        long listId;

        try {
            listId = Long.parseLong(ctx.pathParam("id"));
        } catch (NumberFormatException e) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "Invalid list ID."
            );
        }

        if (listId <= 0) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "List ID must be positive."
            );
        }

        MovieList list = movieListRepository.findById(listId)
                .orElseThrow(() -> new ApiException(
                        404, "NOT_FOUND",
                        "Movie list not found."
                ));

        // Private lists can only be viewed by their owners.
        if (!list.isPublic()
            && (authUser == null
            || list.userId() != Long.parseLong(authUser.id()))) {
            throw new ApiException(
                    404, "NOT_FOUND",
                    "Movie list not found."
            );
        }

        var movieIds = movieListRepository.findMovieIdsByList(listId);

        var movies = movieIds.stream()
            .map(movieId -> movieRepository.findById(movieId))
            .filter(java.util.Objects::nonNull)
            .toList();

        ListDetailResponse response = new ListDetailResponse(
                list,
                movies
        );

        Respond.ok(
                ctx,
                200,
                "Movie list retrieved successfully.",
                response
        );
    }
    private void updateList(Context ctx) {
        Auth.User authUser = requireAuth(ctx);
        long userId = Long.parseLong(authUser.id());

        long listId;

        try {
            listId = Long.parseLong(ctx.pathParam("id"));
        } catch (NumberFormatException e) {
            throw new ApiException(
                    400, "BAD_REQUEST", "Invalid list ID."
            );
        }

        if (listId <= 0) {
            throw new ApiException(
                    400, "BAD_REQUEST", "List ID must be positive."
            );
        }

        MovieList existing = movieListRepository.findByIdAndUser(listId, userId)
                .orElseThrow(() -> new ApiException(
                        404, "NOT_FOUND", "Movie list not found."
                ));

        if (existing.listType() != MovieList.ListType.CUSTOM) {
            throw new ApiException(
                    403, "FORBIDDEN",
                    "Default lists cannot be modified."
            );
        }

        JsonNode json;

        try {
            json = mapper.readTree(ctx.body());
        } catch (JsonProcessingException e) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "Request body is not valid JSON."
            );
        }

        if (json == null || !json.isObject()) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "Request body must be a JSON object."
            );
        }

        var fields = json.fieldNames();

        while (fields.hasNext()) {
            String field = fields.next();

            if (!ALLOWED_UPDATE_FIELDS.contains(field)) {
                throw new ApiException(
                        400, "BAD_REQUEST",
                        "Unknown field: " + field
                );
            }
        }

        JsonNode nameNode = json.get("name");
        JsonNode publicNode = json.get("isPublic");

        if (nameNode == null || !nameNode.isTextual()
                || nameNode.asText().isBlank()) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "A valid list name is required."
            );
        }

        if (nameNode.asText().trim().length() > 100) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "List name must not exceed 100 characters."
            );
        }

        if (publicNode == null || !publicNode.isBoolean()) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "isPublic must be a boolean."
            );
        }

        MovieList updated = movieListRepository.update(
                listId,
                userId,
                nameNode.asText().trim(),
                publicNode.asBoolean()
        ).orElseThrow(() -> new ApiException(
                404, "NOT_FOUND", "Movie list not found."
        ));

        Respond.ok(
                ctx,
                200,
                "Movie list updated successfully.",
                updated
        );
    }
    private void deleteList(Context ctx) {
        Auth.User authUser = requireAuth(ctx);
        long userId = Long.parseLong(authUser.id());

        long listId;

        try {
            listId = Long.parseLong(ctx.pathParam("id"));
        } catch (NumberFormatException e) {
            throw new ApiException(
                    400, "BAD_REQUEST", "Invalid list ID."
            );
        }

        if (listId <= 0) {
            throw new ApiException(
                    400, "BAD_REQUEST", "List ID must be positive."
            );
        }

        MovieList existing = movieListRepository.findByIdAndUser(listId, userId)
                .orElseThrow(() -> new ApiException(
                        404, "NOT_FOUND", "Movie list not found."
                ));

        if (existing.listType() != MovieList.ListType.CUSTOM) {
            throw new ApiException(
                    403, "FORBIDDEN",
                    "Default lists cannot be deleted."
            );
        }

        boolean deleted = movieListRepository.delete(listId, userId);

        if (!deleted) {
            throw new ApiException(
                    404, "NOT_FOUND", "Movie list not found."
            );
        }

        Respond.ok(
                ctx,
                200,
                "Movie list deleted successfully.",
                null
        );
    }
    private void addMovie(Context ctx) {
        Auth.User authUser = requireAuth(ctx);
        long userId = Long.parseLong(authUser.id());

        long listId;

        try {
            listId = Long.parseLong(ctx.pathParam("id"));
        } catch (NumberFormatException e) {
            throw new ApiException(
                    400, "BAD_REQUEST", "Invalid list ID."
            );
        }

        if (listId <= 0) {
            throw new ApiException(
                    400, "BAD_REQUEST", "List ID must be positive."
            );
        }

        // Check that the list belongs to the authenticated user.
        movieListRepository.findByIdAndUser(listId, userId)
                .orElseThrow(() -> new ApiException(
                        404, "NOT_FOUND", "Movie list not found."
                ));

        JsonNode json;

        try {
            json = mapper.readTree(ctx.body());
        } catch (JsonProcessingException e) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "Request body is not valid JSON."
            );
        }

        if (json == null || !json.isObject()
                || json.get("movieId") == null
                || !json.get("movieId").canConvertToInt()) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "A valid movieId is required."
            );
        }

        if (json.size() != 1) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "Only movieId is allowed."
            );
        }

        int movieId = json.get("movieId").asInt();

        if (movieId <= 0) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "Movie ID must be positive."
            );
        }

        if (!movieRepository.exists(movieId)) {
            throw new ApiException(
                    404, "NOT_FOUND",
                    "Movie not found."
            );
        }

        boolean added = movieListRepository.addMovie(
                listId, userId, movieId
        );

        if (!added) {
            throw new ApiException(
                    409, "CONFLICT",
                    "This movie is already in the list."
            );
        }

        Respond.ok(
                ctx,
                201,
                "Movie added to list successfully.",
                null
        );
    }
    private void removeMovie(Context ctx) {
        Auth.User authUser = requireAuth(ctx);
        long userId = Long.parseLong(authUser.id());

        long listId;
        int movieId;

        try {
            listId = Long.parseLong(ctx.pathParam("id"));
            movieId = Integer.parseInt(ctx.pathParam("movieId"));
        } catch (NumberFormatException e) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "Invalid list ID or movie ID."
            );
        }

        if (listId <= 0 || movieId <= 0) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "List ID and movie ID must be positive."
            );
        }

        // Verify list ownership.
        movieListRepository.findByIdAndUser(listId, userId)
                .orElseThrow(() -> new ApiException(
                        404, "NOT_FOUND",
                        "Movie list not found."
                ));

        boolean removed = movieListRepository.removeMovie(
                listId, userId, movieId
        );

        if (!removed) {
            throw new ApiException(
                    404, "NOT_FOUND",
                    "Movie was not found in this list."
            );
        }

        Respond.ok(
                ctx,
                200,
                "Movie removed from list successfully.",
                null
        );
    }

}