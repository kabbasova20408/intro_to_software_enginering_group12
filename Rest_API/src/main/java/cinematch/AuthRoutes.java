package cinematch;

import cinematch.repositories.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import io.javalin.http.Context;
import org.mindrot.jbcrypt.BCrypt;

import java.util.Set;

public class AuthRoutes {

    private record RegisterInput(
            String username,
            String email,
            String password
    ) {}

    // Never expose the password hash in the API response.
    private record UserResponse(
            long id,
            String username,
            String email,
            String role
    ) {}

    private static final Set<String> ALLOWED_FIELDS =
            Set.of("username", "email", "password");

    private final UserRepository userRepository;
    private final ObjectMapper mapper = new ObjectMapper();

    public AuthRoutes(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void register(Javalin app) {
        app.post("/api/v1/auth/register", this::registerUser);
    }

    private void registerUser(Context ctx) {
        RegisterInput input = validate(ctx.body());

        if (userRepository.findByEmail(input.email()).isPresent()) {
            throw new ApiException(
                    409, "CONFLICT", "This email is already registered."
            );
        }

        if (userRepository.findByUsername(input.username()).isPresent()) {
            throw new ApiException(
                    409, "CONFLICT", "This username is already taken."
            );
        }

        String passwordHash = BCrypt.hashpw(
                input.password(),
                BCrypt.gensalt(12)
        );

        UserAccount user = userRepository.create(
                input.username(),
                input.email(),
                passwordHash
        );

        UserResponse response = new UserResponse(
                user.id(),
                user.username(),
                user.email(),
                user.role()
        );

        Respond.ok(
                ctx,
                201,
                "Account created successfully.",
                response
        );
    }

    private RegisterInput validate(String body) {
        if (body == null || body.isBlank()) {
            throw new ApiException(
                    400, "BAD_REQUEST", "Request body is required."
            );
        }

        JsonNode json;

        try {
            json = mapper.readTree(body);
        } catch (JsonProcessingException e) {
            throw new ApiException(
                    400, "BAD_REQUEST", "Request body is not valid JSON."
            );
        }

        if (json == null || !json.isObject()) {
            throw new ApiException(
                    400, "BAD_REQUEST", "Request body must be a JSON object."
            );
        }

        var fields = json.fieldNames();

        while (fields.hasNext()) {
            String field = fields.next();

            if (!ALLOWED_FIELDS.contains(field)) {
                throw new ApiException(
                        400, "BAD_REQUEST",
                        "Unknown field: " + field
                );
            }
        }

        JsonNode usernameNode = json.get("username");
        JsonNode emailNode = json.get("email");
        JsonNode passwordNode = json.get("password");

        if (usernameNode == null || !usernameNode.isTextual()
                || usernameNode.asText().isBlank()) {
            throw new ApiException(
                    400, "BAD_REQUEST", "A valid username is required."
            );
        }

        if (emailNode == null || !emailNode.isTextual()
                || emailNode.asText().isBlank()) {
            throw new ApiException(
                    400, "BAD_REQUEST", "A valid email is required."
            );
        }

        if (passwordNode == null || !passwordNode.isTextual()) {
            throw new ApiException(
                    400, "BAD_REQUEST", "A password is required."
            );
        }

        String username = usernameNode.asText().trim();
        String email = emailNode.asText().trim().toLowerCase();
        String password = passwordNode.asText();

        if (username.length() < 3 || username.length() > 50) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "Username must contain between 3 and 50 characters."
            );
        }

        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new ApiException(
                    400, "BAD_REQUEST", "Please provide a valid email address."
            );
        }

        if (email.length() > 255) {
            throw new ApiException(
                    400, "BAD_REQUEST", "Email must not exceed 255 characters."
            );
        }

        if (password.length() < 8 || password.length() > 72) {
            throw new ApiException(
                    400, "BAD_REQUEST",
                    "Password must contain between 8 and 72 characters."
            );
        }

        return new RegisterInput(username, email, password);
    }
}
