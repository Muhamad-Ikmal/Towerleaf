# Learn the Plant tab

<img src="Plant.png" width="330" alt="A search for Selada with kangkung saved in My plants"/>

## Searching across languages

Start typing in any supported language, regardless of the current menu language. Tap a suggestion to open one plant or press **Search** to see all exact matches. For example, **sawi** is shared by several vegetables. Compare their scientific names. Try **pokok daun bawang**, **lada-hitam**, **黑胡椒**, **மிளகு** and **black pepper**. The saved-plant picker for pots and towers also recognises parts of aliases.

The [directory](DIRECTORY.md) lists 199 botanical records. The 181 new records support lookup and saving offline. They use blank harvest intervals until you set a duration. A network connection is needed for extra photos and optional AI suggestions. Some photos are unavailable. Check your variety before applying a care plan.

## A five-minute experiment

1. Open **Plant**. Search for **Kangkung** and choose **Add**. Search for **空心菜** or **Ipomoea aquatica**. All three names point to the same saved plant.
2. Open **Show details → Calculate amounts**. For a maths example, enter a 20 L fill line and a current reading of 17.5 L. Leave the other fields empty. **Review** should show 2.5 L. This is a single measurement for the whole tower.
3. Try the other pair of fields. A fictional label rate of 1.2 mL/L times a 12.5 L fresh batch gives 15 mL. Use the real product label for your own mix. Never treat this example as a dose or apply a fresh-batch dose to a top-up.
4. Save the result. Choose **Edit** to update the display name, water, fertiliser and harvest notes. Reopen **Plant** to check persistence. Deleting a card leaves tower crops untouched.
5. Try **letttuce** to see a suggestion. Try **laptop** online. A failed connection produces a different message from an unmatched name. Try **pokok mangga** and then **Mangifera indica** offline.

## Follow a search through the Java code

Open [the Java package](../app/src/main/java/com/towerleaf/garden/). The files below are in that folder.

| Step | Start here | What to watch |
| --- | --- | --- |
| 1 | MainActivity.render | The fourth navigation item has index 3. The minute timer skips this page to preserve the text field. |
| 2 | PlantScreen.lookup | Exact offline match, saved identity, then online lookup. A request counter discards stale responses. |
| 3 | PlantIndex.match | NameSearch keeps a set of plant IDs per normalised name. Exact matches come first. Prefixes, partial names and small spelling changes appear as suggestions that require a tap. |
| 4 | PlantIndex.parse | iNaturalist provides active plant taxa. An exact normalised scientific name, preferred name, valid alias or matched term and an allowed rank are required. A substring is insufficient. |
| 5 | PlantPhotos.add | Bundled images work offline. Online images come from iNaturalist when a licensed photo is available. Cached images may be cleared by Android. A leaf stands in for missing images. |
| 6 | PlantScreen.details and Plant | The card shows harvest timing and any EC reference. The calculator uses the reservoir and label inputs. |
| 7 | PlantLibrary | One SQLite row per taxon. Editing a display name preserves the botanical identity. The library is shared across the demo and personal garden in this installation. |
| 8 | CareAI | Optional service for a single new species match without built-in care. The app keeps a manual fallback and labels generated estimates. |

The 18 starter profiles use editorial reference data. Spelling predictions never invent plant identities. Local names can refer to several crops, so check the botanical name before saving. Search coverage depends on the included aliases and the names indexed by iNaturalist. Search does not translate every word. The app does not identify a species from a camera photo.

## Your first code change

To expand the multilingual names, open [names.tsv](../app/src/main/assets/names.tsv). Its ten tab-separated fields hold the iNaturalist ID, accepted scientific name, English label, Malay label, Chinese label, Tamil label, extra aliases separated by vertical bars, optional photo URL, credit and licence. Add a local spelling to field seven and run [SearchTest](../app/src/test/java/com/towerleaf/garden/SearchTest.java). Every nonempty alias must return its record. The app keys saved plants by ID.

Find the lettuce row of [plants.tsv](../app/src/main/assets/plants.tsv). Append a new local nickname to the third field with a vertical bar. Keep the thirteen tab-separated fields intact. Add a test in [PlantTest.java](../app/src/test/java/com/towerleaf/garden/PlantTest.java) that compares the ID of your nickname with the ID returned for Lactuca sativa. Rebuild and try the new name offline.

Each row contains the common name, botanical name, aliases, harvest note, reference EC range or dash, harvest source label, taxon ID, photo URL, credit, licence, minimum days, maximum days and starting stage. Stage 0 means planting, 1 means sowing and 2 means transplanting. A zero range leaves the reminder unset. Each bundled file is named after the taxon ID. See [photo credits](PHOTOS.md).

## Care references

EC is electrical conductivity in mS/cm. The ranges are reference values for a nutrient solution. They cannot tell you how many millilitres of a particular concentrate to use. Harvest entries include garden estimates as well as hydroponic examples. Check the variety, planting stage and growing conditions.

- [Oklahoma State University](https://extension.okstate.edu/fact-sheets/electrical-conductivity-and-ph-guide-for-hydroponics) for EC references
- [Purdue](https://www.purdue.edu/hla/sites/cea/wp-content/uploads/sites/15/2024/05/Hydroponic-lettuce-production.pdf) for lettuce
- [University of Florida](https://gardeningsolutions.ifas.ufl.edu/design/outdoor-living/tabletop-hydroponics/) for an herb timing estimate
- [Malaysia Department of Agriculture](https://www.doa.gov.my/doa/modules_resources/bookshelf/pt_sayur_kangkung_2001/pt_kangkung_2001.pdf) for kangkung
- [Sarawak Department of Agriculture](https://doa.sarawak.gov.my/web/attachment/show/?docid=b0tYV0ZSdllnRFdZK3VlZDVzV1ZJZz09OjrPCPl5lfOczWl4IMOeM9o4) for bayam
- [Rutgers](https://njaes.rutgers.edu/pubs/download.php?strPubID=FS1113) for pak choi
- [Virginia Tech](https://www.pubs.ext.vt.edu/content/pubs_ext_vt_edu/en/SPES/spes-466/spes-466.html) for spinach and parsley
- [Oregon State](https://extension.oregonstate.edu/sites/extd8/files/documents/em9032.pdf) for tomatoes, peppers, beans, radishes and eggplant
- [Cornell Cooperative Extension](https://dlc.cce.cornell.edu/pluginfile.php/376607/mod_resource/content/1/Beginning%20a%20Vegetable%20Garden%20-%20CCE%20Orange%20County.pdf) for cucumber, celery and peas
- [Oklahoma State](https://extension.okstate.edu/fact-sheets/fall-gardening) for coriander
- [University of Maryland](https://www.extension.umd.edu/resource/growing-okra-home-garden) for okra
- [Utah State](https://extension.usu.edu/yardandgarden/research/Mint-in-the-garden) for mint

## Online services

Suggestions are generated locally. Submitting an unknown search sends the query and app language, sometimes followed by a shorter form of the query, to the [iNaturalist API](https://api.inaturalist.org/v1/docs/). Photos load from its image hosts. The [optional AI setup](../care-worker/README.md) sends a verified scientific name and ID to your personal endpoint. The app does not send your garden records or saved care notes to either service.

