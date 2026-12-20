package sfmod.cinematic_subtitles.subtitle;

import java.util.ArrayList;
import java.util.List;
import sfmod.cinematic_subtitles.config.CreditsConfig;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.config.SubtitleTypeRegistry;

public class SubtitleInstance {
   private final String type;
   private final SubtitleTable table;
   private final SubtitleStyleConfig style;
   private final CreditsConfig credits;
   private SubtitleInstance.State state = SubtitleInstance.State.IDLE;
   private long anchorNanos;
   private double accumulatedSeconds;
   private double elapsed;
   private double lastTickElapsed;
   private List<SubtitleInstance.VisibleLine> terminatingSnapshot = List.of();
   private long terminateNanos;
   private int terminateFadeMillis;
   private String lastLanguage = "default";

   public SubtitleInstance(String type, SubtitleTable table, SubtitleStyleConfig style) {
      this.type = type;
      this.table = table;
      this.style = style == null ? SubtitleTypeRegistry.getOrDefault(type) : style;
      this.credits = table.getCredits() != null ? table.getCredits() : this.style.getCredits();
   }

   public String getType() {
      return this.type;
   }

   public SubtitleTable getTable() {
      return this.table;
   }

   public SubtitleStyleConfig getStyle() {
      return this.style;
   }

   public CreditsConfig getCredits() {
      return this.credits;
   }

   public SubtitleInstance.State getState() {
      return this.state;
   }

   public double getElapsed() {
      return this.elapsed;
   }

   public double getLastTickElapsed() {
      return this.lastTickElapsed;
   }

   public boolean isCredits() {
      return this.credits != null;
   }

   public boolean isPaused() {
      return this.state == SubtitleInstance.State.PAUSED;
   }

   public boolean isRenderable() {
      return this.state == SubtitleInstance.State.RUNNING || this.state == SubtitleInstance.State.PAUSED || this.state == SubtitleInstance.State.TERMINATING;
   }

   public void start() {
      this.anchorNanos = System.nanoTime();
      this.accumulatedSeconds = 0.0;
      this.elapsed = 0.0;
      this.lastTickElapsed = 0.0;
      this.terminatingSnapshot = List.of();
      this.state = SubtitleInstance.State.RUNNING;
   }

   public void pause() {
      if (this.state == SubtitleInstance.State.RUNNING) {
         this.accumulate();
         this.state = SubtitleInstance.State.PAUSED;
      }
   }

   public void resume() {
      if (this.state == SubtitleInstance.State.PAUSED) {
         this.anchorNanos = System.nanoTime();
         this.state = SubtitleInstance.State.RUNNING;
      }
   }

   public void terminate() {
      if (this.state != SubtitleInstance.State.TERMINATED && this.state != SubtitleInstance.State.COMPLETED) {
         SubtitleStyleConfig.InterruptMode mode = this.style.getInterruptMode();
         if (mode == SubtitleStyleConfig.InterruptMode.IMMEDIATE_CLEAR) {
            this.state = SubtitleInstance.State.TERMINATED;
            this.terminatingSnapshot = List.of();
         } else if (mode == SubtitleStyleConfig.InterruptMode.FREEZE) {
            this.terminatingSnapshot = this.snapshotVisible();
            this.terminateNanos = System.nanoTime();
            this.terminateFadeMillis = Integer.MAX_VALUE;
            this.state = SubtitleInstance.State.TERMINATING;
         } else {
            List<SubtitleInstance.VisibleLine> visible = this.snapshotVisible();
            if (visible.isEmpty()) {
               this.state = SubtitleInstance.State.TERMINATED;
               this.terminatingSnapshot = List.of();
            } else {
               this.terminatingSnapshot = visible;
               this.terminateNanos = System.nanoTime();
               this.terminateFadeMillis = Math.max(1, this.style.getExitAnimation().getDuration());
               this.state = SubtitleInstance.State.TERMINATING;
            }
         }
      }
   }

   public void requestComplete() {
      if (this.state == SubtitleInstance.State.RUNNING || this.state == SubtitleInstance.State.PAUSED) {
         this.state = SubtitleInstance.State.COMPLETED;
         this.terminatingSnapshot = List.of();
      }
   }

   public void tick() {
      switch (this.state) {
         case RUNNING:
            double previous = this.elapsed;
            this.updateElapsed();
            this.lastTickElapsed = this.elapsed - previous;
            if (!this.isCredits() && this.elapsed > this.getTotalDuration() + 0.05) {
               this.state = SubtitleInstance.State.COMPLETED;
            }
            break;
         case TERMINATING:
            if (this.terminateFadeMillis != Integer.MAX_VALUE) {
               double faded = (double)(System.nanoTime() - this.terminateNanos) / 1000000.0;
               if (faded >= (double)this.terminateFadeMillis) {
                  this.state = SubtitleInstance.State.TERMINATED;
                  this.terminatingSnapshot = List.of();
               }
            }
      }
   }

   private void accumulate() {
      this.accumulatedSeconds = this.accumulatedSeconds + (double)(System.nanoTime() - this.anchorNanos) / 1.0E9;
      this.elapsed = this.accumulatedSeconds;
   }

   private void updateElapsed() {
      this.elapsed = this.accumulatedSeconds + (double)(System.nanoTime() - this.anchorNanos) / 1.0E9;
   }

   public List<SubtitleInstance.VisibleLine> visibleLines(String language) {
      if (language != null && !language.isEmpty()) {
         this.lastLanguage = language;
      }

      if (this.state == SubtitleInstance.State.TERMINATING) {
         return this.terminatingSnapshot;
      } else {
         return this.state != SubtitleInstance.State.RUNNING && this.state != SubtitleInstance.State.PAUSED
            ? List.of()
            : this.computeVisible(this.table.entriesFor(language), this.elapsed);
      }
   }

   private List<SubtitleInstance.VisibleLine> snapshotVisible() {
      List<SubtitleInstance.VisibleLine> lines = this.computeVisible(this.table.entriesFor(this.lastLanguage), this.elapsed);
      return List.copyOf(lines);
   }

   private List<SubtitleInstance.VisibleLine> computeVisible(List<SubtitleEntry> entries, double time) {
      if (entries.isEmpty()) {
         return List.of();
      } else {
         List<SubtitleInstance.VisibleLine> out = new ArrayList<>();

         for (int i = 0; i < entries.size(); i++) {
            SubtitleEntry entry = entries.get(i);
            double tail = this.exitTail(entry);
            double hardEnd = entry.getEnd() + tail;
            double nextStart = i + 1 < entries.size() ? entries.get(i + 1).getStart() : Double.MAX_VALUE;
            double visibleEnd = Math.min(hardEnd, nextStart);
            if (visibleEnd < entry.getStart()) {
               visibleEnd = entry.getStart();
            }

            if (time >= entry.getStart() && time <= visibleEnd) {
               out.add(new SubtitleInstance.VisibleLine(entry, visibleEnd));
            }
         }

         return out;
      }
   }

   private double exitTail(SubtitleEntry entry) {
      String override = entry.getTypeOverride();
      if (override != null && SubtitleTypeRegistry.contains(override)) {
         SubtitleStyleConfig other = SubtitleTypeRegistry.get(override);
         return (double)other.getExitAnimation().getDuration() / 1000.0;
      } else {
         return (double)this.style.getExitAnimation().getDuration() / 1000.0;
      }
   }

   public double getTotalDuration() {
      double tail = (double)this.style.getExitAnimation().getDuration() / 1000.0;
      return this.table.getDuration() + tail;
   }

   public float getInterruptAlpha() {
      if (this.state != SubtitleInstance.State.TERMINATING) {
         return 1.0F;
      } else if (this.terminateFadeMillis == Integer.MAX_VALUE) {
         return 1.0F;
      } else {
         double faded = (double)(System.nanoTime() - this.terminateNanos) / 1000000.0;
         float progress = (float)Math.min(1.0, faded / (double)this.terminateFadeMillis);
         return 1.0F - progress;
      }
   }

   public boolean isInGap(String language) {
      return (this.state == SubtitleInstance.State.RUNNING || this.state == SubtitleInstance.State.PAUSED) && this.visibleLines(language).isEmpty();
   }

   public boolean isFinished() {
      return this.state == SubtitleInstance.State.TERMINATED || this.state == SubtitleInstance.State.COMPLETED || this.state == SubtitleInstance.State.IDLE;
   }

   public static enum State {
      IDLE,
      RUNNING,
      PAUSED,
      TERMINATING,
      TERMINATED,
      COMPLETED;
   }

   public static final class VisibleLine {
      private final SubtitleEntry entry;
      private final double visibleEnd;

      public VisibleLine(SubtitleEntry entry, double visibleEnd) {
         this.entry = entry;
         this.visibleEnd = visibleEnd;
      }

      public SubtitleEntry getEntry() {
         return this.entry;
      }

      public double getVisibleEnd() {
         return this.visibleEnd;
      }
   }
}
