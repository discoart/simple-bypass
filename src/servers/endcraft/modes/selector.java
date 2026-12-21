package servers.endcraft.modes;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import servers.endcraft.modes.ported.ClientSession;
import servers.endcraft.modes.ported.Wire;


public final class selector {

    private static final CustomPacketPayload.Type<Payload> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("endcraft", "selector"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.of(selector::encode, selector::decode);
    private static final ClientSession SESSION = new ClientSession();
    private static long advertisedEpoch;
    private static boolean pendingHelp;
    private static FabricClientCommandSource helpSource;
    private static String pendingMode;

    private selector() {
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(TYPE, CODEC);
        PayloadTypeRegistry.playS2C().register(TYPE, CODEC);
        ClientPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> receive(payload.bytes));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                ClientCommandManager.literal("bypass")
                        .then(ClientCommandManager.literal("help").executes(context -> {
                            help(context.getSource());
                            return 1;
                        }))
                        .then(ClientCommandManager.literal("connect")
                                .then(ClientCommandManager.argument("mode", StringArgumentType.word()).executes(context -> {
                                    connect(context.getSource(), StringArgumentType.getString(context, "mode"));
                                    return 1;
                                })))));
    }

    private static void receive(byte[] data) {
        Wire.Message message;
        try {
            message = Wire.decode(data);
        } catch (IOException e) {
            log("decode failed: " + e);
            return;
        }
        log("recv " + message.getClass().getSimpleName());
        long now = System.currentTimeMillis();
        if (message instanceof Wire.Hello hello) {
            long previous = SESSION.epoch();
            SESSION.challenge(hello.epoch());
            if (previous != hello.epoch()) {
                advertisedEpoch = 0;
            }
            if (hello.epoch() != 0) {
                handshake();
            }
        } else if (message instanceof Wire.Support support) {
            SESSION.confirm(support.epoch());
        } else if (message instanceof Wire.Prompt prompt) {
            Wire.CommandOpen request = SESSION.openFromPrompt(prompt, true, now);
            if (request != null) {
                send(request);
            }
        } else if (message instanceof Wire.Snapshot snapshot) {
            ClientSession.Update update = SESSION.accept(snapshot, now);
            if (update == ClientSession.Update.OPEN) {
                send(new Wire.Shown(snapshot.sessionId()));
                flush();
            }
        } else if (message instanceof Wire.Result result) {
            if (SESSION.result(result)) {
                pendingHelp = false;
                helpSource = null;
                pendingMode = null;
                feedback(result.message());
            }
        }
    }

    private static void handshake() {
        long epoch = SESSION.epoch();
        if (advertisedEpoch != epoch) {
            if (!send(new Wire.BadgeColors(epoch))) {
                return;
            }
            if (!send(new Wire.CommandSupport(epoch))) {
                return;
            }
            advertisedEpoch = epoch;
        }
        send(new Wire.Ready(epoch));
    }

    private static void help(FabricClientCommandSource source) {
        Wire.Snapshot catalog = SESSION.catalog();
        if (catalog != null) {
            print(source, catalog);
            refresh();
            return;
        }
        if (!SESSION.supported()) {
            source.sendError(Component.literal("selector unavailable"));
            return;
        }
        pendingHelp = true;
        helpSource = source;
        open();
    }

    private static void connect(FabricClientCommandSource source, String mode) {
        if (SESSION.catalog() != null) {
            pick(mode);
            return;
        }
        if (!SESSION.supported()) {
            source.sendError(Component.literal("selector unavailable"));
            return;
        }
        pendingMode = mode;
        open();
    }

    private static void open() {
        long now = System.currentTimeMillis();
        SESSION.expireOpen(now);
        Wire.Open request = SESSION.open(now);
        if (request != null) {
            send(request);
        }
    }

    private static void pick(String mode) {
        Wire.Select request = SESSION.select(mode);
        if (request == null) {
            feedback("cannot select " + mode);
            return;
        }
        send(request);
    }

    private static void refresh() {
        Wire.Refresh request = SESSION.refresh(System.currentTimeMillis());
        if (request != null) {
            send(request);
        }
    }

    private static void flush() {
        Wire.Snapshot catalog = SESSION.catalog();
        if (pendingHelp) {
            pendingHelp = false;
            if (helpSource != null) {
                if (catalog != null) {
                    print(helpSource, catalog);
                }
                helpSource = null;
            }
        }
        if (pendingMode != null) {
            String mode = pendingMode;
            pendingMode = null;
            if (catalog != null) {
                pick(mode);
            }
        }
    }

    private static void print(FabricClientCommandSource source, Wire.Snapshot catalog) {
        for (Wire.Card card : catalog.cards()) {
            source.sendFeedback(Component.literal(card.id() + " " + card.online()));
        }
    }

    private static boolean send(Wire.Message message) {
        if (Minecraft.getInstance().getConnection() == null) {
            return false;
        }
        ClientPlayNetworking.send(new Payload(Wire.encode(message)));
        return true;
    }

    private static void feedback(String text) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            player.displayClientMessage(Component.literal(text), true);
        }
    }

    private static void reset() {
        advertisedEpoch = 0;
        pendingHelp = false;
        helpSource = null;
        pendingMode = null;
        SESSION.challenge(0);
    }

    private static void encode(RegistryFriendlyByteBuf buffer, Payload payload) {
        buffer.writeBytes(payload.bytes);
    }

    private static Payload decode(RegistryFriendlyByteBuf buffer) {
        byte[] bytes = new byte[buffer.readableBytes()];
        buffer.readBytes(bytes);
        return new Payload(bytes);
    }

    private static void log(String text) {
        System.out.println("[bypass] " + text);
    }

    static final class Payload implements CustomPacketPayload {

        final byte[] bytes;

        Payload(byte[] bytes) {
            this.bytes = bytes;
        }

        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
