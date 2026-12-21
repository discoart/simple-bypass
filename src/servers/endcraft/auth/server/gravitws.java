package servers.endcraft.auth.server;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import pro.gravit.launcher.base.Launcher;
import pro.gravit.launcher.base.request.auth.AuthRequest;
import pro.gravit.launcher.base.request.auth.GetAvailabilityAuthRequest;
import pro.gravit.launcher.base.request.websockets.ClientWebSocketService;
import pro.gravit.launcher.base.request.websockets.StdWebSocketService;
import pro.gravit.launcher.core.managers.GsonManager;

public final class gravitws {
    private static boolean initialized;

    private gravitws() { }

    public static StdWebSocketService connect() throws Exception {
        initLauncher();
        CompletableFuture<StdWebSocketService> connected;
        synchronized (ClientWebSocketService.class) {
            connected = StdWebSocketService.initWebSockets("wss://launcher.endcraft.ru/api");
        }
        StdWebSocketService service = connected.get(60, TimeUnit.SECONDS);
        service.reconnectCallback = () -> reconnect(service);
        return service;
    }

    private static synchronized void initLauncher() {
        if (initialized) return;
        Launcher.gsonManager = new GsonManager();
        Launcher.gsonManager.initGson();
        ClientWebSocketService.appendTypeAdapters(Launcher.gsonManager.gsonBuilder);
        Launcher.gsonManager.gson = Launcher.gsonManager.gsonBuilder.create();
        AuthRequest.registerProviders();
        GetAvailabilityAuthRequest.registerProviders();
        initialized = true;
    }

    private static void reconnect(StdWebSocketService service) throws IOException {
        try {
            service.connect();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        } catch (Exception e) {
            throw new IOException(e);
        }
    }
}
