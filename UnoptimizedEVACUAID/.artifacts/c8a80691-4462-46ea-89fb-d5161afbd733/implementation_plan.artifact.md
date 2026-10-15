# Modularizing UI with Jetpack Compose Screens

This plan outlines how to separate UI components into dedicated "Screen" files, mimicking the legacy Fragment model. This approach improves code organization, reusability, and enables side-by-side coding with previews.

## User Review Required

> [!IMPORTANT]
> This change introduces a new directory structure (`ui/screens`) to the project. Please verify if this aligns with your preferred package naming conventions.

## Proposed Changes

The goal is to move screen-specific UI logic out of `MainActivity.kt` and into individual files.

### UI Components

#### [NEW] [HomeScreen.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/ui/screens/HomeScreen.kt)
- Create a new file for the "Home" screen.
- Define a `HomeScreen` composable function.
- Include a `@Preview` function to enable real-time UI development.

#### [NEW] [FavoriteScreen.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/ui/screens/FavoriteScreen.kt)
- Create a new file for the "Favorite" screen.
- Define a `FavoriteScreen` composable function and its preview.

#### [NEW] [ProfileScreen.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/ui/screens/ProfileScreen.kt)
- Create a new file for the "Profile" screen.
- Define a `ProfileScreen` composable function and its preview.

#### [MODIFY] [MainActivity.kt](file:///D:/GIO/UnoptimizedEVACUAID/app/src/main/java/com/application/unoptimizedevacuaid/MainActivity.kt)
- Refactor the `UnoptimizedEVACUAIDApp` composable to delegate screen rendering to the newly created screen composables based on the current destination.

## Verification Plan

### Manual Verification
- Open each new screen file in Android Studio and verify that the **Split/Design** view correctly renders the `@Preview`.
- Run the app on a device/emulator and verify that navigating between "Home", "Favorite", and "Profile" correctly displays the corresponding screen content.
