# Towerleaf

Towerleaf helps home gardeners track hydroponic towers and soil pots on Android. A gardener can search for a plant in four languages, check how many slots remain in a tower and schedule the next harvest check.

<img src="Towerleaf/docs/Garden.png" width="245" alt="Tower capacity and harvest dates" /> <img src="Towerleaf/docs/Plant.png" width="245" alt="Plant search results" /> <img src="Towerleaf/docs/Pots.png" width="245" alt="Soil pot care reminders" />

## How it works

- **Java and SQLite** keep plant profiles on the device. Recording a harvest and freeing the occupied slots happen in one database transaction.
- **Offline search** covers 199 plant entries with 18 built-in care guides. Local names share a botanical ID. Suggestions handle partial names and common typos.
- **iNaturalist and Open-Meteo** provide additional plant lookups and local weather. The garden still works offline.
- **JUnit and Robolectric** cover search, storage, reminders and Android screens. All 48 automated tests passed for version 1.5.

See the [Java walkthrough](Towerleaf/START-HERE.md) or jump to the [build instructions](#build).

## Search by a name you know

Try typing **limau**, **cili**, **空心** or **தக்காள**. Tap a suggested name to see its card. Search for **sawi** to compare several matches. Check the scientific name before saving. The [multilingual directory](Towerleaf/docs/DIRECTORY.md) lists all entries in Malay, English, Mandarin and Tamil.

![Four examples of plant suggestions](Towerleaf/docs/Search.png)

## App language

Tap **EN ▾** or **Menu → Language**. Choose English, Bahasa Melayu, 简体中文 (Mandarin) or தமிழ். The app saves your choice on the device. See the [language walkthrough](Towerleaf/docs/LANGUAGES.md) for how labels, reminders and plant names work.

![Garden in English, Malay, Simplified Chinese and Tamil](Towerleaf/docs/Languages.png)

## Smart planting

<img src="Towerleaf/docs/Picker.png" width="265" alt="Search saved cards" /> <img src="Towerleaf/docs/Smart.png" width="265" alt="Automatic planting form" /> <img src="Towerleaf/docs/Limit.png" width="265" alt="Inline slot error" />

Start with the [Smart planting guide](Towerleaf/docs/SMART.md). Add your first card to **Plant → My plants**. Open **My Towers → Add plants** or **My Pots → Add pot** and select it. A saved profile provides the care notes and timing. Only tower batches have local care overrides. The first day of a known harvest range starts the harvest check. Cards without numerical durations leave the check unset.

## Towers and pots

<img src="Towerleaf/docs/Pump.png" width="300" alt="Pump schedule preview and cycle timeline" /> <img src="Towerleaf/docs/Pots.png" width="300" alt="Soil pot dashboard with a moisture check" />

Open **Garden → My Towers** or **My Pots**. Select a tower to preview its day and night pump schedule and estimate energy use. Open a pot to change its soil checks and feeding dates. The [Grow walkthrough](Towerleaf/docs/GROW.md) covers the demo, reminders and Java code. A physical pump timer is required for real automation.

## Plant library

Open **Plant** and try **Kangkung**, **空心菜**, or **Ipomoea aquatica**. Use **Add** to keep a card in **My plants**. Read the [Plant walkthrough](Towerleaf/docs/PLANT.md) for the search logic, amounts, sources and a coding exercise. The [optional generative AI service](Towerleaf/care-worker/README.md) requires a separate deployment.

Towerleaf 1.5 uses the application ID com.towerleaf.garden.search. It can coexist with the earlier Towerleaf demo. Garden records do not transfer. For ongoing use, build and consistently sign your own copy before storing important data.

## First run

1. The demo has three towers with 72 slots. Try the **Open** and **Full** filters.
2. Tap Tower 03, choose **Harvest all & reset tower**, and confirm. Its 12 plants move to **Harvests**, and the tower has all 24 slots free. Choose **Menu → Restore demo data** to restore the three towers and two sample pots.
3. Choose **Menu → Open my garden** for a separate empty garden. Add a tower using the number of physical planting pockets, then add one batch per crop and planting date.
4. Open the tower and select **Edit care plan**. Set the daily reservoir check, observed top-up volumes and optional nutrient plan. Open **Set weather** to enter a local temperature or search for a city.
5. Under **Daily care**, check off tasks. Use **Reminders** to enable one daily Android notification, then grant notification permission if prompted. Its time is approximate. Per-tower times appear in the checklist. Confirm the starting stage and harvest range in each saved card.

Each tower has a shared reservoir. A temperature reading selects the saved amount for below 25°C, 25°C to below 32°C, or 32°C and above. These bands illustrate a software rule. Demo quantities are fictional. Measure water levels and use the instructions for your nutrient product. The app does not control pumps, sense water levels or prescribe doses.

## Build

Open the inner [Towerleaf folder](Towerleaf/) in Android Studio. It contains the app and gradle folders. Run the commands below from that folder. Use JDK 21 for Gradle, Android SDK Platform 36 and Build Tools 36.0.0. The Gradle wrapper downloads Gradle 8.11.1. The included Android Gradle plugin is 8.10.1. The app runs on Android 8.0 (API 26) or later.

On Windows, in PowerShell, run

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

On macOS or Linux, run

```sh
chmod +x gradlew
./gradlew testDebugUnitTest assembleDebug
```

The debug APK appears in `app/build/outputs/apk/debug/`. The first build and first Robolectric run require network access. For ongoing use, sign your own builds with the same private key. Keep it outside Git. Installing a build with a different signing key under the same package name may require removing the earlier installation and losing its data.

## Architecture

| Class | Role |
| --- | --- |
| MainActivity | Garden, daily checklist, harvest history, notifications and editing flows |
| Profile, ProfileFields | Structured schedule fields and profile editor |
| PlantingForm | Saved card picker, quantity checks, stage dates and tower-only overrides |
| LinkedPlants | Optional updates to existing planting records in the active garden |
| PumpPlan, PumpScreen | Wall-clock cycles, projected runtime, energy, maintenance and a timeline |
| Pot, PotScreen | Soil moisture checks, feeding, pot forms and harvest dates |
| PlantScreen, PlantLibrary | Search, photos, editable saved cards and SQLite storage |
| Plant, PlantIndex, NameSearch, PlantPhotos | Amounts, name matching, iNaturalist lookup and image cache |
| CareAI | Optional connection to your backend for AI estimates |
| Views | Native Android layouts, date and time pickers, form validation |
| Garden | Slot arithmetic, water bands, feeding schedule, calendar and reminder logic |
| GardenStore | SQLite persistence, capacity checks inside transactions, batch and tower harvests |
| Weather | HTTPS requests on a background executor with a manual fallback |
| Reminder | Local alarms, notification channel and rescheduling on reboot or clock change |

Only active crops occupy slots. The database moves crops into harvest history inside a single transaction. Demo and personal gardens have separate databases. JUnit tests cover the rules, and Robolectric tests cover Android screens, SQLite and alarm scheduling.

## Data and permissions

- The garden stays in app-private storage. Clearing app data or uninstalling deletes the records. The earlier web dashboard has its own storage and does not sync.
- Optional city lookup sends a place name to [Open-Meteo Geocoding](https://open-meteo.com/en/docs/geocoding-api) and the selected city's coordinates to [Open-Meteo Weather](https://open-meteo.com/en/docs). No GPS permission or account is needed. A live reading expires after three hours and a manual reading after 24 hours. Refresh on demand.
- Notifications are opt-in. The reboot receiver restores the daily alarm. If notifications are blocked, check Android notification settings and re-enable the reminder in the app.

## Credits

Plant data and remote photos from [iNaturalist](https://www.inaturalist.org/). See [photo credits](Towerleaf/docs/PHOTOS.md) and [care references](Towerleaf/docs/PLANT.md). Weather by [Open-Meteo](https://open-meteo.com/), city data by [GeoNames](https://www.geonames.org/). DM Sans and Fraunces are bundled with their font licences under app/src/main/assets. The botanical artwork and the initial implementation were created with AI assistance.

## Try a small extension

To add a harvest forecast, write a unit test for two batches with check dates one and eight days from today. Count the plants due within the next week. Show the result above the upcoming checks on the Harvests tab. The existing Garden and GardenTest classes are starting points.

## Running the tests

Use the Android build commands above to run the app tests. Run <code>node --test care-worker/test.mjs</code> for the optional service fixtures. The separate console challenge in practice deliberately contains a TODO. Its check command will fail until you complete the exercise in START-HERE.md.

Use JDK 21 for the Android 16 simulations. PreviewTest draws the Garden, Pump, Pots, Care and Plant screens with Robolectric native graphics on supported desktop hosts and writes the previews under app/build/. Physical-device testing is still useful for Android notification permissions, battery restrictions and network behaviour.
