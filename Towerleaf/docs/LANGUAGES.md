# Towerleaf 1.5 · App language

Tap the language button beside the top menu, or choose **Menu → Language**. The choices are **English**, **Bahasa Melayu**, **简体中文 (Mandarin)** and **தமிழ்**. The choice applies to this installation. The initial language is English.

![All four garden screens](Languages.png)

## What changes

- Navigation, garden and care screens, plant forms, pump controls, confirmations, validation and reminder messages.
- Date labels and calendars. The same planting day and harvest interval are used in every language.
- Localised names for all 199 entries. The 18 original profiles include care references. You can search the saved list by local names and scientific names in any interface language. Try **Kangkung**, **空心菜**, **நீர்க்கீரை** and **Water spinach**.
- Notifications issued after a language change use the new setting. Existing notifications may still show the previous language.

User records are not rewritten when switching languages. Personal notes, manually entered values, scientific names, credits, external search results and optional AI responses may stay in their original languages. Offline screens and language selection work without an internet connection.

## Code walkthrough

1. [Lang.java](../app/src/main/java/com/towerleaf/garden/Lang.java) persists the language tag in Android SharedPreferences. The activity and reminder receiver read it when they start.
2. [Views.java](../app/src/main/java/com/towerleaf/garden/Views.java) attaches a configuration context for this language. [MainActivity.java](../app/src/main/java/com/towerleaf/garden/MainActivity.java) offers the language dialog through the top button and menu.
3. Under [res](../app/src/main/res/), the four messages.xml arrays share the same order. The English entries act as keys. Keep related entries aligned when adding messages. Include leading or trailing spaces inside the XML quotes where the message is joined to another value.
4. [plants.tsv](../app/src/main/assets/plants.tsv) associates multilingual aliases with one botanical ID. Never use translated labels as database IDs.
5. [LanguageTest.java](../app/src/test/java/com/towerleaf/garden/LanguageTest.java) checks app language selection, persistence, lookup of built-in crops, data preservation, screen rendering, background notification titles and validation.

On Windows, run the following from the extracted TowerleafAndroid folder.

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

The signed preview has its own package, com.towerleaf.garden.search. It installs alongside previous test versions. Existing records do not transfer to this installation. Use a consistent private signing key and application ID for your own long-term builds.

