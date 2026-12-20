package net.minecraftforge.fml.loading;

import java.nio.file.Path;
import java.util.function.Supplier;

/** 自检专用最小 stub：只提供 StyleConfigLoader 用到的两个路径。不参与 Gradle 编译。 */
public final class FMLPaths {
   public static final Supplier<Path> CONFIGDIR = () -> Path.of(System.getProperty("java.io.tmpdir"), "wb_config");
   public static final Supplier<Path> GAMEDIR = () -> Path.of(System.getProperty("java.io.tmpdir"), "wb_game");

   private FMLPaths() {
   }
}
