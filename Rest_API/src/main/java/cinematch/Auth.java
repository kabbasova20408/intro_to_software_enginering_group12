
package cinematch;

import cinematch.services.JwtService;
import io.javalin.http.Context;

public final class Auth {

    public record User(String id, boolean admin) { }

    private Auth() { }

    public static void check(Context ctx, JwtService jwtService) {

        String header = ctx.header("Authorization");

        if (header == null || header.isBlank()) {
            throw new ApiException(
                    401,
                    "UNAUTHORIZED",
                    "Token is missing. Send the header 'Authorization: Bearer <token>'."
            );
        }

        if (!header.startsWith("Bearer ")) {
            throw new ApiException(
                    401,
                    "UNAUTHORIZED",
                    "Authorization header must use the Bearer format."
            );
        }

        String token = header.substring(7).trim();

        if (token.isEmpty()) {
            throw new ApiException(
                    401,
                    "UNAUTHORIZED",
                    "Token is missing."
            );
        }

        try {
            JwtService.TokenData tokenData =
                    jwtService.verifyToken(token);

            User user = new User(
                    String.valueOf(tokenData.userId()),
                    "ADMIN".equals(tokenData.role())
            );

            ctx.attribute("user", user);

        } catch (Exception e) {
            throw new ApiException(
                    401,
                    "UNAUTHORIZED",
                    "The token is invalid or has expired."
            );
        }
    }
}
