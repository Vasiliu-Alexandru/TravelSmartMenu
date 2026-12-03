# Offline data and menu tests

## Rebuild the bundled dish database

Everything the app knows ships in `app/src/main/assets/` (`dishes.db`, `provinces.json`, `t2s.txt`).
It is generated from:

| File | What it is |
|---|---|
| `data/curated_dishes.json` | Hand-written dish guides with regional variations (**needs human review**) |
| `data/name_parts.txt` | Dictionary of name parts (methods, ingredients, cuts, flavours...) used to explain any dish name |
| `data/regions.tsv` | The 34 provinces / regions and their cuisines |
| `3102.xlsx` (not in the repo) | Official Beijing menu translation list, 3,102 names |

```powershell
tools/.venv/Scripts/python.exe tools/build_dishes_db.py --xlsx "C:/_Data/my_files/UNIVERSITY/An4/3102.xlsx"
```

The script reads Room's exported schema (`app/schemas`), so the database always matches the entities.
It refuses to write anything if `name_parts.txt` has a bad line (unknown flavour / allergen code, duplicate term).

## Test on real menu photos

1. Put photos in `tools/downloads/menus/` (git-ignored; test-only, never shipped).
2. Push them and run the on-device recogniser:

   ```powershell
   adb push tools/downloads/menus/. /sdcard/Android/data/com.example.travelsmartmenu/files/menus/
   ./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.travelsmartmenu.MenuPhotoOcrTest"
   adb pull /sdcard/Android/data/com.example.travelsmartmenu/files/menus/ocr/. tools/downloads/ocr/
   ```

3. Copy the `.tsv` box dumps you want to keep into `app/src/test/resources/menus/` and add the photo's source and licence to `SOURCES.tsv`.
4. `./gradlew :app:testDebugUnitTest` runs `MenuRegressionTest` on the JVM in seconds and writes a line-by-line report to
   `app/build/reports/menus.txt`.

The 15 fixtures are real menus photographed in Sichuan, Guangdong, Beijing, Shenzhen, Liaoning, on a high-speed train and in Hong Kong
(Wikimedia Commons, CC0 / CC BY-SA).

## Emulator GPS

`adb emu geo fix` did not move this AVD's location. A test provider works through the same `LocationManager` path the app uses:

```powershell
adb shell appops set com.android.shell android:mock_location allow
adb shell cmd location providers add-test-provider gps
adb shell cmd location providers set-test-provider-enabled gps true
adb shell cmd location providers set-test-provider-location gps --location 30.5728,104.0665 --accuracy 8
```
