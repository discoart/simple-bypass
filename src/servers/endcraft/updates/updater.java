package servers.endcraft.updates;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;

public final class updater {
    private static byte[] bytes;
    private static Path file;

    private updater() { }

    public static synchronized byte[] bytes() throws Exception {
        if (bytes == null) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://launcher.endcraft.ru/Launcher.jar")).GET().build();
            HttpResponse<byte[]> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofByteArray());
            bytes = response.body();
        }
        return bytes;
    }

    public static synchronized Path file() throws Exception {
        if (file == null) {
            file = Files.createTempFile("endcraft-launcher-", ".jar");
            Files.write(file, bytes());
            file.toFile().deleteOnExit();
        }
        return file;
    }
}
