package cinematch;

import java.time.OffsetDateTime;

public record MovieList(
        long id,
        long userId,
        String name,
        ListType listType,
        boolean isPublic,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public enum ListType {
        WATCHED,
        LIKED,
        WATCH_LATER,
        CUSTOM
    }
}
