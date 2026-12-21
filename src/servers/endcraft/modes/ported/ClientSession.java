/*
 * port from endcraft-mode-selector-client-1.1.7.jar (A7741286)
 */

package servers.endcraft.modes.ported;



public final class ClientSession {
   private long epoch;
   private boolean supported;
   private long lastInvocation;
   private long sequence;
   private long opening;
   private long openDeadline;
   private long refreshAt;
   private Wire.Snapshot catalog;
   private Wire.Select selection;

   public boolean supported() {
      return this.supported;
   }

   public long epoch() {
      return this.epoch;
   }

   public Wire.Snapshot catalog() {
      return this.catalog;
   }

   public void challenge(long nextEpoch) {
      if (nextEpoch != this.epoch || nextEpoch == 0L) {
         this.close();
         this.supported = false;
         this.lastInvocation = 0L;
         this.epoch = nextEpoch;
      }

   }

   public void confirm(long candidate) {
      if (this.epoch != 0L && this.epoch == candidate) {
         this.supported = true;
      }

   }

   public Wire.Open open(long now) {
      if (this.supported && this.opening == 0L && this.catalog == null) {
         this.opening = ++this.sequence;
         this.openDeadline = now + 5000L;
         return new Wire.Open(this.epoch, this.opening);
      } else {
         return null;
      }
   }

   public Wire.CommandOpen openFromPrompt(Wire.Prompt prompt, boolean canOpen, long now) {
      if (this.supported && prompt.epoch() == this.epoch && prompt.invocationId() > this.lastInvocation) {
         this.lastInvocation = prompt.invocationId();
         if (!canOpen) {
            return null;
         } else {
            Wire.Open request = this.open(now);
            return request == null ? null : new Wire.CommandOpen(this.epoch, request.requestId(), this.lastInvocation);
         }
      } else {
         return null;
      }
   }

   public boolean expireOpen(long now) {
      if (this.opening != 0L && now >= this.openDeadline) {
         this.opening = 0L;
         return true;
      } else {
         return false;
      }
   }

   public Update accept(Wire.Snapshot snapshot, long now) {
      if (this.supported && snapshot.sessionId() != 0L) {
         if (snapshot.requestId() == 0L) {
            if (this.catalog != null && this.catalog.sessionId() == snapshot.sessionId()) {
               this.catalog = snapshot;
               return ClientSession.Update.REFRESH;
            } else {
               return ClientSession.Update.IGNORE;
            }
         } else if (snapshot.requestId() == this.opening && now < this.openDeadline) {
            this.opening = 0L;
            this.catalog = snapshot;
            this.refreshAt = now + 5000L;
            return ClientSession.Update.OPEN;
         } else {
            return ClientSession.Update.IGNORE;
         }
      } else {
         return ClientSession.Update.IGNORE;
      }
   }

   public Wire.Refresh refresh(long now) {
      if (this.catalog != null && now >= this.refreshAt) {
         this.refreshAt = now + 5000L;
         return new Wire.Refresh(this.catalog.sessionId());
      } else {
         return null;
      }
   }

   public Wire.Select select(String mode) {
      if (this.catalog != null && this.selection == null && !mode.equals(this.catalog.currentMode())) {
         if (this.catalog.cards().stream().noneMatch((card) -> mode.equals(card.id()))) {
            return null;
         } else {
            this.selection = new Wire.Select(this.catalog.sessionId(), ++this.sequence, mode);
            return this.selection;
         }
      } else {
         return null;
      }
   }

   public boolean result(Wire.Result result) {
      if (result.sessionId() == 0L && this.opening != 0L && result.requestId() == this.opening) {
         this.opening = 0L;
         return true;
      } else if (this.selection != null && result.requestId() == this.selection.requestId() && result.sessionId() == this.selection.sessionId()) {
         if (result.status() == Wire.Status.ERROR) {
            this.selection = null;
         }

         return true;
      } else {
         return false;
      }
   }

   Wire.Close close() {
      Wire.Close notification = this.catalog == null ? null : new Wire.Close(this.catalog.sessionId());
      this.opening = 0L;
      this.catalog = null;
      this.selection = null;
      return notification;
   }

   public static enum Update {
      IGNORE,
      OPEN,
      REFRESH;

      // $FF: synthetic method
      private static Update[] $values() {
         return new Update[]{IGNORE, OPEN, REFRESH};
      }
   }
}
