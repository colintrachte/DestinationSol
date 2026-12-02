**Task ID:** issue_701

# Crash at end of tutorial on entity cleanup and state transition

<!-- saved 2026-10-02 14:42:30 · slop filter: off · removed 0 chars -->

## 1. Problem Analysis & Constraints
When a player completes all tutorial stages in DestinationSol, TutorialManager unloads tutorial actors, but MainGameScreen triggers a NullPointerException because tutorial state callbacks attempt to read removed player entities.

## 2. Surgical Implementation Plan
1. Audit TutorialManager.java finish/teardown sequence
2. Add null-check guards in MainGameScreen and TutorialManager on entity dereferencing during state exit
3. Trigger standard transition callback to MainMenuScreen cleanly
4. Add headless regression test exercising tutorial completion

## 3. Target Files & Deliverables
- `org/destinationsol/game/tutorial/TutorialManager.java`
- `org/destinationsol/game/screens/MainGameScreen.java`

## 4. Acceptance Criteria & Verification
- Tutorial runs through stage completion without throwing NullPointerException
- ./gradlew test passes cleanly with zero errors

**Expected Evidence:** Successful completion log and passing automated test suite.
