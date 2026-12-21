/*
 * port from endcraft-mode-selector-client-1.1.7.jar (A7741286)
 */

package servers.endcraft.modes.ported;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class Wire {
   public static final String CHANNEL = "endcraft:selector";
   public static final int VERSION = 1;
   public static final int MAX_BYTES = 32700;
   public static final int MAX_SECTIONS = 16;
   public static final int MAX_CARDS = 64;
   private static final int ID = 64;
   private static final int TEXT = 256;
   private static final int RESOURCE = 192;

   private Wire() {
   }

   public static int legacyBadgeColor(String badge) {
      return badge != null && "БЕЗ ВАЙПОВ".equalsIgnoreCase(badge.strip()) ? 2029715 : -1;
   }

   private static boolean validBadgeColor(int color) {
      return color >= -1 && color <= 16777215;
   }

   public static byte[] encode(Message message) {
      return encode(message, true);
   }

   public static byte[] encodeLegacySnapshot(Snapshot snapshot) {
      return encode(snapshot, false);
   }

   private static byte[] encode(Message message, boolean styledSnapshot) {
      ByteArrayOutputStream buffer = new ByteArrayOutputStream();

      try {
         DataOutputStream out = new DataOutputStream(buffer);

         try {
            out.writeByte(1);
            Objects.requireNonNull(message);
            if (message instanceof Hello m) header(out, 1, m.epoch());
            else if (message instanceof BadgeColors m) header(out, 11, m.epoch());
            else if (message instanceof Ready m) header(out, 2, m.epoch());
            else if (message instanceof Support m) header(out, 3, m.epoch());
            else if (message instanceof Open m) header(out, 4, m.epoch(), m.requestId());
            else if (message instanceof CommandSupport m) header(out, 13, m.epoch());
            else if (message instanceof Prompt m) header(out, 14, m.epoch(), m.invocationId());
            else if (message instanceof CommandOpen m) header(out, 15, m.epoch(), m.requestId(), m.invocationId());
            else if (message instanceof Snapshot m) {
               header(out, styledSnapshot ? 12 : 5, m.requestId(), m.sessionId());
               writeSnapshot(out, m, styledSnapshot);
            } else if (message instanceof Shown m) header(out, 6, m.sessionId());
            else if (message instanceof Refresh m) header(out, 7, m.sessionId());
            else if (message instanceof Close m) header(out, 8, m.sessionId());
            else if (message instanceof Select m) {
               header(out, 9, m.sessionId(), m.requestId());
               text(out, m.modeId(), 64);
            } else if (message instanceof Result m) {
               header(out, 10, m.sessionId(), m.requestId());
               out.writeByte(m.status().ordinal());
               text(out, m.message(), 256);
            } else throw new IllegalArgumentException("Unknown selector message");
         } catch (Throwable var21) {
            try {
               out.close();
            } catch (Throwable var20) {
               var21.addSuppressed(var20);
            }

            throw var21;
         }

         out.close();
      } catch (IOException e) {
         throw new UncheckedIOException(e);
      }

      if (buffer.size() > 32700) {
         if (styledSnapshot && message instanceof Snapshot) {
            Snapshot snapshot = (Snapshot)message;
            if (buffer.size() - 4 * snapshot.cards().size() <= 32700 && snapshot.cards().stream().allMatch((card) -> card.badgeColor() == legacyBadgeColor(card.badge()))) {
               return encodeLegacySnapshot(snapshot);
            }
         }

         throw new IllegalArgumentException("Selector frame too large");
      } else {
         return buffer.toByteArray();
      }
   }

   public static Message decode(byte[] bytes) throws IOException {
      if (bytes.length > 32700) {
         throw new IOException("Selector frame too large");
      } else {
         DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));

         Object var3;
         try {
            if (in.readUnsignedByte() != 1) {
               throw new IOException("Unsupported selector protocol");
            }

            Object var10000;
            switch (in.readUnsignedByte()) {
               case 1 -> var10000 = new Hello(in.readLong());
               case 2 -> var10000 = new Ready(in.readLong());
               case 3 -> var10000 = new Support(in.readLong());
               case 4 -> var10000 = new Open(in.readLong(), in.readLong());
               case 5 -> var10000 = readSnapshot(in, false);
               case 6 -> var10000 = new Shown(in.readLong());
               case 7 -> var10000 = new Refresh(in.readLong());
               case 8 -> var10000 = new Close(in.readLong());
               case 9 -> var10000 = new Select(in.readLong(), in.readLong(), text(in, 64));
               case 10 -> var10000 = new Result(in.readLong(), in.readLong(), Wire.Status.values()[count(in, Wire.Status.values().length - 1)], text(in, 256));
               case 11 -> var10000 = new BadgeColors(in.readLong());
               case 12 -> var10000 = readSnapshot(in, true);
               case 13 -> var10000 = new CommandSupport(in.readLong());
               case 14 -> var10000 = new Prompt(in.readLong(), in.readLong());
               case 15 -> var10000 = new CommandOpen(in.readLong(), in.readLong(), in.readLong());
               default -> throw new IOException("Unknown selector message");
            }

            Message result = (Message)var10000;
            if (in.available() != 0) {
               throw new IOException("Trailing selector data");
            }

            var3 = result;
         } catch (Throwable var5) {
            try {
               in.close();
            } catch (Throwable var4) {
               var5.addSuppressed(var4);
            }

            throw var5;
         }

         in.close();
         return (Message)var3;
      }
   }

   private static void writeSnapshot(DataOutputStream out, Snapshot m, boolean styled) throws IOException {
      text(out, m.title(), 256);
      text(out, m.currentLabel(), 256);
      text(out, m.currentMode(), 64);
      count(out, m.sections().size(), 16);

      for(Section section : m.sections()) {
         text(out, section.id(), 64);
         text(out, section.title(), 256);
      }

      count(out, m.cards().size(), 64);

      for(Card card : m.cards()) {
         text(out, card.id(), 64);
         text(out, card.section(), 64);
         text(out, card.title(), 256);
         text(out, card.badge(), 256);
         text(out, card.cover(), 192);
         if (card.online() < -1) {
            throw new IllegalArgumentException("Invalid count");
         }

         out.writeInt(card.online());
         if (styled) {
            out.writeInt(card.badgeColor());
         }
      }

   }

   private static Snapshot readSnapshot(DataInputStream in, boolean styled) throws IOException {
      long requestId = in.readLong();
      long sessionId = in.readLong();
      String title = text(in, 256);
      String label = text(in, 256);
      String current = text(in, 64);
      ArrayList<Section> sections = new ArrayList();
      int sectionCount = count(in, 16);

      for(int i = 0; i < sectionCount; ++i) {
         sections.add(new Section(text(in, 64), text(in, 256)));
      }

      ArrayList<Card> cards = new ArrayList();
      int cardCount = count(in, 64);

      for(int i = 0; i < cardCount; ++i) {
         String id = text(in, 64);
         String section = text(in, 64);
         String name = text(in, 256);
         String badge = text(in, 256);
         String cover = text(in, 192);
         int online = in.readInt();
         if (online < -1) {
            throw new IOException("Invalid count");
         }

         int color = styled ? in.readInt() : legacyBadgeColor(badge);
         if (!validBadgeColor(color)) {
            throw new IOException("Invalid badge RGB");
         }

         cards.add(new Card(id, section, name, badge, cover, online, color));
      }

      return new Snapshot(requestId, sessionId, title, label, current, sections, cards);
   }

   private static void header(DataOutputStream out, int type, long... ids) throws IOException {
      out.writeByte(type);

      for(long id : ids) {
         out.writeLong(id);
      }

   }

   private static void count(DataOutputStream out, int n, int max) throws IOException {
      if (n > max) {
         throw new IllegalArgumentException("Too many selector entries");
      } else {
         out.writeByte(n);
      }
   }

   private static int count(DataInputStream in, int max) throws IOException {
      int n = in.readUnsignedByte();
      if (n > max) {
         throw new IOException("Selector field outside limits");
      } else {
         return n;
      }
   }

   private static void text(DataOutputStream out, String value, int max) throws IOException {
      byte[] utf = value.getBytes(StandardCharsets.UTF_8);
      if (utf.length > max) {
         throw new IllegalArgumentException("Selector text exceeds " + max + " bytes");
      } else {
         out.writeShort(utf.length);
         out.write(utf);
      }
   }

   private static String text(DataInputStream in, int max) throws IOException {
      int length = in.readUnsignedShort();
      if (length <= max && length <= in.available()) {
         return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(in.readNBytes(length))).toString();
      } else {
         throw new IOException("Invalid selector text length");
      }
   }

   public static record Hello(long epoch) implements Message {
   }

   public static record BadgeColors(long epoch) implements Message {
   }

   public static record Ready(long epoch) implements Message {
   }

   public static record Support(long epoch) implements Message {
   }

   public static record Open(long epoch, long requestId) implements Message {
   }

   public static record CommandSupport(long epoch) implements Message {
   }

   public static record Prompt(long epoch, long invocationId) implements Message {
   }

   public static record CommandOpen(long epoch, long requestId, long invocationId) implements Message {
   }

   public static record Section(String id, String title) {
   }

   public static record Card(String id, String section, String title, String badge, String cover, int online, int badgeColor) {
      public Card {
         if (!Wire.validBadgeColor(badgeColor)) {
            throw new IllegalArgumentException("Invalid badge RGB");
         }
      }

      public Card(String id, String section, String title, String badge, String cover, int online) {
         this(id, section, title, badge, cover, online, Wire.legacyBadgeColor(badge));
      }
   }

   public static record Snapshot(long requestId, long sessionId, String title, String currentLabel, String currentMode, List<Section> sections, List<Card> cards) implements Message {
      public Snapshot(long requestId, long sessionId, String title, String currentLabel, String currentMode, List<Section> sections, List<Card> cards) {
         sections = List.copyOf(sections);
         cards = List.copyOf(cards);
         this.requestId = requestId;
         this.sessionId = sessionId;
         this.title = title;
         this.currentLabel = currentLabel;
         this.currentMode = currentMode;
         this.sections = sections;
         this.cards = cards;
      }
   }

   public static record Shown(long sessionId) implements Message {
   }

   public static record Refresh(long sessionId) implements Message {
   }

   public static record Close(long sessionId) implements Message {
   }

   public static record Select(long sessionId, long requestId, String modeId) implements Message {
   }

   public static record Result(long sessionId, long requestId, Status status, String message) implements Message {
   }

   public static enum Status {
      ERROR,
      PENDING,
      QUEUED,
      CONNECTED;

      // $FF: synthetic method
      private static Status[] $values() {
         return new Status[]{ERROR, PENDING, QUEUED, CONNECTED};
      }
   }

   public sealed interface Message permits Wire.Hello, Wire.Ready, Wire.Support, Wire.Open, Wire.Snapshot, Wire.Shown, Wire.Refresh, Wire.Close, Wire.Select, Wire.Result, Wire.BadgeColors, Wire.CommandSupport, Wire.Prompt, Wire.CommandOpen {
   }
}
