// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game.screens;

import org.destinationsol.game.Hero;
import org.destinationsol.game.SolGame;
import org.destinationsol.game.item.ItemContainer;
import org.destinationsol.game.item.SolItem;
import org.destinationsol.game.ship.SolShip;
import org.destinationsol.ui.nui.screens.InventoryScreen;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InventoryTransferTest {
    private final InventoryScreen screen = mock(InventoryScreen.class);
    private final Hero hero = mock(Hero.class);
    private final ItemContainer stock = new ItemContainer();
    private final ItemContainer cargo = new ItemContainer();
    private final SolItem item = mock(SolItem.class);
    private final BuyItemsScreen shop = new BuyItemsScreen() {
        @Override
        public ItemContainer getItems(SolGame game) {
            return stock;
        }

        @Override
        public float getPriceMul() {
            return 1.35f;
        }
    };

    @BeforeEach
    void selectItem() {
        stock.add(item);
        when(screen.getSelected()).thenReturn(stock.getGroup(0));
        when(screen.getSelectedItem()).thenReturn(item);
        when(hero.getItemContainer()).thenReturn(cargo);
        when(item.getPrice()).thenReturn(100f);
    }

    @Test
    void exactQuoteBuysLastItemOnceEvenIfInputRepeats() {
        when(hero.getMoney()).thenReturn(135f);
        assertEquals(135f, shop.priceFor(item));
        assertTrue(shop.purchase(null, screen, hero));
        assertFalse(shop.purchase(null, screen, hero));
        assertTrue(cargo.contains(item));
        assertEquals(0, stock.groupCount());
        verify(hero).setMoney(0f);
        verify(screen).setSelected(null);
    }

    @Test
    void depletedFundsOrFullStackLeaveBothInventoriesUnchanged() {
        when(hero.getMoney()).thenReturn(134f, 135f);
        assertFalse(shop.purchase(null, screen, hero));
        assertEquals(0, cargo.groupCount());
        SolItem other = mock(SolItem.class);
        when(other.isSame(any())).thenReturn(true);
        for (int i = 0; i < 30; i++) {
            cargo.add(other);
        }
        assertFalse(shop.purchase(null, screen, hero));
        assertTrue(stock.contains(item));
        assertFalse(cargo.contains(item));
        verify(hero, never()).setMoney(anyFloat());
    }

    @Test
    void transferringEquippedItemReleasesOwnerAndSelectsRemainingGroup() {
        SolShip owner = mock(SolShip.class);
        when(item.isEquipped()).thenReturn(1);
        stock.add(mock(SolItem.class));
        var remaining = stock.getGroup(0);
        assertTrue(shop.transfer(null, screen, item, cargo, owner));
        verify(owner).maybeUnequip(null, item, true);
        verify(screen).setSelected(remaining);
    }
}
