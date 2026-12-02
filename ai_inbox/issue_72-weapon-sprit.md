**Task ID:** issue_722

# Weapon sprites with isUnderneathHull true render behind external ship hulls

<!-- saved 2026-10-02 14:42:30 · slop filter: off · removed 0 chars -->

## 1. Problem Analysis & Constraints
isUnderneathHull: true currently places the weapon sprite in a background render pass behind all ship hulls. When docked to a station or flying near other ships, the weapon incorrectly draws behind external entities.

## 2. Surgical Implementation Plan
1. Update ShipEngine.java and Drawable.java to calculate Z-index locally relative to owning ship hull
2. Ensure weapon draws behind own ship body, but in front of stations/external objects docked behind the player
3. Verify sprite depth ordering in flight and docked states

## 3. Target Files & Deliverables
- `org/destinationsol/game/ship/ShipEngine.java`
- `org/destinationsol/game/draw/Drawable.java`

## 4. Acceptance Criteria & Verification
- Underneath-hull weapons render behind player hull but in front of docked stations
- Zero depth-sorting regressions on normal ship weapons

**Expected Evidence:** Visual confirmation in-game and passing rendering layer tests.
