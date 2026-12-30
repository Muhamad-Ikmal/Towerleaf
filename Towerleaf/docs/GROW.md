# Towerleaf 1.5 · Towers and pots

## Try the demo in five minutes

1. Open **Garden → My Towers → Tower 01**. Check the 24-hour timeline, the next switch and the daily runtime.
2. Tap **Edit pump schedule → Hot sun**. Enter 25 W and save. The result is 9 h and approximately 0.225 kWh per day. This is the example pump’s electrical energy if the timer follows the plan.
3. Choose **Custom** and change one interval. The chart and totals update on save. Each day or night window begins ON. The end of the window cuts short an incomplete cycle.
4. In **Maintenance intervals**, set optional pH/EC and cleaning checks. Mark the reservoir and flow checks in **Daily care**. An empty tower has no crop care checklist.
5. Open **Garden → My Pots** and try **Still moist** on the balcony chilli. Check the previous watering date in **View pot**. It stays unchanged.
6. In **Plant**, try **Kangkung → Show details**. Select **Add to pot** or **Add to tower**. The first option opens a soil-specific form. The second offers towers with free slots and a create-tower option. Adding a plant to the saved reference list is independent.
7. Open **Harvests** to see checks across both growing methods. Harvesting one pot records one plant and removes the active pot. Deleting an active pot skips the harvest record.
8. Switch to **Menu → Open my garden** for personal use. **Restore demo data** resets only the sample towers and pots.

## Pump plans

| Mode | 07:00–19:00 ON / OFF | 19:00–07:00 ON / OFF | Per 24 h |
| --- | --- | --- | --- |
| Standard | 15 / 30 min | 15 / 45 min | 7 h |
| Hot sun | 15 / 15 min | 15 / 45 min | 9 h |
| Seedling | 5 / 15 min | 5 / 15 min | 6 h |
| Custom | Set both lengths and start | Set both lengths and start | Calculated |

These are example presets requested for this project. Check the instructions for your tower, timer and pump before using one. Some timers cannot program independent day and night windows. Set your timer separately and check the flow in person. The app has no sensor or controller connection. The marker follows the phone’s local clock and updates each minute. It assumes an ordinary 24-hour day and ON at both window starts. The app never changes settings automatically. An optional seedling review appears from day seven.

The energy figure uses the wattage you enter. It excludes standby consumption. A temperature of at least 32°C triggers a reminder to check exposed roots and reservoir levels on an enabled pump plan. The weather reading is manual or fetched on demand. Weather-based top-up notes use your own observations.

## Pot care

- **Watered** records today and schedules the next check after the chosen interval.
- **Still moist** asks again tomorrow without changing the last watering date.
- **Remind later** defers the task for two hours. Enable notifications under **Daily care → Reminders** to receive a follow-up. If you leave alerts off, the task reappears in the app.
- **Mark as fed** advances the optional fertiliser calendar from today. Use the soil product label and your own measurements. Hydroponic rates are never copied into a pot.
- **View pot → Edit** changes the pot name, size, location, soil, plant card, stage date and notes. Care settings come from the saved plant. Library photos carry over with a plant.

There is one approximate daily alert plus postponed soil checks for the currently selected garden. Tower check times are checklist labels. Android can delay notifications, especially in battery-saving modes. The timer preview does not send a notification for every pump cycle.

## Learn by tracing one change

Open [the Java package](../app/src/main/java/com/towerleaf/garden). Begin with PumpPlan.runtime. For 50 minutes at 15 ON / 30 OFF, the first 45 minutes contain 15 minutes of pumping. The last five minutes start a new ON period, producing 20 minutes total. PumpPlan.isOn uses the same start time, including the overnight window.

Then follow Pot.moist, PotScreen.save and GardenStore.savePot. One action changes the next check, persists it in SQLite and redraws the card. Reminder.scheduleLater selects the earliest pending snooze. [GrowTest.java](../app/src/test/java/com/towerleaf/garden/GrowTest.java) exercises these paths. Try changing the two-hour snooze to a user preference and testing both a one-hour and a three-hour delay.

## Data and installation

The supplied preview uses a temporary test signer and application ID com.towerleaf.garden.search. It installs separately from previous Towerleaf builds. It has no access to their private data. Keep the old app installed while you still need those records. The included source has a database migration for developers maintaining an earlier build under their own matching application ID and signing key. For long-term use, build and sign with your own key before entering important data. Clearing storage or removing an installation deletes its local records.

