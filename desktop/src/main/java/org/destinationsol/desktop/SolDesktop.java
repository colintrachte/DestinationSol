/*
 * Copyright 2018 MovingBlocks
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.destinationsol.desktop;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import org.destinationsol.Const;
import org.destinationsol.GameOptions;
import org.destinationsol.modules.FacadeModuleConfig;
import org.destinationsol.SolApplication;
import org.destinationsol.SolFileReader;
import org.destinationsol.game.DebugOptions;
import org.destinationsol.ui.ResizeSubscriber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.terasology.context.Lifetime;
import org.terasology.crashreporter.CrashReporter;
import org.terasology.gestalt.di.ServiceRegistry;
import org.terasology.gestalt.module.Module;
import org.terasology.gestalt.module.ModuleEnvironment;
import org.terasology.gestalt.module.ModuleFactory;
import org.terasology.gestalt.module.ModulePathScanner;
import org.terasology.gestalt.module.sandbox.JavaModuleClassLoader;

import java.awt.Graphics2D;
import java.awt.Color;
import java.awt.SplashScreen;
import java.awt.Rectangle;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.stream.Stream;

/**
 * This class is the desktop (PC) entry point for the whole DestinationSol application. It handles the creation and
 * launching of LwjglApplication from {@link SolApplication}.
 */
public final class SolDesktop {

    private static final Path DEV_RESOURCES = Path.of("engine", "src", "main", "resources");
    private static Logger logger = LoggerFactory.getLogger(SolDesktop.class);

    /**
     * Specifies the commandline option to pass to the application for it to generate no crash reports.
     */
    private static final String NO_CRASH_REPORT = "-noCrashReport";

    /**
     * Specifies the commandline option to pass to the application for it to not show a splash-screen.
     */
    private static final String NO_SPLASH_SCREEN = "-noSplash";

    /**
     * The colour for the splash-screen logo to be shown in.
     */
    private static final Color LOGO_COLOUR = Color.LIGHT_GRAY;

    /**
     * This class is basically only a holder for the Java's {@code main(String[])} method, thus needs not to be
     * instantiated.
     */
    private SolDesktop() {
    }

    public static void main(String[] argv) {
        SplashScreen splash = null;
        try {
            splash = SplashScreen.getSplashScreen();
        } catch (Exception e) {
            logger.warn("Failed to get splash screen", e);
        }

        boolean showSplash = Stream.of(argv).noneMatch(s -> s.equals(NO_SPLASH_SCREEN));
        if (splash != null && showSplash) {
            Graphics2D splashScreenGraphics = splash.createGraphics();
            Rectangle splashBounds = splash.getBounds();
            splashScreenGraphics.setColor(LOGO_COLOUR);
            splashScreenGraphics.setPaintMode();
            splashScreenGraphics.fillRect(0, 0, splashBounds.width, splashBounds.height);
            splash.update();
        }

        Lwjgl3ApplicationConfiguration applicationConfig = new Lwjgl3ApplicationConfiguration();
        handleDevBuild(applicationConfig);
        MyReader reader = new MyReader();
        DebugOptions.read(reader);

        GameOptions options = new GameOptions(false, reader);
        // Set screen width, height...
        setScreenDimensions(applicationConfig, options);

        // Set the application's title, icon...
        applicationConfig.setTitle("Destination Sol");
        if (DebugOptions.DEV_ROOT_PATH == null) {
            applicationConfig.setWindowIcon(Files.FileType.Internal, "icon.png");
        } else {
            applicationConfig.setWindowIcon(Files.FileType.Absolute, DEV_RESOURCES.resolve("icon.png").toAbsolutePath().toString());
        }

        handleCrashReporting(argv);


        if (splash != null && showSplash) {
            splash.close();
        }
        // Everything is set up correctly, launch the application
        SolApplication application = new SolApplication(100, new DesktopServices());
        var adjustment = new FullScreenWindowPositionAdjustment(!options.fullscreen);
        SolApplication.addResizeSubscriber(adjustment);
        // Everything is set up correctly, launch the application
        new Lwjgl3Application(application, applicationConfig);
        // The blocking launch owns this subscriber. The engine keeps weak references.
        java.lang.ref.Reference.reachabilityFence(adjustment);
    }

    /**
     * When on dev build, use specific settings for vSync and FPS throttling.
     *
     * Whether a build is a dev build is found out by checking of a file "devBuild" in the root directory of DestSol.
     * Those specific option means disabling vSync, and increasing foreground FPS throttling to allow for a swifter
     * game, while lowering it for the background to not eat as much resources. Since game time flow is dependent on
     * FPS, this also means that on dev build, the game may run faster in foreground than background, which is not
     * something we exactly want. Also, since the default FPS for non-dev builds is 60, it ensures that the game will
     * run at the same sane speed in production and the same speed in foreground as well as background.
     *
     * @param applicationConfig App config to configure.
     */
    private static void handleDevBuild(Lwjgl3ApplicationConfiguration applicationConfig) {
        boolean devBuild = java.nio.file.Files.exists(Paths.get("devBuild"));
        if (devBuild) {
            // Run from source without a tweaked working directory. Keep writable data out of the classpath.
            Path data = Path.of("desktop", "run");
            try {
                prepareDevData(DEV_RESOURCES, data);
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot initialize development saves in " + data, e);
            }
            DebugOptions.DEV_ROOT_PATH = data.toString() + File.separator;
            applicationConfig.useVsync(false); // Setting to false disables vertical sync
            //The LWJGL3 backend does not support FPS throttling in the foreground
            //applicationConfig.foregroundFPS = 100; // Use 0 to disable foreground fps throttling
            //applicationConfig.backgroundFPS = 10; // Use 0 to disable background fps throttling
            applicationConfig.setIdleFPS(10);
        }
    }

    static void prepareDevData(Path resources, Path data) throws IOException {
        // Import once as a set. Never resurrect deleted saves or overwrite newer files.
        if (java.nio.file.Files.isDirectory(data)) {
            return;
        }
        Path staging = java.nio.file.Files.createTempDirectory(data.resolveSibling("."), ".save-import-");
        for (String name : List.of(GameOptions.FILE_NAME, Const.SAVE_FILE_NAME, Const.WORLD_SAVE_FILE_NAME,
                Const.MERC_SAVE_FILE, Const.ENTITY_SAVE_FILE)) {
            Path source = resources.resolve(name);
            if (java.nio.file.Files.isRegularFile(source)) {
                java.nio.file.Files.copy(source, staging.resolve(name));
            }
        }
        java.nio.file.Files.move(staging, data);
    }

    /**
     * When flag {@link #NO_CRASH_REPORT} is NOT passed in, overload the uncaught exception behaviour to create a crash
     * dump and report the crash.
     *
     * @param argv App's cmdline args.
     */
    private static void handleCrashReporting(String[] argv) {
        if (Stream.of(argv).noneMatch(s -> s.equals(NO_CRASH_REPORT))) {
            Thread.setDefaultUncaughtExceptionHandler((thread, ex) -> {
                // Get the exception stack trace string
                StringWriter stringWriter = new StringWriter();
                PrintWriter printWriter = new PrintWriter(stringWriter);
                ex.printStackTrace(printWriter);
                String exceptionString = stringWriter.getBuffer().toString();
                logger.error("This exception was not caught:", ex);

                // Create a crash dump file
                String fileName = "crash-" + new SimpleDateFormat("yyyy-dd-MM_HH-mm-ss").format(new Date()) + ".log";
                List<String> lines = Collections.singletonList(exceptionString);
                Path logPath = Paths.get(new MyReader().create(fileName, lines)).getParent();

                // Run asynchronously so that the error message view is not blocked
                new Thread(() -> CrashReporter.report(ex, logPath)).start();
            });
        }
    }

    /**
     * Set up window resolution.
     *
     * When flag {@link DebugOptions#EMULATE_MOBILE} is set, make the app window the size of mobile screen. Otherwise,
     * load the window resolution from game options.
     *
     * @param applicationConfig App config to configure
     * @param options {@link GameOptions} the configuration to read from.
     */
    private static void setScreenDimensions(Lwjgl3ApplicationConfiguration applicationConfig, GameOptions options) {
        if (DebugOptions.EMULATE_MOBILE) {
            applicationConfig.setWindowedMode(640, 480);
        } else {
            if (options.fullscreen) {
                Graphics.DisplayMode mode = null;
                for (Graphics.DisplayMode displayMode : Lwjgl3ApplicationConfiguration.getDisplayModes()) {
                    if (displayMode.width == options.x && displayMode.height == options.y) {
                        mode = displayMode;
                    }
                }
                if (mode != null) {
                    applicationConfig.setFullscreenMode(mode);
                } else {
                    logger.warn("The resolution {}x{} is not supported in fullscreen mode!", options.x, options.y);
                }
            } else {
                applicationConfig.setWindowedMode(options.x, options.y);
            }
        }
    }

    static class DesktopServices extends ServiceRegistry {
        public DesktopServices() {
            this.with(FacadeModuleConfig.class).lifetime(Lifetime.Singleton).use(DesktopModuleConfig::new);
            this.with(ModulePathScanner.class).lifetime(Lifetime.Singleton);
        }
    }

    private static class DesktopModuleConfig implements FacadeModuleConfig {
        @Override
        public File getModulesPath() {
            return Paths.get(".").resolve("modules").toFile();
        }

        @Override
        public ModuleEnvironment.ClassLoaderSupplier getClassLoaderSupplier() {
            return JavaModuleClassLoader::create;
        }

        @Override
        public Module createEngineModule() {
            return new ModuleFactory().createPackageModule("org.destinationsol");
        }

        @Override
        public Class<?>[] getAPIClasses() {
            return new Class<?>[0];
        }
    }

    /**
     * Provides the implementation of SolFileReader used by this class.
     */
    static class MyReader implements SolFileReader {
        @Override
        public String create(String fileName, List<String> lines) {
            Path file = dataPath(fileName);
            try {
                java.nio.file.Files.write(file, lines);
            } catch (IOException e) {
                logger.error("Failed to write to file", e);
            }
            return file.toAbsolutePath().toString();
        }

        @Override
        public List<String> read(String fileName) {
            Path file = DebugOptions.DEV_ROOT_PATH != null && "debugOptions.ini".equals(fileName)
                    ? DEV_RESOURCES.resolve(fileName) : dataPath(fileName);
            try {
                return java.nio.file.Files.readAllLines(file);
            } catch (NoSuchFileException missing) {
                return List.of();
            } catch (IOException e) {
                logger.warn("Failed to read {}", file, e);
                return List.of();
            }
        }

        private Path dataPath(String name) {
            // The desktop backend uses the working directory before Gdx.files is initialized.
            return new File(DebugOptions.DEV_ROOT_PATH, name).toPath();
        }
    }

    private static final class FullScreenWindowPositionAdjustment implements ResizeSubscriber {
        private boolean lastFullScreenState;

        public FullScreenWindowPositionAdjustment(boolean lastFullScreenState) {
            this.lastFullScreenState = lastFullScreenState;
        }

        @Override
        public void resize() {
            //If the game has gone from full-screen to windowed
            if (lastFullScreenState && !Gdx.graphics.isFullscreen()) {
                Graphics.DisplayMode mode = Gdx.graphics.getDisplayMode();
                ((Lwjgl3Graphics) Gdx.graphics).getWindow().setPosition(mode.width / 4, mode.height / 4);
            }

            lastFullScreenState = Gdx.graphics.isFullscreen();
        }
    }
}
