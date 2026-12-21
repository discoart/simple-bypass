package servers.endcraft.spoofer;

import java.security.SecureRandom;
import java.util.UUID;

import pro.gravit.launcher.base.request.secure.HardwareReportRequest;

final class hwid {
    static void apply(HardwareReportRequest.HardwareInfo hardware) {
        hardware.hwDiskId = "Disk-" + UUID.randomUUID();
        byte[] noise = new byte[19];
        new SecureRandom().nextBytes(noise);
        System.arraycopy(noise, 0, hardware.displayId, hardware.displayId.length - 20, noise.length);
        int checksum = 0;
        for (int i = hardware.displayId.length - 128; i < hardware.displayId.length - 1; i++) {
            checksum += hardware.displayId[i] & 0xff;
        }
        hardware.displayId[hardware.displayId.length - 1] = (byte) -checksum;
    }
}
