package servers.endcraft.auth.server;

import pro.gravit.launcher.base.events.request.JoinServerRequestEvent;
import pro.gravit.launcher.base.request.auth.JoinServerRequest;
import pro.gravit.launcher.base.request.websockets.StdWebSocketService;

public final class join {
    private join() { }

    public static void joinServer(StdWebSocketService ws, String username, String token,
                                  String serverId, long issuedAt) throws Exception {
        if (System.currentTimeMillis() - issuedAt > 300000L) {
            throw new IllegalStateException("session expired");
        }
        JoinServerRequestEvent response = ws.requestSync(new JoinServerRequest(username, token, serverId));
        if (!response.allow) throw new IllegalStateException("join rejected");
    }
}
