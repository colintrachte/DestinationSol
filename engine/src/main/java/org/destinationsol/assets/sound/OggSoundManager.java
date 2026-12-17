/*
 * Copyright 2020 The Terasology Foundation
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
package org.destinationsol.assets.sound;

import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.math.Vector2;
import org.destinationsol.Const;
import org.destinationsol.SolApplication;
import org.destinationsol.assets.Assets;
import org.destinationsol.common.Nullable;
import org.destinationsol.common.SolMath;
import org.destinationsol.common.SolRandom;
import org.destinationsol.game.DebugOptions;
import org.destinationsol.game.GameDrawer;
import org.destinationsol.game.Hero;
import org.destinationsol.game.SolCam;
import org.destinationsol.game.SolGame;
import org.destinationsol.game.SolObject;
import org.destinationsol.game.UpdateAwareSystem;
import org.destinationsol.game.planet.Planet;
import org.destinationsol.game.sound.DebugHintDrawer;

import javax.inject.Inject;
import javax.inject.Provider;
import javax.inject.Singleton;
import java.util.HashMap;
import java.util.Map;

/**
 * This class represents the sound manager used in  DestinationSol. It is responsible for handling and playing all
 * sounds in the game.
 * <p>
 * This class loads the sound as required from {@link Assets}, all you need to do for your sound to be registered is to
 * place the sound in {@code .ogg} format in one of the asset-scanned directories.
 * <p>
 * You can also optionally place a text file with the same name as the ogg file and {@code .soundinfo} extension, that
 * might contain the following: {@code
 * volume=xxx
 * loopTime=xxx
 * }
 * In there, the {@code xxx} stands for a floating point number.<br>
 * {@code volume} specifies the default volume multiplier for the sound, with {@code 1.0} being the value unchanged.<br>
 * {@code loopTime} works as follows: if the loopTime is not specified or set to 0, any new request to play the sound
 * will play it again, even concurrently with itself. If the loopTime is set greater than 0, new request to play the
 * sound will be accepted only when loopTime time units has passed since the beginning of the sound's prior playback, or
 * the request is from different object.
 */
@Singleton
public class OggSoundManager implements UpdateAwareSystem {
    /**
     * A container for all the sounds that have been so far loaded in the game. Sounds are loaded on as needed basis,
     * and once loaded, they persist here till the end of game. String is the fully qualified name of the sound
     * ("module:sound_name").
     */
    private final Map<String, OggSound> soundMap;
    /**
     * A container for working with looping sounds. Looped sounds are stored here per-object, and this map is every
     * while cleared. Explicit removal stops the source before its native body is destroyed.
     * This covers objects removed through {@link SolObject#shouldBeRemoved(SolGame)} and transfers to far space.
     * {@code SolObject} is the object the sound belongs to, inner map's {@code OggSound} is the sound in question,
     * The loop retains the playback ID and an absolute time the sound will stop playing. (Absolute as in not relative to the current time)
     */
    private final Map<SolObject, Map<OggSound, Loop>> loopedSoundMap;

    // Gestalt's bean processor cannot visit record components inside an injected class.
    private static final class Loop {
        private final float until;
        private final Sound backend;
        private final long id;

        Loop(float until, Sound backend, long id) {
            this.until = until;
            this.backend = backend;
            this.id = id;
        }

        void stop() {
            backend.stop(id);
        }
    }
    /**
     * Used for drawing debug hints when {@link DebugOptions#SOUND_INFO} flag is set. See
     * {@link #drawDebug(GameDrawer, SolCam)} for more info.
     */
    private final DebugHintDrawer debugHintDrawer;


    /**
     * This is used only in {@link #update(SolGame, float)}, and is used for ensuring some more resource expensive operations
     * happen only once in a while. This variable functions as game-time countdown, with {@code <= 0} values meaning
     * "Do the operations now".
     */
    private float myLoopAwait;
    private final Provider<SolApplication> applicationProvider;


    protected OggSoundManager() {
        this(null);
    }

    @Inject
    public OggSoundManager(Provider<SolApplication> applicationProvider) {
        soundMap = new HashMap<>();
        loopedSoundMap = new HashMap<>();
        debugHintDrawer = new DebugHintDrawer();
        this.applicationProvider = applicationProvider;
    }

    /**
     * Returns an {@link OggSound} specified by name.
     *
     * @param path Name of the sound in th form "module:soundName"
     * @return The specified sound object.
     */
    public OggSound getSound(String path) {
        return getSound(path, 1.0f);
    }

    /**
     * Returns an {@link OggSound} specified by name and highered/lowered by {@code basePitch}.
     *
     * @param path      Name of the sound in th form "module:soundName"
     * @param basePitch Multiplier to higher/lower sound by.
     * @return The specified sound object.
     */
    public OggSound getSound(String path, float basePitch) {
        if (soundMap.containsKey(path)) {
            final OggSound sound = soundMap.get(path);
            sound.setBasePitch(basePitch);
            return sound;
        }

        OggSound sound = Assets.getSound(path);
        sound.setBasePitch(basePitch);
        soundMap.put(path, sound);
        return sound;
    }

    /**
     * Plays a sound at specified position, or coming from specific source.
     * <p>
     * {@code source} must not be null if the sound is specified to loop, and at least one of {@code source} or
     * {@code position} must be specified.
     *
     * @param game     Game to play the sound in.
     * @param sound    The sound to play
     * @param position Position to play the sound at. If null, source.getPosition() will be used.
     * @param source   Bearer of a sound. Must not be null for looped sounds or when {@code position} is null.
     */
    public void play(SolGame game, PlayableSound sound, @Nullable Vector2 position, @Nullable SolObject source) {
        play(game, sound, position, source, 1f);
    }

    /**
     * Plays a sound at specified position, or coming from specific source.
     * <p>
     * {@code source} must not be null if the sound is specified to loop, and at least one of {@code source} or
     * {@code position} must be specified.
     *
     * @param game             Game to play the sound in.
     * @param playableSound    The sound to play
     * @param position         Position to play the sound at. If null, source.getPosition() will be used.
     * @param source           Bearer of a sound. Must not be null for looped sounds or when {@code position} is null.
     * @param volumeMultiplier Multiplier for sound volume.
     */
    public void play(SolGame game, PlayableSound playableSound, @Nullable Vector2 position, @Nullable SolObject source, float volumeMultiplier) {
        if (playableSound == null || DebugOptions.NO_SOUND) {
            return;
        }

        OggSound sound = playableSound.getOggSound();

        // Perform some initial argument validation
        if (position == null) {
            if (source == null) {
                throw new AssertionError("Either position or source must be non-null");
            }
            position = source.getPosition();
        }
        if (source == null && sound.getLoopTime() > 0) {
            throw new AssertionError("Attempted to loop a sound without a parent object: " + sound.getUrn());
        }

        float volume = getVolume(game, position, volumeMultiplier, sound, game.getCam());

        if (volume <= 0) {
            return;
        }

        // Calculate the pitch for the sound
        float pitch = SolRandom.randomFloat(.97f, 1.03f) * game.getTimeFactor() * playableSound.getBasePitch();

        if (DebugOptions.SOUND_INFO) {
            debugHintDrawer.add(source, position, sound.toString());
        }

        playOnce(source, sound, game.getTime(), volume, pitch);
    }

    /**
     * Calculates the volume a sound should be played at.
     * This method takes several factors in account, more exactly: global game's volume, spreading of sound in vacuum
     * (aka distance to atmosphere of a planet), distance to player, sound's volume multiplier, and volume multiplier
     * passed in as an argument to the method.
     *
     * @param game             Game to play this sound in.
     * @param position         Position to play the sound at.
     * @param volumeMultiplier Special multiplier to multiply the resulting volume by.
     * @param sound            Sound to be played with the calculated volume.
     * @return Volume the sound should play at.
     */
    private float getVolume(SolGame game, Vector2 position, float volumeMultiplier, OggSound sound, SolCam solCam) {
        var application = applicationProvider == null ? game.getSolApplication() : applicationProvider.get();
        float globalVolumeMultiplier = application.getOptions().sfxVolume.getVolume();
        if (globalVolumeMultiplier <= 0) {
            return 0;
        }

        Vector2 cameraPosition = solCam.getPosition();
        Planet nearestPlanet = game.getPlanetManager().getNearestPlanet();

        float airPercentage = 0;
        if (nearestPlanet != null && nearestPlanet.getConfig().skyConfig != null) {
            float distanceToAtmosphere = cameraPosition.dst(nearestPlanet.getPosition()) - nearestPlanet.getGroundHeight() - Const.ATM_HEIGHT / 2;
            airPercentage = SolMath.clamp(1 - distanceToAtmosphere / (Const.ATM_HEIGHT / 2));
        }
        if (DebugOptions.SOUND_IN_SPACE) {
            airPercentage = 1;
        }

        float maxSoundDist = 1 + 1.5f * Const.CAM_VIEW_DIST_GROUND * airPercentage;

        Hero hero = game.getHero();
        float soundRadius = hero.isTranscendent() ? 0 : hero.getHull().config.getApproxRadius();
        float distance = position.dst(cameraPosition) - soundRadius;
        float distanceMultiplier = SolMath.clamp(1 - distance / maxSoundDist);

        return SolMath.clamp(sound.getBaseVolume() * volumeMultiplier * distanceMultiplier * globalVolumeMultiplier);
    }

    /**
     * Returns true when sound should not be played because of loop, false otherwise.
     * <p>
     * Sound should not be played when its {@code loopTime > 0} and {@code loopTime} time units have not yet passed
     * since it was last played on the object.
     *
     * @param source Object playing this sound.
     * @param sound  Sound to be played.
     * @param time   Game's current time.
     * @return true when sound should not be played because of loop, false otherwise.
     */
    private boolean skipLooped(SolObject source, OggSound sound, float time) {
        var loops = loopedSoundMap.get(source);
        Loop active = loops == null ? null : loops.get(sound);
        return active != null && time < active.until;
    }

    void playOnce(SolObject source, OggSound sound, float time, float volume, float pitch) {
        Sound backend = sound.getSound();
        if (backend == null || skipLooped(source, sound, time)) {
            return;
        }
        long id = backend.play(volume, pitch, 0);
        if (id != -1 && sound.getLoopTime() > 0) {
            // Record the very first play as well. Failed starts may retry next frame.
            loopedSoundMap.computeIfAbsent(source, ignored -> new HashMap<>())
                    .put(sound, new Loop(time + sound.getLoopTime(), backend, id));
        }
    }

    public void stopSource(SolObject source) {
        var loops = loopedSoundMap.remove(source);
        if (loops != null) {
            loops.values().forEach(Loop::stop);
        }
    }

    public void endSession() {
        loopedSoundMap.values().forEach(loops -> loops.values().forEach(Loop::stop));
        loopedSoundMap.clear();
        soundMap.clear();
        myLoopAwait = 0;
    }

    /**
     * Draws info about recently played sounds in player proximity when {@link DebugOptions#SOUND_INFO} flag is set.
     *
     * @param drawer GameDrawer to use for drawing
     * @param solCam Display information for drawing
     */
    public void drawDebug(GameDrawer drawer, SolCam solCam) {
        if (DebugOptions.SOUND_INFO) {
            debugHintDrawer.draw(drawer, solCam);
        }
    }

    /**
     * Updates drawer used in {@link #drawDebug(GameDrawer, SolCam)} and removes unnecessary objects.
     *
     * @param game Game currently in progress.
     */
    @Override
    public void update(SolGame game, float timeStep) {
        if (DebugOptions.SOUND_INFO) {
            debugHintDrawer.update(game);
        }

        myLoopAwait -= timeStep;
        if (myLoopAwait <= 0) {
            myLoopAwait = 30;
            cleanLooped(game);
        }
    }

    /**
     * Iterates {@link #loopedSoundMap} and removes any entries that are no longer in the game.
     * <p>
     * (See {@link SolObject#shouldBeRemoved(SolGame)})
     *
     * @param game Game currently in progress.
     */
    private void cleanLooped(SolGame game) {
        // Expire by game time without calling into an already destroyed physics body.
        loopedSoundMap.values().removeIf(loops -> {
            loops.values().removeIf(loop -> loop.until <= game.getTime());
            return loops.isEmpty();
        });
    }

    /**
     * Handles deallocation of resources by the libGdx backend.
     */
    public void dispose() {
        for (OggSound sound : soundMap.values()) {
            sound.doDispose();
        }
        loopedSoundMap.clear();
        soundMap.clear();
    }
}
