package cinematch;

public record UserAccount(
        long id,
        String username,
        String email,
        String passwordHash,
        String role
) {
}