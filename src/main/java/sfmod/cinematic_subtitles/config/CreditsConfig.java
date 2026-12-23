package sfmod.cinematic_subtitles.config;

import java.util.ArrayList;
import java.util.List;

public class CreditsConfig {
   private SubtitleStyleConfig titleStyle = defaultTitleStyle();
   private SubtitleStyleConfig bodyStyle = defaultBodyStyle();
   private volatile List<CreditsGroup> groups = new ArrayList<>();
   /** v0.2.5：嵌套子标题树；非空时优先于 {@link #groups}（旧配置仍然兼容）。 */
   private final List<CreditsSection> sections = new ArrayList<>();
   /** v0.2.5：credits 级粒子特效（生成区域为整个画面），null = 未配置。 */
   private ParticleConfig particles;
   private int scrollSpeed = 40;
   /** v1.1.0：滚动总时长（秒，支持小数）。>0 表示以总时长模式运行。 */
   private double totalDuration = 0.0;
   /** v1.1.0：speed 是否被显式设置——显式时优先于 totalDuration。 */
   private boolean speedExplicit = false;
   /** v1.1.0：布局/滚动方向。 */
   private CreditsConfig.Orientation orientation = CreditsConfig.Orientation.HORIZONTAL;
   private int lineSpacing = 12;
   private int groupSpacing = 40;
   private int paddingTop = 0;
   private int paddingBottom = 0;
   private String backgroundImage = "";
   private String backgroundFit = "cover";
   private final List<OverlayImage> overlayImages = new ArrayList<>();
   private CreditsConfig.EndBehavior endBehavior = CreditsConfig.EndBehavior.STOP;
   private boolean remoteEnabled = false;
   private String remoteUrl = "";
   private String remoteFallbackFile = "";
   private int remoteCacheTtl = 3600;
   /** v1.0.4：整体元素缩放（字号 / 行距 / 组距 / 图片同步缩放），1.0 = 不缩放。 */
   private double scale = 1.0;
   /** v1.0.4：标题上下横杠包裹装饰开关（如 ---------- 标题 ----------）。 */
   private boolean titleDecorEnabled = false;
   /** v1.0.4：横杠填充字符。 */
   private String titleDecorChar = "-";
   /** v1.0.4：单侧横杠重复次数。 */
   private int titleDecorCount = 10;
   /** v1.0.4：横杠与标题之间的间隔串。 */
   private String titleDecorGap = " ";
   /** v1.0.4：内容截断范围（GUI 像素；x/y 为负表示距右/下边缘；宽高 &le;0 = 不裁剪）。 */
   private int clipX = 0;
   private int clipY = 0;
   private int clipW = 0;
   private int clipH = 0;
   /** v1.2.0：裁剪边界渐显 / 渐隐时长（秒，0 = 关闭；0.7 = 提前 0.7s 渐变、边界处 0.5）。 */
   private double clipFade = 0.0;

   public SubtitleStyleConfig getTitleStyle() {
      return this.titleStyle;
   }

   public void setTitleStyle(SubtitleStyleConfig titleStyle) {
      this.titleStyle = titleStyle;
   }

   public SubtitleStyleConfig getBodyStyle() {
      return this.bodyStyle;
   }

   public void setBodyStyle(SubtitleStyleConfig bodyStyle) {
      this.bodyStyle = bodyStyle;
   }

   public List<CreditsGroup> getGroups() {
      return this.groups;
   }

   public void setGroups(List<CreditsGroup> groups) {
      this.groups = (List<CreditsGroup>)(groups == null ? new ArrayList<>() : groups);
   }

   /** v0.2.5：嵌套子标题树（按书写顺序）。 */
   public List<CreditsSection> getSections() {
      return this.sections;
   }

   /** v0.2.5：credits 级粒子特效配置（可能为 null）。 */
   public ParticleConfig getParticles() {
      return this.particles;
   }

   public void setParticles(ParticleConfig particles) {
      this.particles = particles;
   }

   /**
    * v0.2.5：整份 credits 是否至少有一条正文内容（文字或图片）。
    * sections 优先检查；没有 sections 时回落检查旧版 groups。
    */
   public boolean hasContent() {
      for (CreditsSection section : this.sections) {
         if (section.hasContent()) {
            return true;
         }
      }
      for (CreditsGroup group : this.groups) {
         if (!group.getTitle().isBlank()) {
            return true;
         }
         for (String member : group.getMembers()) {
            if (member != null && !member.isBlank()) {
               return true;
            }
         }
      }
      return false;
   }

   public int getScrollSpeed() {
      return this.scrollSpeed;
   }

   public void setScrollSpeed(int scrollSpeed) {
      this.scrollSpeed = Math.max(1, scrollSpeed);
      this.speedExplicit = true;
   }

   /** v1.1.0：滚动总时长（秒，支持小数）；0 = 未设置。 */
   public double getTotalDuration() {
      return this.totalDuration;
   }

   public void setTotalDuration(double totalDuration) {
      this.totalDuration = Math.max(0.0, totalDuration);
   }

   /** v1.1.0：speed 是否显式设置（显式时优先于总时长）。 */
   public boolean isSpeedExplicit() {
      return this.speedExplicit;
   }

   public void setSpeedExplicit(boolean speedExplicit) {
      this.speedExplicit = speedExplicit;
   }

   /** v1.1.0：布局 / 滚动方向。 */
   public CreditsConfig.Orientation getOrientation() {
      return this.orientation == null ? CreditsConfig.Orientation.HORIZONTAL : this.orientation;
   }

   public void setOrientation(CreditsConfig.Orientation orientation) {
      this.orientation = orientation == null ? CreditsConfig.Orientation.HORIZONTAL : orientation;
   }

   /** 是否竖排（竖排从右往左滚）。 */
   public boolean isVertical() {
      return getOrientation() == CreditsConfig.Orientation.VERTICAL;
   }

   public int getLineSpacing() {
      return this.lineSpacing;
   }

   public void setLineSpacing(int lineSpacing) {
      this.lineSpacing = lineSpacing;
   }

   public int getGroupSpacing() {
      return this.groupSpacing;
   }

   public void setGroupSpacing(int groupSpacing) {
      this.groupSpacing = groupSpacing;
   }

   public int getPaddingTop() {
      return this.paddingTop;
   }

   public void setPaddingTop(int paddingTop) {
      this.paddingTop = paddingTop;
   }

   public int getPaddingBottom() {
      return this.paddingBottom;
   }

   public void setPaddingBottom(int paddingBottom) {
      this.paddingBottom = paddingBottom;
   }

   public String getBackgroundImage() {
      return this.backgroundImage;
   }

   public void setBackgroundImage(String backgroundImage) {
      this.backgroundImage = backgroundImage == null ? "" : backgroundImage;
   }

   public String getBackgroundFit() {
      return this.backgroundFit;
   }

   public void setBackgroundFit(String backgroundFit) {
      this.backgroundFit = backgroundFit;
   }

   public List<OverlayImage> getOverlayImages() {
      return this.overlayImages;
   }

   public CreditsConfig.EndBehavior getEndBehavior() {
      return this.endBehavior;
   }

   public void setEndBehavior(CreditsConfig.EndBehavior endBehavior) {
      this.endBehavior = endBehavior;
   }

   public boolean isRemoteEnabled() {
      return this.remoteEnabled;
   }

   public void setRemoteEnabled(boolean remoteEnabled) {
      this.remoteEnabled = remoteEnabled;
   }

   public String getRemoteUrl() {
      return this.remoteUrl;
   }

   public void setRemoteUrl(String remoteUrl) {
      this.remoteUrl = remoteUrl == null ? "" : remoteUrl;
   }

   public String getRemoteFallbackFile() {
      return this.remoteFallbackFile;
   }

   public void setRemoteFallbackFile(String remoteFallbackFile) {
      this.remoteFallbackFile = remoteFallbackFile == null ? "" : remoteFallbackFile;
   }

   public int getRemoteCacheTtl() {
      return this.remoteCacheTtl;
   }

   public void setRemoteCacheTtl(int remoteCacheTtl) {
      this.remoteCacheTtl = remoteCacheTtl;
   }

   /** v1.0.4：整体元素缩放（0.05..8，默认 1.0）。 */
   public double getScale() {
      return this.scale;
   }

   public void setScale(double scale) {
      this.scale = Math.max(0.05, Math.min(8.0, scale));
   }

   public boolean isTitleDecorEnabled() {
      return this.titleDecorEnabled;
   }

   public void setTitleDecorEnabled(boolean titleDecorEnabled) {
      this.titleDecorEnabled = titleDecorEnabled;
   }

   public String getTitleDecorChar() {
      return this.titleDecorChar == null || this.titleDecorChar.isEmpty() ? "-" : this.titleDecorChar;
   }

   public void setTitleDecorChar(String titleDecorChar) {
      this.titleDecorChar = titleDecorChar == null || titleDecorChar.isEmpty() ? "-" : titleDecorChar;
   }

   public int getTitleDecorCount() {
      return this.titleDecorCount;
   }

   public void setTitleDecorCount(int titleDecorCount) {
      this.titleDecorCount = Math.max(1, titleDecorCount);
   }

   public String getTitleDecorGap() {
      return this.titleDecorGap;
   }

   public void setTitleDecorGap(String titleDecorGap) {
      this.titleDecorGap = titleDecorGap == null ? "" : titleDecorGap;
   }

   public int getClipX() {
      return this.clipX;
   }

   public void setClipX(int clipX) {
      this.clipX = clipX;
   }

   public int getClipY() {
      return this.clipY;
   }

   public void setClipY(int clipY) {
      this.clipY = clipY;
   }

   public int getClipW() {
      return this.clipW;
   }

   public void setClipW(int clipW) {
      this.clipW = clipW;
   }

   public int getClipH() {
      return this.clipH;
   }

   public void setClipH(int clipH) {
      this.clipH = clipH;
   }

   /** v1.0.4：截断范围是否启用（宽高均 &gt; 0）。 */
   public boolean isClipEnabled() {
      return this.clipW > 0 && this.clipH > 0;
   }

   /** v1.2.0：裁剪边界渐变时长（秒，0 = 关闭）。 */
   public double getClipFade() {
      return this.clipFade;
   }

   public void setClipFade(double clipFade) {
      this.clipFade = Math.max(0.0, clipFade);
   }

   /**
    * v1.0.4：把标题包上上下横杠装饰（{@code ---------- 标题 ----------} 形态）。
    * 未启用或标题为空时原样返回。
    */
   public String decorateTitle(String title) {
      if (!this.titleDecorEnabled || title == null || title.isBlank()) {
         return title;
      }
      String bar = this.getTitleDecorChar().repeat(Math.max(1, this.titleDecorCount));
      String gap = this.titleDecorGap;
      return bar + gap + title + gap + bar;
   }

   public static SubtitleStyleConfig defaultTitleStyle() {
      SubtitleStyleConfig s = new SubtitleStyleConfig();
      s.setType("credits_title");
      s.getFont().setSize(32);
      s.getFont().setColor("#FFD54F");
      s.getFont().setGlow(true);
      s.getFont().setGlowColor("#FFB300");
      s.getFont().setGlowRadius(6);
      s.getFont().setOutlineColor("#3E2723");
      s.getFont().setOutlineWidth(2);
      s.getLayout().setAnchor(Anchor.CENTER);
      s.getLayout().setLineSpacing(20);
      s.getEntryAnimation().setPreset("fade_in");
      s.getEntryAnimation().setDuration(600);
      s.getExitAnimation().setPreset("fade_out");
      s.getExitAnimation().setDuration(600);
      return s;
   }

   public static SubtitleStyleConfig defaultBodyStyle() {
      SubtitleStyleConfig s = new SubtitleStyleConfig();
      s.setType("credits_body");
      s.getFont().setSize(20);
      s.getFont().setColor("#E0E0E0");
      s.getFont().setOutlineColor("#000000");
      s.getFont().setOutlineWidth(1);
      s.getLayout().setAnchor(Anchor.CENTER);
      s.getLayout().setLineSpacing(10);
      s.getEntryAnimation().setPreset("fade_up");
      s.getEntryAnimation().setDuration(500);
      s.getExitAnimation().setPreset("fade_out");
      s.getExitAnimation().setDuration(500);
      return s;
   }

   /** v1.1.0：布局 / 滚动方向。横排从下往上滚，竖排从右往左滚。 */
   public static enum Orientation {
      HORIZONTAL,
      VERTICAL;

      public static CreditsConfig.Orientation from(String raw, CreditsConfig.Orientation fallback) {
         if (raw == null) {
            return fallback;
         }
         String v = raw.trim().toLowerCase();
         if (v.equals("vertical") || v.equals("竖排") || v.equals("v")) {
            return VERTICAL;
         }
         if (v.equals("horizontal") || v.equals("横排") || v.equals("h")) {
            return HORIZONTAL;
         }
         return fallback;
      }
   }

   public static enum EndBehavior {
      STOP,
      HOLD,
      LOOP;

      public static CreditsConfig.EndBehavior from(String raw, CreditsConfig.EndBehavior fallback) {
         if (raw == null) {
            return fallback;
         } else {
            String var2 = raw.trim().toLowerCase();
            switch (var2) {
               case "stop":
                  return STOP;
               case "hold":
                  return HOLD;
               case "loop":
                  return LOOP;
               default:
                  return fallback;
            }
         }
      }
   }
}
