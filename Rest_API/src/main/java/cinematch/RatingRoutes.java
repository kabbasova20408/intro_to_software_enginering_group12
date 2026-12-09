package cinematch;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import io.javalin.http.Context;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cinematch.repositories.MovieRepository;
import cinematch.repositories.RatingRepository;
import cinematch.services.JwtService;



public class RatingRoutes {

    private record RatingInput(int movieId, int score, String comment) { }

    private static final Set<String> ALLOWED_FIELDS =
            Set.of("movieId", "score", "comment");
    
    private final MovieRepository movieRepository;
    private final RatingRepository ratingRepository;
    private final JwtService jwtService;
    private final ObjectMapper mapper = new ObjectMapper();
    
    public RatingRoutes(
            MovieRepository movieRepository,
            RatingRepository ratingRepository,
            JwtService jwtService) {
            
        this.movieRepository = movieRepository;
        this.ratingRepository = ratingRepository;
        this.jwtService = jwtService;
    }


    public void register(Javalin app) {
        app.before("/api/v1/ratings", ctx -> Auth.check(ctx, jwtService));
        app.before("/api/v1/ratings/*", ctx -> Auth.check(ctx, jwtService));

        app.get("/api/v1/ratings", this::list);
        app.get("/api/v1/ratings/{id}", this::getOne);
        app.post("/api/v1/ratings", this::create);
        app.put("/api/v1/ratings/{id}", this::update);
        app.delete("/api/v1/ratings/{id}", this::delete);
    }

    
    private void list(Context ctx) {
        Auth.User user = ctx.attribute("user");
        int[] paging = Paging.read(ctx);

        List<Rating> visible = user.admin()
                ? ratingRepository.findAll()
                : ratingRepository.findAllByUser(user.id());

        Respond.list(ctx, "Ratings retrieved successfully.",
                Paging.slice(visible, paging[0], paging[1]),
                visible.size(), paging[0], paging[1]);
    }

    private void getOne(Context ctx) {
        Rating rating = findAllowed(ctx);
        Respond.ok(ctx, 200, "Rating retrieved successfully.", rating);
    }

    private void create(Context ctx) {
        Auth.User user = ctx.attribute("user");
        RatingInput input = validate(ctx.body());

        checkDuplicate(user.id(), input.movieId(), null);

        Rating rating = new Rating(
                null,
                input.movieId(),
                input.score(),
                input.comment(),
                user.id()
        );

        Rating saved = ratingRepository.create(rating);

        Respond.ok(ctx, 201, "Rating created successfully.", saved);
    }

    private void update(Context ctx) {
        Rating existing = findAllowed(ctx);
        RatingInput input = validate(ctx.body());

        checkDuplicate(
                existing.ownerId(),
                input.movieId(),
                existing.id()
        );

        long ratingId = parseRatingId(existing.id());
        long ownerId = Long.parseLong(existing.ownerId());

        Rating updated = ratingRepository.update(
                ratingId,
                ownerId,
                input.movieId(),
                input.score(),
                input.comment()
        ).orElseThrow(() ->
                new ApiException(404, "NOT_FOUND",
                        "Rating with id '" + existing.id() + "' was not found.")
        );

        Respond.ok(ctx, 200, "Rating updated successfully.", updated);
    }

    private void delete(Context ctx) {
        Rating existing = findAllowed(ctx);

        long ratingId = parseRatingId(existing.id());
        long ownerId = Long.parseLong(existing.ownerId());

        boolean deleted = ratingRepository.delete(ratingId, ownerId);

        if (!deleted) {
            throw new ApiException(404, "NOT_FOUND",
                    "Rating with id '" + existing.id() + "' was not found.");
        }

        Respond.ok(ctx, 200, "Rating deleted successfully.", null);
    }

    private Rating findAllowed(Context ctx) {
        Auth.User user = ctx.attribute("user");
        String id = ctx.pathParam("id");

        long ratingId = parseRatingId(id);

        Rating rating = user.admin()
                ? ratingRepository.findById(ratingId).orElse(null)
                : ratingRepository.findByIdAndUser(
                        ratingId, Long.parseLong(user.id())
                ).orElse(null);

        if (rating == null) {
            throw new ApiException(
                    404, "NOT_FOUND",
                    "Rating with id '" + id + "' was not found."
            );
        }

        return rating;
    }

    private long parseRatingId(String id) {
        try {
            String numericId = id.startsWith("rating_")
                    ? id.substring("rating_".length())
                    : id;

            long parsed = Long.parseLong(numericId);

            if (parsed < 1) {
                throw new NumberFormatException();
            }

            return parsed;

        } catch (NumberFormatException e) {
            throw new ApiException(
                    404, "NOT_FOUND",
                    "Rating with id '" + id + "' was not found."
            );
        }
    }

    private void checkDuplicate(
            String ownerId, int movieId, String ignoreId) {

        Long ignoredRatingId = ignoreId == null
                ? null
                : parseRatingId(ignoreId);

        boolean duplicate = ratingRepository.existsByUserAndMovie(
                Long.parseLong(ownerId),
                movieId,
                ignoredRatingId
        );

        if (duplicate) {
            throw new ApiException(
                    409,
                    "CONFLICT",
                    "A rating for this movie already exists for this user."
            );
        }
    }


    private RatingInput validate(String body) {
        if (body == null || body.isBlank()) {
            throw new ApiException(400, "BAD_REQUEST", "Request body is required and must be valid JSON.");
        }
        JsonNode json;
        try {
            json = mapper.readTree(body);
        } catch (JsonProcessingException e) {
            throw new ApiException(400, "BAD_REQUEST", "Request body is not valid JSON.");
        }
        if (json == null || !json.isObject()) {
            throw new ApiException(400, "BAD_REQUEST", "Request body must be a JSON object.");
        }

        List<Map<String, String>> details = new ArrayList<>();

        Iterator<String> names = json.fieldNames();
        while (names.hasNext()) {
            String name = names.next();
            if (!ALLOWED_FIELDS.contains(name)) {
                details.add(ApiException.detail(name, "Unknown field. Allowed fields: movieId, score, comment."));
            }
        }

        Integer movieId = intField(json, "movieId", details);
        if (movieId != null) {
            if (movieId < 1) {
                details.add(ApiException.detail("movieId", "movieId must be a positive integer."));
            } else if (!movieRepository.exists(movieId)) {
                details.add(ApiException.detail("movieId", "Movie with this id does not exist."));
            }
        }

        Integer score = intField(json, "score", details);
        if (score != null && (score < 1 || score > 5)) {
            details.add(ApiException.detail("score", "score must be between 1 and 5."));
        }

        String comment = null;
        JsonNode commentNode = json.get("comment");
        if (commentNode != null && !commentNode.isNull()) {
            if (!commentNode.isTextual()) {
                details.add(ApiException.detail("comment", "comment must be text."));
            } else {
                comment = commentNode.asText();
                if (comment.length() > 500) {
                    details.add(ApiException.detail("comment", "comment must not exceed 500 characters."));
                }
            }
        }

        if (!details.isEmpty()) {
            throw ApiException.validation(details);
        }
        return new RatingInput(movieId, score, comment);
    }

    private Integer intField(JsonNode json, String name, List<Map<String, String>> details) {
        JsonNode node = json.get(name);
        if (node == null || node.isNull()) {
            details.add(ApiException.detail(name, name + " is required."));
            return null;
        }
        if (!node.isIntegralNumber() || !node.canConvertToInt()) {
            details.add(ApiException.detail(name, name + " must be an integer."));
            return null;
        }
        return node.intValue();
    }
}
