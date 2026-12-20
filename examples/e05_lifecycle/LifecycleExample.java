package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.subtitle.SubtitleInstance;

import java.util.Collection;

/**
 * 模块 05：生命周期控制
 *
 * <p>演示：暂停 / 恢复 / 终止单条或全部字幕、查询运行状态与实例。
 * 用于剧情分支切换、跳过演出、对话被其它事件打断等场景。</p>
 */
public final class LifecycleExample {

   public static void demo() {
      // 假设已触发过类型 "my_dialogue" 的字幕

      // ---- 1. 查询是否正在播放 ----
      boolean running = SubtitleAPI.isRunning("my_dialogue");
      System.out.println("播放中? " + running);

      // ---- 2. 暂停 / 恢复（冻结时间轴，不销毁）----
      SubtitleAPI.pause("my_dialogue");
      // ... 演出暂停期间 ...
      SubtitleAPI.resume("my_dialogue");

      // ---- 3. 终止单条字幕（立即销毁实例）----
      SubtitleAPI.terminate("my_dialogue");

      // ---- 4. 终止全部（场景切换 / 回主菜单时调用）----
      SubtitleAPI.terminateAll();

      // ---- 5. 获取单个实例，读取运行细节 ----
      SubtitleInstance inst = SubtitleAPI.getInstance("my_dialogue");
      if (inst != null) {
         System.out.println("是否可渲染: " + inst.isRenderable());
      }

      // ---- 6. 列出所有正在渲染的实例 ----
      Collection<SubtitleInstance> active = SubtitleAPI.activeInstances();
      System.out.println("活跃实例数: " + active.size());
      for (SubtitleInstance i : active) {
         System.out.println("  elapsed=" + i.getElapsed());
      }
   }
}
