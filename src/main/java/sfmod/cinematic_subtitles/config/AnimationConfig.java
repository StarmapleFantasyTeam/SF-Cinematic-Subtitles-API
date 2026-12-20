package sfmod.cinematic_subtitles.config;

import java.util.LinkedHashMap;
import java.util.Map;

public class AnimationConfig {
   private String preset = "fade_in";
   private int duration = 500;
   private final Map<String, Double> params = new LinkedHashMap<>();

   public AnimationConfig() {
   }

   public AnimationConfig(String preset, int duration) {
      this.preset = preset;
      this.duration = duration;
   }

   public String getPreset() {
      return this.preset;
   }

   public void setPreset(String preset) {
      this.preset = preset;
   }

   public int getDuration() {
      return this.duration;
   }

   public void setDuration(int duration) {
      this.duration = Math.max(0, duration);
   }

   public Map<String, Double> getParams() {
      return this.params;
   }

   public double param(String key, double fallback) {
      Double value = this.params.get(key);
      return value == null ? fallback : value;
   }

   public AnimationConfig withParam(String key, double value) {
      this.params.put(key, value);
      return this;
   }

   public AnimationConfig copy() {
      AnimationConfig copy = new AnimationConfig(this.preset, this.duration);
      copy.params.putAll(this.params);
      return copy;
   }
}
