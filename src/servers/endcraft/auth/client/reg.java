package servers.endcraft.auth.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class reg {
    private reg() { }

    public static void register(String login, String password) throws Exception {
        JsonObject body = new JsonObject();
        if (login == null || login.isBlank() || password == null || password.isEmpty()) { throw new IllegalArgumentException("Enter login and password"); }
        body.addProperty("username", login.trim());
        body.addProperty("password", password);
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.endcraft.ru/launcher-v2/register/index.php")).timeout(Duration.ofSeconds(25)).header("Content-Type", "application/json; charset=utf-8").header("Accept", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8)).build();
        HttpResponse<String> response = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(25)).build().send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        JsonObject result = JsonParser.parseString(response.body()).getAsJsonObject();
        if (response.statusCode() < 200 || response.statusCode() >= 300) { throw new IOException("Register HTTP " + response.statusCode()); }
        if (!result.has("success") || !result.get("success").getAsBoolean()) { throw new IOException(result.has("error") ? result.get("error").getAsString() : "Registration rejected"); }
    }
}
