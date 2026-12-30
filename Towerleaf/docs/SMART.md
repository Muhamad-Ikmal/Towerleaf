# Smart planting in Towerleaf 1.5

## Plant a batch

1. In **Plant**, search for **Selada** and tap **Add**. The card in My plants contains the care information. Tap **Edit** there to change it. When you choose a destination from an unsaved search result, the card is saved first.
2. In **Garden → My Towers**, open a tower with free slots and choose **Add plants**. Tap the plant selector. Type a common name, scientific name or recognised local alias. If nothing matches, **Add new plant** opens the Plant library over your draft. Adding a new card returns it to the form.
3. Enter the quantity. A 24-slot tower with ten other plants allows 1 to 14. While editing a batch, its existing slots become available to that batch. Save is disabled for invalid quantities. SQLite checks capacity again at save time.
4. Enter the date for the stage shown on the card. For lettuce the field is **Transplanting date**. A start of 30 Dec 2026 gives 24 Jan to 3 Feb 2027. The first day is the check date. Crop maturity can vary, so inspect it before harvesting.
5. Check the notes about the shared reservoir. Uncheck **Use saved care settings** to change the batch’s water notes, fertiliser notes or harvest duration. The tower’s shared pump and nutrient schedule are edited separately on the tower. All crops use the same reservoir. A warning appears for mixed plantings, disjoint known EC ranges and conflicting pump preferences. No warning is a guarantee of compatibility.

## Add a pot

Choose **My Pots → Add pot**, give the pot a unique label and choose a saved plant. Soil care is read-only in this form. Use **Edit plant information** to change the source profile. Pot size, location, soil, start date and personal notes belong to the specific pot. A new pot is due for an initial soil check today. Logging a watering starts the selected interval. An optional feeding interval runs from the planting date or most recent feeding.

The standard soil setting is a daily moisture check. Water amounts and fertiliser products are initially blank. Enter your own measurements and product instructions on the card. Tower quantities never carry over into pots.

## When dates are unknown

If Black Pepper has no duration, it can still be saved and grown. The app displays **No harvest reminder**. In the card editor, enter the earliest and latest day counts and the correct starting stage after verifying them for your variety. Leave both fields empty to keep reminders off. Free-text and optional AI reference notes do not generate timers. The numerical range is authoritative. Sixteen offline profiles include numerical estimates. Where the original reference has no clear starting stage, the form uses a general planting date.

## Changes to your library

- **Future only** keeps active copies as they are.
- **Update existing** applies to linked plantings in the current garden. A different counting stage or a custom batch plan protects that planting from bulk changes. To switch its stage, open the planting, reselect the card and enter the correct start date.
- Deleting a card leaves existing plantings and harvest records intact. You can link an older unlinked record by editing it and choosing the corresponding saved card.
- Demo and personal gardens have independent schedules. The library is shared. Editing a library card from a planting form saves the card independently, even if you later cancel the planting.

## Learn the implementation

Start with [PlantingForm.java](../app/src/main/java/com/towerleaf/garden/PlantingForm.java) and follow the selection into [Profile.java](../app/src/main/java/com/towerleaf/garden/Profile.java). The profile keeps day counts separate from the notes. The view recalculates dates and checks the count as you type. [LinkedPlants.java](../app/src/main/java/com/towerleaf/garden/LinkedPlants.java) matches stored copies by botanical ID and updates the active database in a transaction.

Read [SmartTest.java](../app/src/test/java/com/towerleaf/garden/SmartTest.java) and try a new test for the leap day of 2028. What should the check date be 10 days after 19 February?

## Installation

Towerleaf 1.5 uses a separate Android package and a temporary test signing key. Earlier installations retain their own data. There is no automatic import from those installations. For long-term use, build the source under your own consistent application ID and signing key before adding important records.
