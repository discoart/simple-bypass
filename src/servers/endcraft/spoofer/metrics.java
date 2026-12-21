/*
 * Probably useless, but anyways, it's sending fake metrics
 */

package servers.endcraft.spoofer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public class metrics {
    public static void spoofMetric(String username) {
        Thread worker = new Thread(() -> {
            String[] stages = {"menu", "network-click", "server-click", "single-click"};
            for (int i = 0; i < stages.length; i++) {
                if (i > 0) {
                    try { Thread.sleep(4000); }
                    catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
                }
                send(username, stages[i]);
            }
        });
        worker.setDaemon(true);
        worker.start();
    }

    private static void send(String username, String stage) {
        String url = "https://api.endcraft.ru/analytic/index.php?username=" + username + "&stage=" + stage + "&data=1.21";
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "zLauncher/2.0").GET().build();
        HttpClient.newBuilder().build().sendAsync(request, HttpResponse.BodyHandlers.discarding());
    }
}
