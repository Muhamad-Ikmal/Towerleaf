# A seven-day harvest check

Replace the entire `dueThisWeek` method in `TowerLab.java` with this implementation.

```java
static int dueThisWeek(Garden.Tower tower, LocalDate today) {
    int total = 0;
    for (Garden.Crop crop : tower.crops) {
        long days = ChronoUnit.DAYS.between(today, crop.target);
        if (days >= 0 && days < 7) {
            total += crop.count;
        }
    }
    return total;
}
```

Today is day zero. Day six is the seventh included date. Day seven belongs to the following week. The second number to check is the quantity. One batch of ten basil plants contributes ten plants to the result.

Run the exercise again. The output should now contain `Plants due in the next 7 days = 10`. Use the check command in the guide to verify five cases.

## Put the result in Android

1. Inside the `Tower` class in `Garden.java`, copy your working method. Change the signature to `int dueThisWeek(LocalDate today)` and change `tower.crops` to `crops`. The tower now knows its own list. Garden.java already imports ChronoUnit.
2. In `MainActivity.harvests(List<Tower> list)`, insert this code immediately after `section(page, "Harvest checks");`.

```java
int due = 0;
LocalDate today = LocalDate.now();
for (Tower tower : list) {
    due += tower.dueThisWeek(today);
}
paragraph(page, due + " plants to check in the next 7 days");
```

3. Add this test inside `GardenTest`, before the last closing brace. It uses the test class's existing tower and fixed date.

```java
@Test
public void weeklyCountIncludesTodayAndExcludesDaySeven() {
    tower.crops.add(new Crop(1, "Basil", 2, today, today));
    tower.crops.add(new Crop(2, "Mint", 4, today, today.plusDays(6)));
    tower.crops.add(new Crop(3, "Kale", 3, today, today.plusDays(7)));
    assertEquals(6, tower.dueThisWeek(today));
}
```

4. Run the tests and open Harvests. In a freshly restored demo, 18 butterhead plants are due on day six and 12 red oak lettuce plants are due today. The expected total is **30**. After harvesting the red oak batch, the number should fall to **18**. Only restore sample data if you are happy to replace your demo edits.
