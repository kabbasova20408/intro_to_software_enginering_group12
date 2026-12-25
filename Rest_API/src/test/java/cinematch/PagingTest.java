package cinematch;

import io.javalin.http.Context;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PagingTest {
    @Test void usesDefaultsWhenParametersAreMissing() {
        Context ctx = mock(Context.class);
        when(ctx.queryParam("page")).thenReturn(null);
        when(ctx.queryParam("perPage")).thenReturn(null);
        assertArrayEquals(new int[]{1, 10}, Paging.read(ctx));
    }

    @Test void acceptsValidPagingValues() {
        Context ctx = mock(Context.class);
        when(ctx.queryParam("page")).thenReturn("3");
        when(ctx.queryParam("perPage")).thenReturn("25");
        assertArrayEquals(new int[]{3, 25}, Paging.read(ctx));
    }

    @Test void rejectsNonIntegerPage() {
        Context ctx = mock(Context.class);
        when(ctx.queryParam("page")).thenReturn("abc");
        when(ctx.queryParam("perPage")).thenReturn("10");
        assertThrows(ApiException.class, () -> Paging.read(ctx));
    }

    @Test void rejectsPageBelowOne() {
        Context ctx = mock(Context.class);
        when(ctx.queryParam("page")).thenReturn("0");
        when(ctx.queryParam("perPage")).thenReturn("10");
        assertThrows(ApiException.class, () -> Paging.read(ctx));
    }

    @Test void rejectsPerPageAbove100() {
        Context ctx = mock(Context.class);
        when(ctx.queryParam("page")).thenReturn("1");
        when(ctx.queryParam("perPage")).thenReturn("101");
        assertThrows(ApiException.class, () -> Paging.read(ctx));
    }

    @Test void slicesRequestedPage() {
        assertEquals(List.of("c", "d"), Paging.slice(List.of("a", "b", "c", "d", "e"), 2, 2));
    }

    @Test void returnsEmptySliceWhenPageIsPastEnd() {
        assertTrue(Paging.slice(List.of("a", "b"), 5, 10).isEmpty());
    }
}
