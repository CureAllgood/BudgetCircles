# Budget Circles (Android)

A visual, gesture-driven budgeting and savings Android app built with **Kotlin, Jetpack Compose, Material 3, and Jetpack WindowManager**, tailored specifically for the **Samsung Galaxy Z Fold 8** outer cover screen and inner unfolded display.

## Key Features

- **First-Launch Budget Builder Onboarding & Gesture Tutorial**:
  - Guided 4-step setup: set your **Monthly Budget** (plus optional Fixed Bills & Monday/Sunday weekly reset day), build your **first Budget Category**, build your **first Savings Goal** (Target Date or Recurring, with optional Budget → Savings link), and review / optionally quick-add common essentials.
  - Interactive 4-step **Gesture Guide** overlay launches right over your new circles on first run (and is replayable anytime via the `?` icon in Settings), keeping the main screen clean and full-bleed with no permanent hint bar at the bottom.
- **Concentric Multi-Colored Circles**:
  - **Outer Circle**: Active timeframe (defaults to **Week** left in Budget mode, or **Week** saved toward goal in Savings mode).
  - **Inner Circle**: Secondary timeframe (**Month**).
  - Each category renders in its own distinct color segment around both rings.
  - **Tap the rings themselves** to swap Outer ↔ Inner (Week ↔ Month) and update the category amounts list.
  - **Tap inside the center of the circles** to open the numpad.
- **Swipe Gestures & Adaptive Themes**:
  - **Swipe Up**: Smoothly slides and shrinks the concentric circles to a miniature live widget in the **top-left corner** and expands the full list of categories. Swipe down (or tap the tiny circles) to return.
  - **Swipe Left**: Toggles between **Budget Mode** (deep royal blue theme) and **Savings Mode** (deep emerald green theme).
  - **Swipe Right**: Opens **Transactions** when in Budget Mode, or **Savings Contributions** (savings entries only) when in Savings Mode.
- **ATM-Style Auto-Cents Numpad**:
  - Top category selector button styled with the category's accent color, with a **note textbox** right underneath.
  - ATM-style auto-cents input (typing `1 2 5 0` enters `$12.50`) with a **backspace button** right on the amount display (long-press to clear).
  - Clean 4×3 keypad (`1–9`, `+/-`, `0`, and `Enter`). `+/-` defaults to subtract (`−`) in Budget Mode and add (`+`) in Savings Mode.
- **Linked Budget → Savings Categories**:
  - Explicitly link any Budget category to a Savings category in Settings (top-right gear button). Whenever you subtract from that Budget category, the exact same amount is automatically added to the linked Savings category and logged in Savings Contributions.
- **Flexible Budget & Savings Schedules**:
  - **Budget**: Enter a weekly or monthly amount and auto-calculate the other (resets Mondays & 1st of the month).
  - **Savings**: Choose either a **Target Date Goal** (set total target + date and auto-calculate required weekly/monthly pace to close the circles) OR a **Recurring Weekly/Monthly Contribution**.
- **Single-File CSV Backup & Restore**:
  - Export all budget settings, categories, savings target dates, Budget → Savings links, and full transaction history into a single human-readable `.csv` file via Android's native file picker (Google Drive, Downloads, etc.), editable in Google Sheets/Excel.
  - Import directly from Settings or right on Step 1 of Onboarding (with a preview confirmation dialog) so your data carries effortlessly across app updates and reinstalls.
- **Galaxy Z Fold 8 Optimization**:
  - **Outer Cover Screen**: Single-pane flow with full-screen circles, swipe-up category drawer, and slide-over numpad.
  - **Inner Unfolded Screen**: Hinge-aware dual-pane split with Budget/Savings circles on the **left half** and the live ATM numpad docked on the **right half** (preserving live input state across fold/unfold transitions).

## Building & Installing

```bash
# Run JVM unit tests
./gradlew testDebugUnitTest

# Build R8-optimized release APK (recommended for 120Hz performance & smallest size)
./gradlew assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk

# Install to a connected Android device via ADB
adb install -r app/build/outputs/apk/release/app-release.apk

# Or build debug APK for development
./gradlew assembleDebug
```
