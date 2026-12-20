package sfmod.cinematic_subtitles.subtitle;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import sfmod.cinematic_subtitles.CinematicSubtitles;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.config.SubtitleTypeRegistry;

public class SubtitleManager {
   private static final SubtitleManager INSTANCE = new SubtitleManager();
   private final Map<String, SubtitleInstance> activeInstances = new ConcurrentHashMap<>();
   private final List<SubtitleInstance> fadingInstances = new CopyOnWriteArrayList<>();

   private SubtitleManager() {
   }

   public static SubtitleManager get() {
      return INSTANCE;
   }

   public void trigger(String subtitleType, SubtitleTable table) {
      if (subtitleType == null || subtitleType.isEmpty()) {
         CinematicSubtitles.LOGGER.warn("[SubtitleManager] Trigger ignored: empty subtitle type");
      } else if (table == null) {
         CinematicSubtitles.LOGGER.warn("[SubtitleManager] Trigger ignored: null table for type '{}'", subtitleType);
      } else {
         SubtitleStyleConfig style = SubtitleTypeRegistry.getOrDefault(subtitleType);
         if (style.getPerLineDuration() > 0) {
            table = table.withPerLineDuration(style.getPerLineDuration());
         }

         SubtitleInstance newInstance = new SubtitleInstance(subtitleType, table, style);
         SubtitleInstance oldInstance = this.activeInstances.put(subtitleType, newInstance);
         if (oldInstance != null) {
            oldInstance.terminate();
            if (oldInstance.isRenderable()) {
               this.fadingInstances.add(oldInstance);
            }

            CinematicSubtitles.LOGGER.debug("[SubtitleManager] Type '{}' overridden, previous instance stopped", subtitleType);
         }

         newInstance.start();
         CinematicSubtitles.LOGGER
            .debug(
               "[SubtitleManager] Triggered type '{}' table '{}' ({} lines, {} track(s))",
               new Object[]{subtitleType, table.getTableId(), table.getLineCount(), table.getTracks().size()}
            );
      }
   }

   public void pause(String subtitleType) {
      SubtitleInstance inst = this.activeInstances.get(subtitleType);
      if (inst != null) {
         inst.pause();
      }
   }

   public void resume(String subtitleType) {
      SubtitleInstance inst = this.activeInstances.get(subtitleType);
      if (inst != null) {
         inst.resume();
      }
   }

   public void terminate(String subtitleType) {
      SubtitleInstance inst = this.activeInstances.remove(subtitleType);
      if (inst != null) {
         inst.terminate();
         if (inst.isRenderable()) {
            this.fadingInstances.add(inst);
         }

         CinematicSubtitles.LOGGER.debug("[SubtitleManager] Terminated type '{}'", subtitleType);
      }
   }

   public void terminateAll() {
      for (Entry<String, SubtitleInstance> entry : this.activeInstances.entrySet()) {
         SubtitleInstance inst = entry.getValue();
         inst.terminate();
         if (inst.isRenderable()) {
            this.fadingInstances.add(inst);
         }
      }

      this.activeInstances.clear();
   }

   public void tickAll() {
      for (SubtitleInstance inst : this.activeInstances.values()) {
         inst.tick();
      }

      for (SubtitleInstance inst : this.fadingInstances) {
         inst.tick();
      }

      this.activeInstances.entrySet().removeIf(e -> e.getValue().isFinished());
      this.fadingInstances.removeIf(SubtitleInstance::isFinished);
   }

   public SubtitleInstance getInstance(String subtitleType) {
      return this.activeInstances.get(subtitleType);
   }

   public Map<String, SubtitleInstance> getActiveInstances() {
      return Collections.unmodifiableMap(this.activeInstances);
   }

   public Collection<SubtitleInstance> getRenderable() {
      List<SubtitleInstance> all = new ArrayList<>(this.activeInstances.size() + this.fadingInstances.size());
      all.addAll(this.activeInstances.values());
      all.addAll(this.fadingInstances);
      return all;
   }

   public boolean hasAny() {
      return !this.activeInstances.isEmpty() || !this.fadingInstances.isEmpty();
   }

   public void clear() {
      this.activeInstances.clear();
      this.fadingInstances.clear();
   }
}
