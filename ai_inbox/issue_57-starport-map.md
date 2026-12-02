**Task ID:** issue_572

# Starport map sprites do not line up with actual positions

<!-- saved 2026-10-02 14:42:30 · slop filter: off · removed 0 chars -->

## 1. Problem Analysis & Constraints
StarPort icons on the in-game galaxy map drift from their physical world positions due to an incorrect offset origin applied during coordinate projection in MapScreen.java.

## 2. Surgical Implementation Plan
1. Inspect StarPort.java world position retrieval vs MapScreen.java screen-projection math
2. Remove erroneous half-dimension offset applied twice during coordinate transformation
3. Add unit test verifying world-to-map screen projection equality for stationary celestial anchors

## 3. Target Files & Deliverables
- `org/destinationsol/game/screens/MapScreen.java`
- `org/destinationsol/game/StarPort.java`

## 4. Acceptance Criteria & Verification
- Clicking a starport icon on the map centers the viewport directly on the physical station
- Zero drift across zoom levels

**Expected Evidence:** Mathematical alignment assertions in unit tests.
