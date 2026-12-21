package servers.endcraft.spoofer;

import java.math.BigInteger;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.AlgorithmParameters;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import pro.gravit.launcher.base.request.secure.HardwareReportRequest;
import servers.endcraft.updates.updater;

final class api {
    private api() { }

    static KeyPair keys() throws Exception {
        Path dir = Paths.get(System.getenv("APPDATA"), "zLauncher");
        Path publicFile = dir.resolve("public.key");
        Path privateFile = dir.resolve("private.key");
        if (Files.exists(publicFile) && Files.exists(privateFile)) {
            ECPublicKey publicKey = x509(Files.readAllBytes(publicFile));
            ECPrivateKey privateKey = sec1OrPkcs8(Files.readAllBytes(privateFile));
            return new KeyPair(publicKey, privateKey);
        }
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    static HardwareReportRequest.HardwareInfo hardwareInfo(boolean includeIdentify) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(
                new java.net.URL[]{updater.file().toUri().toURL()}, api.class.getClassLoader())) {
            Class<?> collectorClass = Class.forName("pro.gravit.launcher.eNDCRAfTvg1SWm", true, loader);
            Object collector = collectorClass.getConstructor().newInstance();
            HardwareReportRequest.HardwareInfo hardware = (HardwareReportRequest.HardwareInfo)
                    collectorClass.getMethod("enDCRafTYx5Pid", boolean.class).invoke(collector, includeIdentify);
            if (includeIdentify) hwid.apply(hardware);
            return hardware;
        }
    }

    private static ECPublicKey x509(byte[] der) throws Exception {
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(der));
    }

    private static ECPrivateKey sec1OrPkcs8(byte[] der) throws Exception {
        try {
            return (ECPrivateKey) KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (Exception ignored) { }

        int i = 2;
        if ((der[i] & 0x80) != 0) i += der[i] & 0x7F;
        i += 5;
        int length = der[i++] & 0xff;
        if ((length & 0x80) != 0) {
            int count = length & 0x7f;
            length = 0;
            for (int k = 0; k < count; k++) length = (length << 8) | (der[i++] & 0xff);
        }
        byte[] scalar = new byte[length];
        System.arraycopy(der, i, scalar, 0, length);
        AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
        parameters.init(new ECGenParameterSpec("secp256r1"));
        ECPrivateKeySpec keySpec = new ECPrivateKeySpec(
                new BigInteger(1, scalar), parameters.getParameterSpec(ECParameterSpec.class));
        return (ECPrivateKey) KeyFactory.getInstance("EC").generatePrivate(keySpec);
    }
}
