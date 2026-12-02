**Task ID:** issue_723

# Spritesheets shown instead of animations outside of gameplay

<!-- saved 2026-10-02 14:42:30 · slop filter: off · removed 0 chars -->

## 1. Problem Analysis & Constraints
On the main menu background and ship selection previews, animated ship spritesheets render as static flattened sprite grids because NUI lacks an animated image widget.

## 2. Surgical Implementation Plan
1. Cherry-pick PR #724 introducing UIAnimatedImage widget
2. Bind main menu background ship renderer to UIAnimatedImage
3. Configure animation playback frame rates from sprite JSON metadata

## 3. Target Files & Deliverables
- `org/destinationsol/ui/nui/widgets/UIAnimatedImage.java`
- `org/destinationsol/game/screens/MainMenuScreen.java`

## 4. Acceptance Criteria & Verification
- Menu background ships cycle animation frames cleanly
- ./gradlew test passes

**Expected Evidence:** Visual inspection of main menu ship previews and clean build.
