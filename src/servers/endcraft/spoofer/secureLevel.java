package servers.endcraft.spoofer;

import java.security.Signature;
import java.security.KeyPair;

import pro.gravit.launcher.base.events.request.GetSecureLevelInfoRequestEvent;
import pro.gravit.launcher.base.events.request.VerifySecureLevelKeyRequestEvent;
import pro.gravit.launcher.base.request.secure.GetSecureLevelInfoRequest;
import pro.gravit.launcher.base.request.secure.HardwareReportRequest;
import pro.gravit.launcher.base.request.secure.VerifySecureLevelKeyRequest;
import pro.gravit.launcher.base.request.websockets.StdWebSocketService;

public class secureLevel {
    private final StdWebSocketService ws;

    public secureLevel(StdWebSocketService ws) {
        this.ws = ws;
    }

    public void secureLevel() throws Exception {
        GetSecureLevelInfoRequestEvent info = ws.requestSync(new GetSecureLevelInfoRequest());
        KeyPair keys = api.keys();
        Signature signature = Signature.getInstance("SHA256withECDSA");
        signature.initSign(keys.getPrivate());
        signature.update(info.verifySecureKey);
        VerifySecureLevelKeyRequestEvent verify = ws.requestSync(new VerifySecureLevelKeyRequest(keys.getPublic().getEncoded(), signature.sign()));
        HardwareReportRequest hardware = new HardwareReportRequest();
        if (verify.needHardwareInfo) hardware.hardware = api.hardwareInfo(!verify.onlyStatisticInfo);
        ws.requestSync(hardware);
    }
}
