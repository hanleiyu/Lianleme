# 练了么 (Lianleme)

A personal Android app for training at home with dumbbells or a flat resistance band and logging swims.
It has a guided 5 minute workout, a library of 26 dumbbell and 18 band exercises, long-term
progress and a resizable home screen widget.
Data is stored on the phone: no account, no network permission, no notifications. Android system backup
is left on so that history can move to a new phone.

- Package: `com.lianleme.app`
- Android 8.0 (API 26) and newer
- Kotlin, Jetpack Compose, Material 3, Room, DataStore, AppWidget (`RemoteViews`)

## Build

Needs JDK 17 or newer and the Android SDK (platform 36). Point `local.properties` or `ANDROID_HOME`
at the SDK, then run:

```bash
./gradlew testDebugUnitTest   # unit, Room, UI flow and widget tests; also records screenshots
./gradlew lintDebug
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Screenshots of every screen and widget size are written to `app/build/outputs/roborazzi/`.

`app/debug.keystore` is committed on purpose. Every machine signs with the same key, so a new APK
installs over the old one and keeps the training history. It is not suitable for a store release.

## Exercise photos

All 44 exercises ship with 600x800 (3:4) photo frames:

```
app/src/main/assets/exercises/manifest.json                frame list per exercise, checked by tests
app/src/main/assets/exercises/<exercise_id>/frame_0.jpg    first position
app/src/main/assets/exercises/<exercise_id>/frame_1.jpg    second position
app/src/main/assets/exercises/<exercise_id>/frame_2.jpg    third position, four exercises only
```

On the detail screen and during a working set, each exercise holds its start and peak frames
for its own tempo. Rest previews keep the original 900 ms beat so the next move is easy to
recognise. Lists show `frame_1`.
`dumbbell_halo`, `dumbbell_thruster`, `standing_twist` and `wood_chopper` have three frames.
The app reads the folders, not the manifest. A dumbbell exercise without frames shows an animated
drawing; a band exercise without frames shows a placeholder card.

Every band exercise has two frames, `frame_0.jpg` and `frame_1.jpg`.

Ids are also stored with training history, so renaming one needs a Room migration.

Dumbbells:

| Group | Ids |
| --- | --- |
| Shoulders and back | `lateral_raise` `shoulder_press` `front_raise` `reverse_fly` `rear_delt_row` `gorilla_row` `dumbbell_shrug` |
| Arms | `dumbbell_curl` `hammer_curl` `reverse_curl` `triceps_extension` `tricep_kickback` |
| Legs and glutes | `goblet_squat` `dumbbell_squat` `sumo_squat` `reverse_lunge` `split_squat` `lateral_lunge` `romanian_deadlift` `single_leg_deadlift` `calf_raise` |
| Core and full body | `side_bend` `wood_chopper` `dumbbell_thruster` `dumbbell_halo` `standing_twist` |

Resistance band:

| Group | Ids |
| --- | --- |
| Shoulders and back | `band_pull_apart` `band_external_rotation` `band_overhead_pulldown` `band_bent_over_row` `band_lateral_raise` `band_upright_row` |
| Arms | `band_bicep_curl` `band_hammer_curl` `band_overhead_triceps` `band_tricep_kickback` |
| Legs and glutes | `band_squat` `band_rdl` `band_good_morning` `band_split_squat` |
| Core and full body | `band_wood_chopper` `band_side_bend` `band_standing_twist` `band_overhead_side_bend` |

## Code layout

Everything is under `app/src/main/java/com/lianleme/app/`.

| Package | Contents |
| --- | --- |
| `domain` | Pure Kotlin rules: catalog, generator, workout engine, adaptive durations, achievements, week summary |
| `data` | Room database, settings store, JSON backup, and `TrainingRepository`, the only writer of training data |
| `workout` | Workout view model, sound cues and vibration |
| `ui` | Compose screens, theme, frame loader and the drawn placeholder figure |
| `widget` | Widget provider, renderer and the swim check-in receiver |

The workout engine is a pure reducer: `WorkoutViewModel` feeds it clock ticks and plays the cues it
returns, so timing is tested without a device.

Room schemas are exported to `app/schemas`. Any entity change needs a version bump and a migration,
otherwise an update cannot open existing training history.

## Behaviour worth knowing

- A workout uses dumbbells or bands, never both. The choice on the home screen is remembered and also applies to the widget's start buttons. Hand-picking an exercise for the other equipment asks whether to start over.
- Workouts with either equipment count toward the weekly goal, the yearly total and the check-in total. The band track counts full band workouts, not single sets.
- Bands have no weight, so a band graduation stays valid when the dumbbell weight changes.
- A generated workout covers different muscle groups. Reshuffling, and the extra round, avoid the exercises just shown or done.
- "Easy" answers in a row raise an exercise's duration. "Just right" and "too hard" both reset the run.
- Finishing a workout asks how it felt. The answer can be changed on that screen only. Skipping leaves durations as they are.
- The dumbbell weight is one setting for all dumbbell exercises. Durations carry over to a new weight, while graduation and the easy run start again for it.
- Graduations are recorded per weight and stay on the achievements screen. Going back to an earlier weight brings back its graduations, and the easy run of any exercise not trained in between.
- The extra 5 minute round extends the same session, so it never counts as a second check-in.
- A single set started from the exercise page adds to sets and history, but not to the weekly goal.
- Single-sided exercises cue a side switch at half time.
- Leaving the app pauses the workout. If Android kills the process, that workout is not saved.
- Swim taps on the widget within three seconds count once. Undo is in the app.
- Weeks follow ISO 8601: they start on Monday, and late December can be week 53.

## Widget

One provider picks its layout from the size the launcher reports: 1x1, 4x1, 2x2, 4x2 or 4x3.
A 1x1 mini widget shows only the two counts. A 2x1 mini widget adds the 力量 and 游泳 labels
inside the same pills. The strength pill starts a 5 minute workout and the swim pill records a swim.
The same mini widget is also offered as `练了么 · 极简` in the widget picker. A 4x1 row stacks the two weekly counts beside the two
action buttons. A narrow 4x2, as on five-column launchers, drops the words beside the count icons.
It uses `RemoteViews` directly so that updates are pushed as soon as training data changes,
without going through a scheduled worker.

The start button opens `lianleme://workout/5`. Older widgets that still open `lianleme://workout/10`
start the same 5 minute preview. Settings can export and restore a JSON backup of every Room table
and preference.

## Credits

Interface icons come from Material Symbols (Apache License 2.0). The dumbbell, band, wings, arm,
shield, star, feel and launcher icons and the exercise drawings were made for this app.
