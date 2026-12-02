package ru.pstu.smartplanner;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Response;

public class ApiClientTest {
    private static final MediaType JSON = MediaType.get("application/json");

    @Test
    public void distinguishesMissingServerRoutesFromMissingUserData() {
        assertTrue(ApiClient.isMissingRoute(notFound("{\"detail\":\"Not Found\"}")));
        assertFalse(ApiClient.isMissingRoute(notFound("{\"detail\":\"Homework not found\"}")));
        assertFalse(ApiClient.isMissingRoute(notFound("{\"detail\":\"Schedule is not selected\"}")));
        assertFalse(ApiClient.isMissingRoute(notFound("<html>Not Found</html>")));
    }

    private static Response<Void> notFound(String body) {
        return Response.error(404, ResponseBody.create(body, JSON));
    }
}
