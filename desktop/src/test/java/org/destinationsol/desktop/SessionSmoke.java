// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.desktop;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.utils.Timer;
import org.destinationsol.Const;
import org.destinationsol.SolApplication;
import org.destinationsol.game.DebugOptions;
import org.destinationsol.game.SaveManager;
import org.destinationsol.game.ShipConfig;
import org.destinationsol.game.SolCam;
import org.destinationsol.game.SolGame;
import org.destinationsol.game.StarPort;
import org.destinationsol.game.WorldConfig;
import org.destinationsol.modules.ModuleManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

// Optional real backend check. No input events or writes reach the player's profile.
public final class SessionSmoke extends ApplicationAdapter {
    private enum Mode { NEW, TUTORIAL, CONTINUE }

    private final int cycles;
    private SolApplication app;
    private Mode mode;
    private int cycle;
    private String savedHull;
    private int engines;
    private int frames;
    private int moduleCount;
    private List<String> starters;
    private Path checkpoint;
    private Timer.Task stale;

    private SessionSmoke(int cycles) {
        this.cycles = cycles;
    }

    public static void main(String[] args) throws IOException {
        Path root = Files.createTempDirectory(Files.createDirectories(Path.of(args[0])), "profile-");
        System.setProperty("sol.logDir", root.toString());
        DebugOptions.DEV_ROOT_PATH = root.toString();
        DebugOptions.read(new SolDesktop.MyReader());
        DebugOptions.NO_SOUND = true;
        var config = new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(1024, 640);
        config.setInitialVisible(false);
        config.disableAudio(true);
        config.setForegroundFPS(60);
        config.setIdleFPS(60);
        new Lwjgl3Application(new SessionSmoke(Integer.parseInt(args[1])), config);
    }

    @Override
    public void create() {
        app = new SolApplication(60, new SolDesktop.DesktopServices());
        app.create();
        moduleCount = ModuleManager.getEnvironmentStatic().getModulesOrderedByDependencies().size();
        starters = List.copyOf(ShipConfig.playerSpawns(urn -> urn.getModuleName().toString().equals("core")).keySet());
        app.getNuiManager().setScreen(app.getMenuScreens().newShip);
        launch(Mode.NEW);
    }

    private void launch(Mode next) {
        mode = next;
        frames = 0;
        WorldConfig config = new WorldConfig(ModuleManager.getEnvironmentStatic());
        require(config.getModules().size() == moduleCount, "module environment leaked");
        config.setSeed(1728183L);
        String ship = starters.get((cycle / 2) % starters.size());
        if (mode == Mode.CONTINUE) {
            config = SaveManager.continuation().orElseThrow();
            require(config.getSeed() == 1728183L, "seed changed");
            ship = null;
        } else if (mode == Mode.TUTORIAL) {
            ship = "Imperial Small";
        } else if (cycle % 2 == 0) {
            config.getModules().removeIf(module -> !module.getId().toString().equals("core"));
        }
        app.getMenuScreens().loading.setMode(mode == Mode.TUTORIAL, ship, mode != Mode.CONTINUE, config);
        app.getNuiManager().setScreen(app.getMenuScreens().loading);
    }

    @Override
    public void resize(int width, int height) {
        app.resize(width, height);
    }

    @Override
    public void render() {
        app.render();
        SolGame game = app.getGame();
        require(++frames < 600, "game failed to start");
        if (game == null) {
            return;
        }
        if (mode == Mode.NEW && frames == 16) {
            SolCam.DIRECT_CAM_CONTROL = true;
            app.getNuiManager().pushScreen(game.getScreens().mapScreen);
        }
        if (mode == Mode.NEW && frames == 22) {
            require(!SolCam.DIRECT_CAM_CONTROL, "map left free camera held");
            app.getNuiManager().removeScreen(game.getScreens().mapScreen);
            SolCam.DIRECT_CAM_CONTROL = true;
            app.pause();
            app.resume();
            require(!SolCam.DIRECT_CAM_CONTROL, "focus loss left free camera held");
        }
        if (mode == Mode.NEW && frames == 24) {
            var hero = game.getHero();
            var roster = hero.getMercs();
            var waypoints = hero.getWaypoints();
            var cargo = hero.getItemContainer();
            var next = starters.get((cycle / 2 + 1) % starters.size());
            var hull = ShipConfig.load(game.getHullConfigManager(), next, game.getItemMan()).getHull();
            hero.changeHull(game, hull, cycle % 2 == 0);
            require(roster == hero.getMercs() && waypoints == hero.getWaypoints(), "lost companions or navigation");
            require(cargo == hero.getItemContainer() && cargo.contains(hero.getHull().getEngine()), "unowned engine");
            savedHull = hull.getInternalName();
            var spare = hull.getEngineConfig().exampleEngine.copy();
            cargo.add(spare);
            engines = cargo.count(spare);
            require(engines >= 2, "missing spare engine");
        }
        if (frames < 30) {
            return;
        }
        float credits = 111.75f + cycle;
        switch (mode) {
            case NEW -> {
                app.resize(0, 640);
                app.resize(1024, 640);
                game.getHero().setMoney(credits);
                stale = timer(game);
                stale.run();
                require(Files.isRegularFile(shipFile()), "autosave failed");
                app.finishGame();
                require(!stale.isScheduled(), "timer still running");
                checkpoint = shipFile();
                launch(Mode.TUTORIAL);
            }
            case TUTORIAL -> {
                require(timer(game) == null, "tutorial created a timer");
                app.finishGame();
                require(checkpoint.equals(shipFile()), "tutorial changed the checkpoint");
                launch(Mode.CONTINUE);
            }
            case CONTINUE -> {
                require(game.getHero().getMoney() == credits, "credits changed");
                var hull = game.getHero().getHull();
                require(savedHull.equals(hull.getHullConfig().getInternalName()), "hull changed");
                var cargo = game.getHero().getItemContainer();
                require(cargo.contains(hull.getEngine()), "unowned reloaded engine");
                require(engines == cargo.count(hull.getHullConfig().getEngineConfig().exampleEngine), "engine count changed");
                game.getHero().setMoney(222.25f);
                if (cycle % 2 == 1) {
                    interruptTransit(game);
                }
                Path departure = shipFile();
                app.finishGame();
                if (cycle % 2 == 1) {
                    require(departure.equals(shipFile()), "exit saved a partial trip");
                }
                Path latest = shipFile();
                // Reproduce an already posted callback without waiting for wall time.
                stale.run();
                require(latest.equals(shipFile()), "old timer overwrote the new checkpoint");
                stale = null;
                System.out.println("Session cycle " + ++cycle + " passed");
                if (cycle >= cycles) {
                    Gdx.app.exit();
                } else {
                    launch(Mode.NEW);
                }
            }
        }
    }

    private static void interruptTransit(SolGame game) {
        var objects = game.getObjectManager();
        var hero = game.getHero();
        var ship = hero.getShip();
        var port = (StarPort) objects.getFarPorts().getFirst().toObject(game);
        objects.addObjNow(game, port);
        // Place the ship at the gate and synchronize the cached position before the next tick.
        ship.getHull().getBody().setTransform(port.getPosition(), 0);
        ship.getPosition().set(port.getPosition());
        // The mixed controller steers toward the cursor even without a pressed key.
        // Ports only pull pilots who have released steering and thrust.
        game.getScreens().oldMainGameScreen.releaseFlightControls();
        float balance = hero.getMoney();
        port.update(game);
        require(hero.isTranscendent() && objects.isPendingRemoval(ship), "departure failed");
        float paid = hero.getMoney();
        require(paid < balance, "missing fare");
        port.update(game);
        require(hero.getMoney() == paid, "duplicate fare");
        var saved = SaveManager.readShip(game.getHullConfigManager(), game.getItemMan());
        require(saved.getCredits() == balance, "departure checkpoint already charged fare");
    }

    private static Path shipFile() {
        Path ship = Path.of(SaveManager.getResourcePath(Const.SAVE_FILE_NAME)).toAbsolutePath().normalize();
        require(ship.startsWith(Path.of(DebugOptions.DEV_ROOT_PATH).toAbsolutePath().normalize()), "save escaped test profile");
        return ship;
    }

    private static Timer.Task timer(SolGame game) {
        try {
            var field = SolGame.class.getDeclaredField("autosave");
            field.setAccessible(true);
            return (Timer.Task) field.get(game);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void require(boolean success, String reason) {
        if (!success) {
            throw new AssertionError(reason);
        }
    }

    @Override
    public void dispose() {
        app.dispose();
    }
}
