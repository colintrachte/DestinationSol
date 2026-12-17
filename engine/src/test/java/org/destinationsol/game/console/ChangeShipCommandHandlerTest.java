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
package org.destinationsol.game.console;

import org.destinationsol.game.Hero;
import org.destinationsol.game.SolGame;
import org.destinationsol.game.console.commands.ChangeShipCommandHandler;
import org.destinationsol.game.console.exceptions.CommandExecutionException;
import org.destinationsol.game.ship.hulls.HullConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
public class ChangeShipCommandHandlerTest {

    private ChangeShipCommandHandler commandHandler;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private SolGame game;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private Hero hero;

    @BeforeEach
    public void init() {
        commandHandler = new ChangeShipCommandHandler();
    }

    @Test
    public void shouldNotChangeShipWhenNonExistingShipPassed() {
        assertThrows(CommandExecutionException.class, () -> commandHandler.changeShip(game, null));
        verifyNoInteractions(game);
    }

    @Test
    void transitCannotReplaceTheTravellingShip(@Mock HullConfig hull) {
        when(game.getHero()).thenReturn(hero);
        when(hero.isAlive()).thenReturn(true);
        when(hero.isTranscendent()).thenReturn(true);
        assertThrows(CommandExecutionException.class, () -> commandHandler.changeShip(game, hull));
        verify(hero, never()).changeHull(any(), any(), org.mockito.ArgumentMatchers.anyBoolean());
    }
}
