# Learn Towerleaf by changing it

For the search changes in 1.5, try [the Plant tab tutorial](docs/PLANT.md) and browse [the plant directory](docs/DIRECTORY.md). To see how the language setting works, follow [the app language walkthrough](docs/LANGUAGES.md). Try changing the app to Bahasa Melayu, then search for 空心菜. Compare the local label with the scientific name.

Start with [Smart planting](docs/SMART.md) for the saved plant picker, date calculations and capacity checks. Then open [the Grow walkthrough](docs/GROW.md). It explains how to calculate pumping time and keep a soil check separate from a watering.

For plant search, start with [Learn the Plant tab](docs/PLANT.md). You can trace Kangkung from search to storage and practise adding a local name.

Start with one question. **If a tower has 24 pockets, 10 basil plants and 8 mint plants, how does the app know it has six empty slots?**

The project contains the complete Android app. The separate `practice` folder runs the same Java calculations on a computer without an emulator. You can change the exercise without breaking the app.

## 1. Run the garden model

Extract the ZIP first. In Android Studio, open the **TowerleafAndroid** directory containing `settings.gradle`. Open the Terminal there. For the practice program you only need a JDK such as Java 21.

| What you want to do | Windows PowerShell | macOS or Linux |
| --- | --- | --- |
| Run the console example | ` .\practice\run.cmd ` | `sh practice/run.sh` |
| Check your exercise | ` .\practice\run.cmd check ` | `sh practice/run.sh check` |
| Test and build the Android app | ` .\gradlew.bat testDebugUnitTest assembleDebug ` | `sh gradlew testDebugUnitTest assembleDebug` |

The Windows script looks for a JDK in JAVA_HOME, your PATH or Android Studio's default installation. If it cannot find javac, point JAVA_HOME at a JDK 21 folder and open a new terminal.

Open [TowerLab.java](practice/TowerLab.java). Read it from the first line inside `main`. Compare the terminal with these checkpoints.

| Action | Batches | Plants | Open slots |
| --- | ---: | ---: | ---: |
| Add basil and mint | 2 | 18 | 6 |
| Try to fit seven extra plants | 2 | 18 | 6 |
| Harvest the basil | 1 | 8 | 16 |
| Empty the tower | 0 | 0 | 24 |

The weekly forecast initially prints zero because you will write that part in step 4.

## 2. Follow six open slots into the interface

Look in [Garden.java](app/src/main/java/com/towerleaf/garden/Garden.java). Each **Crop** represents one batch with a plant count, a planting date and a target date. A **Tower** has a capacity and a list of those batches.

```java
int used() {
    int count = 0;
    for (Crop c : crops) count += c.count;
    return count;
}

int free() {
    return capacity - used();
}
```

Read the loop aloud. For each batch in the list, add its plant count to the running total. The first pass makes the total 10 and the second makes it 18. The list itself has only two entries. Subtracting its size would incorrectly show 22 open slots.

**Try it.** In TowerLab.java change the mint count from 8 to 11. Predict the new free space, run the example, then change it back. You should see three open slots before harvest.

**Why two arguments?** `checkSpace(7, 0)` checks a new batch. Editing the ten basil plants into a batch of twelve uses `checkSpace(12, 10)`. Six free slots plus the ten being replaced give you room for up to sixteen. The check itself never writes to the database.

## 3. Trace a real Android action

Open the `app` run configuration and choose a connected phone or emulator running Android 8.0 or later. For the build requirements see [README.md](README.md). The demo is separate from personal records.

In Tower 01, choose **Add plants** and try entering seven plants. On a fresh demo only six slots are open. Try again with six and see how the Full filter changes.

Use Android Studio's search to follow the methods below. Tap the gutter next to a statement to set a breakpoint and run the app in Debug mode. Inspect `n`, `old` and `t.free()` when you tap Save.

| Stage | Where to look | Why it matters |
| --- | --- | --- |
| Build the form | [MainActivity.java](app/src/main/java/com/towerleaf/garden/MainActivity.java) → cropForm | The Save callback reads the fields and checks the quantity and dates. |
| Check the rules | [Garden.java](app/src/main/java/com/towerleaf/garden/Garden.java) → checkSpace | The app rejects invalid counts before writing. |
| Save the batch | [GardenStore.java](app/src/main/java/com/towerleaf/garden/GardenStore.java) → saveCrop | SQLite checks capacity again, excluding the batch being edited. |
| Refresh the view | MainActivity → render → overview | The app reads current records and recalculates the totals. |
| Harvest | MainActivity → finishCrop → GardenStore.finish | A batch leaves the active crops table. Its name and quantity enter harvest history in the same transaction. |

**Experiment.** Harvest one crop in a mixed tower, close the app and reopen it. The other crop stays in the tower. The harvested batch appears under Harvests. If a database write fails before the transaction succeeds, SQLite rolls back the changes together.

## 4. Build your first extension

Add a count of plants due for a harvest check over **seven calendar dates including today**. Start in [TowerLab.java](practice/TowerLab.java) inside `dueThisWeek`.

1. Loop over all crops in the tower.
2. Use `ChronoUnit.DAYS.between(today, crop.target)` to get the number of days until each target.
3. Include differences from 0 to 6. Leave out past dates and day 7.
4. Add each qualifying crop's plant count to `total` and return it.

Run the example. Expect **10** because basil is due on day 2, while mint is due on day 8. Run the check command at the top of this guide. The starter intentionally fails until you implement the method. [CheckWeek.java](practice/CheckWeek.java) checks five cases, including a week that crosses New Year.

Read [the worked answer](practice/ANSWER.md) after trying it. It also shows how to move the feature into the Harvests screen and add a JUnit test.

## 5. Understand what the phone does

- [Views.java](app/src/main/java/com/towerleaf/garden/Views.java) builds the native buttons, cards and dialogs. Change a button label here or in MainActivity to see how the two classes work together.
- [Weather.java](app/src/main/java/com/towerleaf/garden/Weather.java) looks up a city and fetches outdoor temperature. The method `Tower.litres()` picks one of the user's three saved volumes. Try 24.9, 25, 31.9 and 32°C. A missing reading produces no suggested volume. The example values are for practicing Java.
- [Reminder.java](app/src/main/java/com/towerleaf/garden/Reminder.java) schedules one approximate daily alarm. Android delivers it to `onReceive()`, which schedules the next alarm and posts a notification if permitted. Each tower has separate check times in the app.
- [GardenTest.java](app/src/test/java/com/towerleaf/garden/GardenTest.java) tests the arithmetic. [AndroidTest.java](app/src/test/java/com/towerleaf/garden/AndroidTest.java) tests Android screens, alarms and database changes.

## 6. Prepare to demo your work

Create a Git commit for your own weekly forecast and its test. In an interview, show the full tower before a harvest and the newly available slots afterwards. Explain why you count plants instead of batches and why the two database changes belong together. Distinguish your garden idea and the changes you made from the AI-assisted starting implementation.
