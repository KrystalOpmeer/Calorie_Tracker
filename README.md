# Calorie Tracker

A simple, offline calorie tracker for Android, built around Indian food. Log what you eat
from a catalog of more than 5,400 dishes, see how you're tracking against a personal daily
target, and follow your progress over time. There are no accounts, no ads and no internet
needed: all your data stays on your phone.

## Features

- **Personal daily target**: worked out from your age, sex, height, weight, activity level and
  goal (lose, maintain or gain) using the Mifflin–St Jeor equation. It never goes below a safe
  floor (1,200 kcal for women, 1,500 kcal for men).
- **Indian food catalog**: 5,400+ foods (South Indian, Kerala, Malabar, Karnataka, dals, curries,
  grains, snacks, dairy, non-veg and packaged groceries), each with a serving size and calories.
- **Fast logging**: search ignores case and punctuation. You can also pick from recent foods
  and favourites, or copy yesterday's meals. Foods are logged as breakfast, lunch, snacks or
  dinner; the meal is picked for you based on the time of day, and you can change it.
- **Custom foods**: add your own dishes when something isn't in the catalog.
- **Today screen**: a calorie ring and a per-meal breakdown. Swipe to delete, with Undo.
- **Progress**: weekly and monthly calorie charts, a weight trend line, and on-target stats.
  If you log a weight more than 2 kg away from your profile weight, the app offers to
  recalculate your target.
- **Meal reminders**: optional notifications for each meal. They are skipped when you've
  already logged that meal.
- **CSV export**: share your full log as a spreadsheet-friendly CSV file.
- **Light, dark or system theme**, with an adaptive and themed (Android 13+) app icon.
- **Accessibility**: every button has a screen-reader label and a touch target of at least 48dp.

## Requirements

| | |
|---|---|
| Android version | 8.0 (API 26) or newer |
| Target SDK | 37 |
| Build tools | Android Studio (bundled JDK 17+), Android SDK 37 |

## Tech stack

- **Kotlin** 2.4 and **Jetpack Compose** (Material 3)
- **Hilt** for dependency injection
- **Room** for the food catalog and log, and **DataStore** for the profile and settings
- **WorkManager** for seeding the catalog on first launch and for meal reminders
- **Navigation Compose** with type-safe routes
- **Vico** for charts
- **JUnit 4 + Robolectric + Compose UI test** for tests

## Project structure

```
app/src/main/
├── assets/foods.csv            Bundled food catalog (seeded into Room on first launch)
└── java/com/ecity/calorietracker/
    ├── data/
    │   ├── csv/                CSV parsing for the catalog
    │   ├── export/             CSV export + FileProvider sharing
    │   ├── local/              Room database, DAOs and entities
    │   ├── reminder/           Notification, scheduling and worker for meal reminders
    │   ├── repository/         Food, log and profile repositories
    │   └── seed/               First-launch catalog seeding
    ├── di/                     Hilt modules
    ├── domain/                 Pure Kotlin logic: target calculator, validation, search,
    │                           progress stats, reminder schedule, CSV writer
    └── ui/                     Compose screens: onboarding, today, search, custom food,
                                progress, profile/settings, theme, navigation
```

The `domain` layer has no Android dependencies, so most of the logic is covered by plain JVM
unit tests.

## Building

Clone the project and open it in Android Studio, or build from the command line.

**Debug build** (signed with the automatic debug key):

```powershell
.\gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

**Run the tests:**

```powershell
.\gradlew testDebugUnitTest
```

> If Gradle complains about the Java version, point `JAVA_HOME` at Android Studio's bundled JDK,
> for example `$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"` on Windows.

### Signed release build

Release builds are minified and need your own signing key. The key and its passwords are
**not** part of this repository.

1. Create a keystore (once):
   ```powershell
   keytool -genkeypair -v -keystore release-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias calorietracker
   ```
2. Create `keystore.properties` in the project root:
   ```properties
   storeFile=release-key.jks
   storePassword=YOUR_PASSWORD
   keyAlias=calorietracker
   keyPassword=YOUR_PASSWORD
   ```
3. Build:
   ```powershell
   .\gradlew assembleRelease
   ```

The signed APK is written to `app/build/outputs/apk/release/app-release.apk`. Without
`keystore.properties`, Gradle produces `app-release-unsigned.apk` instead, which phones won't
install.

> Never commit `keystore.properties` or the `.jks` file; both are listed in `.gitignore`. Back
> them up privately: every future update must be signed with the same key.

## Installing on a phone

Copy `app-release.apk` to the phone and open it. Android will ask you to allow installs from
that source (Files, Chrome, WhatsApp and so on), and Play Protect may warn about an unknown
developer; choose **More details → Install anyway**.

## Privacy

Everything you enter (profile, food log, weights and custom foods) is stored only on your
device. The app makes no network requests. The CSV export is only shared when you choose to
share it.

## Disclaimer

Calorie values are estimates for typical servings and will vary with recipes and portion sizes.
This app is not medical advice. Talk to a doctor or dietitian before making major changes to
your diet.
