package servers.endcraft.auth.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import pro.gravit.launcher.base.events.request.AuthRequestEvent;
import pro.gravit.launcher.base.events.request.GetAvailabilityAuthRequestEvent;
import pro.gravit.launcher.base.request.auth.AuthRequest;
import pro.gravit.launcher.base.request.auth.GetAvailabilityAuthRequest;
import pro.gravit.launcher.base.request.auth.password.AuthPlainPassword;
import pro.gravit.launcher.base.request.websockets.StdWebSocketService;
import servers.endcraft.auth.server.gate;
import servers.endcraft.auth.server.gravitws;
import servers.endcraft.auth.server.join;
import servers.endcraft.spoofer.secureLevel;

public final class auth implements AutoCloseable {
    private StdWebSocketService ws;
    private long issuedAt;
    private String user;
    private String uid;
    private String token;

    public static final class AuthResult {
        public final String username;
        public final String uuid;
        public final String accessToken;

        private AuthResult(String username, String uuid, String accessToken) {
            this.username = username;
            this.uuid = uuid;
            this.accessToken = accessToken;
        }
    }

    public synchronized AuthResult authenticate(String login, String password) throws Exception {
        if (ws != null && !ws.isClosed() && System.currentTimeMillis() - issuedAt < 300000L) {
            return new AuthResult(user, uid, token);
        }
        Exception last = null;
        String stage = "connect";
        List<String> authNames = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                close();
                ws = gravitws.connect();
                System.out.println("[bypass] step: connected");
                stage = "gate";
                gate.check(ws);
                System.out.println("[bypass] step: gate ok");
                if (authNames == null) {
                    authNames = fetchAuthNames();
                    if (authNames.isEmpty()) authNames.add("std");
                    System.out.println("[bypass] auth methods: " + authNames);
                }
                stage = "auth";
                boolean ok = false;
                String error = null;
                for (String authId : authNames) {
                    try {
                        authenticateWith(login, password, authId);
                        ok = true;
                        System.out.println("[bypass] step: auth ok user=" + user + " auth_id=" + authId);
                        break;
                    } catch (Exception e) {
                        if (e instanceof InterruptedException || Thread.currentThread().isInterrupted()) {
                            Thread.currentThread().interrupt();
                            throw e;
                        }
                        error = e.getMessage();
                        System.out.println("[bypass] auth_id '" + authId + "' failed: " + e);
                        close();
                        ws = gravitws.connect();
                        gate.check(ws);
                    }
                }
                if (!ok) throw new IOException("all auth_ids failed: " + error);
                new secureLevel(ws).secureLevel();
                stage = "secureLevel";
                System.out.println("[bypass] step: secureLevel ok");
                issuedAt = System.currentTimeMillis();
                return new AuthResult(user, uid, token);
            } catch (Exception e) {
                last = e;
                System.out.println("[bypass] step: failed at " + stage + ": " + e);
                e.printStackTrace();
                close();
                if (e instanceof InterruptedException || Thread.currentThread().isInterrupted()) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
                if (attempt < 2) Thread.sleep(2000L);
            }
        }
        throw new IOException("bypass auth failed after retries (last stage: " + stage + "): " + last, last);
    }

    private void authenticateWith(String login, String password, String authId) throws Exception {
        AuthRequestEvent response = ws.requestSync(new AuthRequest(
                login, new AuthPlainPassword(password), authId, false, AuthRequest.ConnectTypes.CLIENT));
        user = response.playerProfile.username;
        uid = response.playerProfile.uuid.toString();
        token = response.accessToken;
    }

    private List<String> fetchAuthNames() throws Exception {
        GetAvailabilityAuthRequestEvent response = ws.requestSync(new GetAvailabilityAuthRequest());
        List<String> names = new ArrayList<>();
        for (GetAvailabilityAuthRequestEvent.AuthAvailability availability : response.list) {
            names.add(availability.name);
        }
        return names;
    }

    public synchronized String token() {
        return token;
    }

    public synchronized void joinServer(String serverId) throws Exception {
        join.joinServer(ws, user, token, serverId, issuedAt);
    }

    @Override
    public void close() {
        if (ws != null) {
            try {
                ws.close();
            } catch (Exception ignored) { }
            ws = null;
        }
    }
}
