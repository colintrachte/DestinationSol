/*
 * Copyright 2016 MovingBlocks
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
package org.destinationsol.game.sound;

import com.badlogic.gdx.math.Vector2;
import org.destinationsol.assets.sound.PlayableSound;
import org.destinationsol.common.Nullable;
import org.destinationsol.game.SolGame;
import org.destinationsol.game.SolObject;

// Keep the original module entry point while sharing the asset manager's
// validation, volume, pitch, loop scheduling and playback implementation.
public class OggSoundManager extends org.destinationsol.assets.sound.OggSoundManager {
    /**
     * Plays a sound. Source must not be null.
     *
     * @param position         position of a sound. If null, source.getPosition() will be used
     * @param source           bearer of a sound. Must not be null for looped sounds
     * @param volumeMultiplier multiplier for sound volume
     */
    @Override
    public void play(SolGame game, PlayableSound playableSound, @Nullable Vector2 position, @Nullable SolObject source, float volumeMultiplier) {
        super.play(game, playableSound, position, source, volumeMultiplier);
    }

    /**
     * Plays a sound. Source must not be null.
     *
     * @param position position of a sound. If null, source.getPosition() will be used
     * @param source   bearer of a sound. Must not be null for looped sounds
     */
    @Override
    public void play(SolGame game, PlayableSound sound, @Nullable Vector2 position, @Nullable SolObject source) {
        this.play(game, sound, position, source, 1f);
    }

    public void update(SolGame game) {
        super.update(game, game.getTimeStep());
    }
}
