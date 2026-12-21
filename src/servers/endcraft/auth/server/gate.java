package servers.endcraft.auth.server;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import pro.gravit.launcher.base.events.request.LauncherRequestEvent;
import pro.gravit.launcher.base.request.Request;
import pro.gravit.launcher.base.request.websockets.StdWebSocketService;
import servers.endcraft.updates.updater;

public final class gate {
    private gate() { }

    public static void check(StdWebSocketService ws) throws Exception {
        byte[] launcher = updater.bytes();
        String secureHashValue = readSecureConstant(launcher, 83);
        String secureSaltValue = readSecureConstant(launcher, 87);
        String digestValue = Base64.getUrlEncoder().encodeToString(MessageDigest.getInstance("SHA-512").digest(launcher));
        LauncherRequestEvent response = ws.requestSync(new GateRequest(secureHashValue, secureSaltValue, digestValue));
        if (response.needUpdate) {
            updater.refresh();
            throw new IllegalStateException("gate");
        }
    }

    private static final class GateRequest extends Request<LauncherRequestEvent> {
        public final String secureHash;
        public final String secureSalt;
        public final String digest;

        private GateRequest(String secureHash, String secureSalt, String digest) {
            this.secureHash = secureHash;
            this.secureSalt = secureSalt;
            this.digest = digest;
        }

        @Override
        public String getType() {
            return "launcher";
        }
    }

    private static String readSecureConstant(byte[] jar, int index) throws IOException {
        byte[] classBytes = readEntry(jar, "pro/gravit/launcher/EnDcraFTsO8AbY.class");
        return readConstantPoolUtf8(classBytes, index);
    }

    private static String readConstantPoolUtf8(byte[] classBytes, int index) throws IOException {
        int count = unsignedShort(classBytes, 8);
        int position = 10;
        for (int i = 1; i < count; i++) {
            int tag = classBytes[position++] & 0xff;
            if (tag == 1) {
                int length = unsignedShort(classBytes, position);
                position += 2;
                String value = new String(classBytes, position, length, StandardCharsets.UTF_8);
                if (i == index) return value;
                position += length;
            } else if (tag == 8) {
                int reference = unsignedShort(classBytes, position);
                position += 2;
                if (i == index) return readConstantPoolUtf8(classBytes, reference);
            } else if (tag == 3 || tag == 4) position += 4;
            else if (tag == 5 || tag == 6) { position += 8; i++; }
            else if (tag == 7 || tag == 16 || tag == 19 || tag == 20) position += 2;
            else if (tag == 9 || tag == 10 || tag == 11 || tag == 12 || tag == 17 || tag == 18) position += 4;
            else if (tag == 15) position += 3;
        }
        throw new IOException("constantpool index not found: " + index);
    }

    private static int unsignedShort(byte[] bytes, int position) {
        return ((bytes[position] & 0xff) << 8) | (bytes[position + 1] & 0xff);
    }

    private static byte[] readEntry(byte[] jar, String name) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(jar))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (!name.equals(entry.getName())) continue;
                java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = zip.read(buffer)) != -1) output.write(buffer, 0, read);
                return output.toByteArray();
            }
        }
        return null;
    }

}
