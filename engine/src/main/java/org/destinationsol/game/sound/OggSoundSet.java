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

import java.util.List;

/**
 * Represents a set of random OggSound urns with a single basePitch assigned to every of them.
 * <p>
 * This is an alternative to sounds being randomly fetched from a specified folder -
 * a workflow that isn't viable with gestalt.
 */
public class OggSoundSet extends org.destinationsol.assets.sound.OggSoundSet {
    public OggSoundSet(OggSoundManager oggSoundManager, List<String> urnList, float basePitch) {
        super(oggSoundManager, urnList, basePitch);
    }

    public OggSoundSet(OggSoundManager oggSoundManager, List<String> urnList) {
        this(oggSoundManager, urnList, 1.0f);
    }
}
