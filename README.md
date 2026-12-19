# Axes of Evil

A libGDX desktop axe-throwing league game. Aim matters less than where you stand. The axe turns about once every 11 feet, so your distance from the board decides whether the blade or the handle gets there first. From 12 feet with a normal axe it arrives after one and a quarter turns, blade first. The bar's axe is not normal, and finding out how it turns is the game.

## How a night works

- Three matches of ten throws, each against a tougher regular.
- Before each match you pick a beer or a water.
- You throw, then your rival throws at the next board using the same physics.
- A tie goes to sudden death: killshots only, and from the third round the closest axe wins.
- The night ends with the League Night Card. The last 20 are kept under Past night cards.
- The first time you play, a How it works page shows real throws from 10, 12 and 14 ft. It's on the title screen after that.

## The throw

1. Walk to your distance (W/S). The yellow line is 12 ft.
2. Aim with the mouse.
3. Hold the button and your arm swings. Let go to release. Early lands high, late lands low.
4. Watch it turn in slow motion from the side.

The yellow marker on the swing arc shows where to let go for the height you're aiming at. It assumes a normal axe, so it gets less right as tonight's axe gets stranger and your arm gets tired. The white tick shows where the axe really left your hand last time.

| What touches the wood first | Result |
|---|---|
| Blade, tilted between 20.7° back and 32° forward | Sticks |
| End of the handle (not enough turn) | Bounces. Step back |
| Tip of the blade past 32° (too much turn) | Skids off. Step up |
| Back of the head | Bounces |

None of those results are scripted. `Axe.java` has the outline of the axe, and whichever point reaches the board first decides it.

## Practice lane

Same axe and physics, but there's no rival, you don't get tired, and nothing goes in your log. After each throw it tells you about how far to move. Press R for a different axe. You can also drink, to see what beer does to your hands.

## Scoring

| Hit | Points |
|---|---|
| Bullseye | 6 |
| Rings | 4 / 3 / 2 / 1 |
| Killshot (blue dots), called | 8 |
| Called killshot that misses | 0, even if it sticks in a ring |
| Bounce | 0, and you earn one extra killshot call (not on throw ten) |

You get two killshot calls a match. The call limit, the extra call, the zero for a miss, sudden death, the 60 inch bullseye and the 72 inch killshot height come from the World Axe Throwing League rules. Differences from WATL:

- The rings are the classic 6/4/3/2/1 board. WATL's current board also has a 5 ring, outer bullseyes and a 7-point outer killshot.
- Ring sizes and the sideways position of the killshots are my numbers.
- WATL makes everyone throw from 12 ft. Here you can stand anywhere from 6 to 24 ft.
- You don't switch boards after throw five.

## What works against you

| Thing | Effect |
|---|---|
| Tired arm | Grows every throw. Releases drift up to 5° late and get shakier. |
| Beer | Takes tiredness down to 35% of what it was. Adds 0.45° of random release error and more aim sway, per beer. |
| Water | Takes tiredness down to 85%. Sobers you up by one beer. |
| House axe | Turns up to 10% faster or slower than normal. New one every night. |

## Grips

| Grip | Turns a second | One turn every | Right distance (1¼ turns) | Second spot (2¼ turns) |
|---|---|---|---|---|
| One hand | 2.38 | 11.3 ft | 12.0 ft | 20.6 ft |
| Two hands | 2.28 | 12.8 ft | 13.5 ft | 23.6 ft |

Two hands is steadier and tires you more slowly, but you throw from farther back.

## Phase map and dead zones

`gradlew core:sweep` flies an axe from every distance at every release angle and writes `phase-map.png` and `phase-map.csv`. Press M in the game for the same map. Distances where no release timing can stick and score:

| Grip | Dead zones |
|---|---|
| One hand | 6.0 to 11.1 ft, 13.2 to 19.5 ft, 22.0 to 22.7 ft |
| Two hands | 6.0 to 12.6 ft, 14.8 to 22.4 ft |

Throwing harder doesn't help. Your arm is a lever, so a faster throw also spins faster and the two cancel. From 90% to 130% effort the spin goes from 2.15 to 3.10 turns a second, and the axe still arrives between 1.24 and 1.26 turns.

## When to call the killshot

`Policy.java` takes where your last 200 throws landed compared to where you aimed, and drops that same scatter on the bullseye and on a killshot. Then it works backwards from the last throw to find which choice wins the match more often at every score. It needs 20 logged throws before it says anything. During a match it tells you how often you'd land one, how often you need to, and what calling it does to your chance of winning.

## Controls

| Action | Mouse and keyboard | Gamepad (Xbox names) |
|---|---|---|
| Aim | Mouse | Left stick |
| Swing and release | Hold and let go of left mouse or Space | Hold and let go of A or RB |
| Step closer / back | W / S or arrows (Shift for small steps) | D-pad or right stick |
| Change grip | G or right mouse | X |
| Call or cancel a killshot | C | Y |
| New axe (practice only) | R | Select |
| Beer, water (practice only) | B, N | |
| Skip ahead | Enter or click | A |
| Phase map | M | Select, or the pause menu |
| Pause | Esc | Start |
| Fullscreen | F11 | |
| Menus | Mouse, or arrows / WASD, Enter, Esc, Q / E for tabs | D-pad or stick, A, B, LB / RB |

Every letter key except the menu ones can be changed in Settings, Controls. Gamepad buttons are fixed. Key hints switch to pad buttons when you touch the pad.

## UI

Palette #87 Bourbon, Anton for titles and Poppins for everything else, list beside a live scene. The focused item has an axe stuck in it. The approved mockups are in `mockups/`.

Settings cover the release marker, killshot advice, side camera, slow motion, aim sway, reduce motion, gamepad vibration, fullscreen, VSync, screen shake, four volume sliders, mute when away, and keys. Leaving a league night mid-match counts as a loss, and your throws still go in the log.

## Running it

- **Windows:** double-click `Play Axes of Evil.bat`. It checks for changes and rebuilds before every launch, so pulling new code is enough. If a build fails it plays the last one that worked. Needs Java 17 or newer (Android Studio's works).
- **Terminal:** `gradlew lwjgl3:run`
- **One jar:** `gradlew lwjgl3:dist` makes `lwjgl3/build/libs/AxesOfEvil.jar`
- **Flags:** `--solo`, `--autoplay`, `--card`, `--open practice|pause|leave|quit|map|settings|video|audio|controls|how|nights`, `--clean` (no HUD), `--shot file.png seconds`, `--size 1920x1080`

## Files (core)

| File | What it does |
|---|---|
| `Axe.java` | One axe in flight: spin, gravity, first contact. Also the target and its scoring. |
| `League.java` | The night: matches, stance, swing, tiredness, beer, rivals, sudden death. No libGDX, 240 Hz tick. |
| `Policy.java` | The killshot solver. |
| `Card.java` | Works out the distance your throws belong at. |
| `Night.java` | A finished night, in the form that gets saved. |
| `Sweep.java` | The phase map, for the command line and the M screen. |
| `Bot.java`, `Sim.java` | Plays nights with no window and prints the table below. |
| `AxesOfEvil.java` | Which screen is up, cameras, the lane, and what each event looks and sounds like. |
| `Menus.java` | Every menu, the HUD, the night card and the phase map screen. |
| `Ui.java`, `Theme.java` | Buttons, sliders, focus and drawing helpers. Colours and type sizes. |
| `Pad.java` | Reads the gamepad. |
| `Art.java` | Every model, built in code. |
| `Sfx.java`, `Save.java` | Sound and music. Settings, keys, record, last 200 throws, last 20 nights. |

`League` never draws or plays sound. It adds an `Event` to a list, and `AxesOfEvil.handle()` turns each one into sound, text, wood chips and camera shake.

Sounds and music come from `tools/make_sfx.py` (numpy and scipy). Replace any wav with one of the same name.

## Tuning

Feel numbers are at the top of `League.java` (swing speed, tiredness, beer, sway, walking) and `Axe.java` (throw speed, lever length, how far over the blade still bites). Changing a lever length moves the right place to stand for that grip.

## Last balance run (300 nights each)

| Bot | Points a match | Stuck | Bulls | Matches won |
|---|---|---|---|---|
| Good, adjusts stance, water | 50.7 | 99% | 59% | 86% |
| Good, never leaves the 12 ft line | 35.8 | 70% | 42% | 59% |
| Good, three beers | 44.8 | 99% | 35% | 67% |
| Good, one beer before match 3 | 50.3 | 99% | 57% | 84% |
| Good, calls every killshot | 46.6 | 99% | 46% | 75% |
| Good, calls when the solver says to | 50.6 | 99% | 59% | 87% |
| Average, adjusts stance | 45.1 | 99% | 42% | 72% |
| Average, calls every killshot | 40.1 | 99% | 33% | 53% |
| First-timer, stays on the line | 26.8 | 70% | 20% | 30% |

Standing in the wrong place costs a good thrower 15 points a match. For these bots the solver almost always says not to call, and it wins about as often as never calling.

## Not in this version

Online play. Gamepad support has only been tested with a simulated controller.
