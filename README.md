# ASTRANUM – Space Adventure

A 2D space shooter-adventure built in Java Swing. Fly through eight planets, collect stars and crystals, defeat guardians and planetary bosses, recover the memory fragments of a lost astronaut, and customize your pilot and ship.

---

## Table of Contents

- [Features](#features)
- [Requirements](#requirements)
- [Installation and Running](#installation-and-running)
- [Controls](#controls)
- [Game Modes](#game-modes)
- [Planets and Progression](#planets-and-progression)
- [Bosses](#bosses)
- [Scoring, Coins and Stars](#scoring-coins-and-stars)
- [Math Revive](#math-revive)
- [Power-Ups](#power-ups)
- [Story Collection](#story-collection)
- [Accounts and Saves](#accounts-and-saves)
- [Pilot Customization](#pilot-customization)
- [Spaceship Garage](#spaceship-garage)
- [Project Structure](#project-structure)
- [Troubleshooting](#troubleshooting)
- [Credits](#credits)

---

## Features

- **Eight planets**, from Mercury to Neptune, each with its own sky, mission goal, guardian and planetary boss.
- **Three play modes**: Solo, Co-op (shared mission) and Versus (best-of-3 pilot duel).
- **Story mode** with NOVA, your ship's AI companion, and eight memory fragments to recover.
- **Spaceship garage** with ten ships to buy, equip and upgrade with coins.
- **Pilot customization**: avatar, suit, helmet, visor, rocket skin, engine flame, trail and glow.
- **Accounts** with local save files, plus guest play that keeps nothing on disk.
- **Math Revive** challenges that give you a second chance when you lose all your hearts.

---

## Requirements

- Java 17 or newer (JDK for building, JRE for running)
- A desktop with a display and keyboard (mouse optional, but supported on every menu)
- Roughly 1280 × 720 pixels of free screen space; the window is fixed at 1100 × 650 for the game canvas and is centred on launch

---

## Installation and Running

1. Clone or download the project.
2. Compile everything in the `src` folder, keeping the package folders (for example `astranum/story`) intact.
3. Run the main class:

   ```bash
   javac -d out $(find src -name "*.java")
   java -cp out ASTRANUM
   ```

   On Windows PowerShell, replace the `find` part with `Get-ChildItem src -Recurse -Filter *.java | ForEach-Object FullName`.

4. The game opens on an intro sequence. Press any key or click to skip it.

The spaceship garage can also be previewed on its own:

```bash
java -cp out SpaceshipGarage
```

---

## Controls

### Menus

| Action | Keys / Mouse |
|---|---|
| Move selection | Arrow keys or W / S (menus), or mouse hover |
| Confirm | Enter, Space, or click |
| Back | Escape, or the BACK button |
| Toggle sound | M |

### Solo

| Action | Key |
|---|---|
| Fly up | W or Up arrow |
| Fly down | S or Down arrow |
| Fire (at guardians and bosses) | Hold Space |
| Pause / resume | P or Escape |
| Answer a Math Revive question | 1, 2, 3 or 4, or click |

### Co-op

| Action | Player 1 | Player 2 |
|---|---|---|
| Fly up / down | W / S | Up / Down arrow |
| Fire | Space | Enter |

### Versus

| Action | Player 1 | Player 2 |
|---|---|---|
| Fly up / down | W / S | Up / Down arrow |
| Fly left / right | A / D | Left / Right arrow |
| Fire | Space | Enter |

---

## Game Modes

### Solo

Fly through the eight planets one at a time. Each planet starts with a short briefing from NOVA. The ship flies in, and you collect stars and crystals to fill the mission bar. A checkpoint guardian appears at halfway, and the planetary boss appears when the bar is full. Beat the boss to unlock the next planet.

### Co-op

Two pilots share one mission bar and one world. Either pilot can collect stars and crystals, and both pilots must survive. If one pilot is eliminated, the other can still finish the planet. Player 2 uses the local partner profile, which you can rename and customize in **Customize**.

### Versus

A best-of-three duel on three randomly chosen planets. Each pilot has 100 health per round. Lasers deal 5 damage, and asteroids or comets deal 10. First to two round wins takes the match. Versus has no bosses, no math revive and no story. It uses its own goals and spawn rates, so it is not affected by the Solo and Co-op difficulty tables.

---

## Planets and Progression

Solo and Co-op use the same eight planets, with a gradual rise in difficulty. Mercury is the gentlest, and Neptune is the final test.

| # | Planet | Mission goal | New element |
|---|---|---|---|
| 1 | Mercury | 12 | Basic asteroid waves, two-shot guardian volleys |
| 2 | Venus | 18 | Denser waves, faster scroll |
| 3 | Earth | 24 | Comets, solar flares, guardian fan spread |
| 4 | Mars | 32 | Second asteroid in some waves |
| 5 | Jupiter | 42 | Planetary boss charge rush |
| 6 | Saturn | 54 | Faster guardian sway, five-shot boss volleys |
| 7 | Uranus | 70 | Planetary boss laser beam |
| 8 | Neptune | 90 | Full pattern set, fastest waves |

Planets unlock in order. Clearing a planet unlocks the next one and gives you its memory fragment. Your best score and unlocked level are saved to your account.

---

## Bosses

Each planet has two fights:

- **Checkpoint guardian**, which appears at half of the mission bar. Defeating it gives a bonus, a heart and a star shower.
- **Planetary boss**, which appears when the bar is full. Defeating it completes the planet.

Bosses get stronger with each planet, with more health, faster attacks and new patterns. While a boss is on screen, the top strip shows its name and health bar, and a short hint shows the fire controls.

---

## Scoring, Coins and Stars

| Pickup | Points | Coins | Progress |
|---|---|---|---|
| Star | +50 | +250 | +1 |
| Crystal | +150 | +1,000 | +3 |
| Destroying a rock with a laser | +25 | – | – |
| Planet cleared | +500 × planet number | +1,000 × planet number | – |

- **Stars** are also counted on your account and shown in the garage and on the account page.
- **Coins** are spent in the garage on ships, upgrades and repair kits.
- **Best score** is saved per account. Guests can play, but their progress is not written to disk.

---

## Math Revive

When you lose all three hearts in Solo or Co-op, a math question appears for five seconds. A correct answer revives you with one heart and a score bonus. A wrong answer or a timeout ends that pilot's run. Questions get harder as you revive more often and as you reach later planets.

Versus does not use Math Revive. Losing all three hearts eliminates the pilot.

---

## Power-Ups

| Power-up | Effect |
|---|---|
| Shield | Blocks one hit |
| Magnet | Pulls nearby stars toward your ship |
| Speed | Smashes rocks on contact and passes hazards |
| 2X | Doubles points for a while |
| +1 Heart | Restores one lost heart (up to three) |

In Versus, the power-ups are Shield, Speed, Double Laser and Star Bonus (+300 points).

---

## Story Collection

The Lost Astronaut's memories are told through NOVA. Each planet you clear gives you one memory fragment, which you can review from **Solo Mode > Story Collection**. Recovering all eight reveals the final truth.

The story is available in Solo and Co-op. Versus has no story.

---

## Accounts and Saves

The main menu asks you to sign in, register, or continue as a guest.

- **Registered pilots** have a username, a password and a display name. Progress is saved to disk after every planet and whenever you change your profile.
- **Guests** can play right away. Changes apply during the session, but nothing is saved.
- **MY ACCOUNT** shows your stats, lets you change your display name or password, choose your avatar, frame, title and theme colour, and log out or delete your account.

Your display name appears on the main menu card and in the garage. In Solo, your display name is also shown in the HUD. In Co-op and Versus, the name you set in **Customize** is shown.

### Save locations

| Data | Location |
|---|---|
| Accounts and progress | Managed by the account manager in the user's home folder |
| Garage (ships, upgrades, repair kits) | `~/.astranum/garage_<username>.properties` |
| Pilot looks and names | Java Preferences for `astranum` |

Deleting an account removes its account data. Delete the matching garage file manually if you want to remove its ships as well.

---

## Pilot Customization

Open **Co-op & Versus > Customize Profile**, or use the Customize screen from the Solo menus.

- **Identity**: pilot name and avatar.
- **Suit**: suit colour, pattern, style and accent.
- **Helmet**: helmet style and colour, and visor colour.
- **Gear**: backpack, antenna and badge.
- **Rocket**: choose a custom rocket or a garage ship, then its body colour, skin and cockpit glow. In Co-op and Versus, each pilot can fly any ship they own.
- **Effects**: engine flame, trail colour and particles, and rocket glow.

Locked options show a padlock. Unlock them by collecting stars, reaching planets, defeating guardians or reaching a rank. All customization is cosmetic only and never changes speed, hitboxes or damage.

---

## Spaceship Garage

Open **Solo Mode > Spaceship Garage**.

- Ten ships are available, from the free Astro Falcon to the legendary Phoenix.
- Buy a ship with coins, equip it, and upgrade its speed, shield, acceleration and durability (up to five levels each).
- Buy repair kits (up to three). One kit restores a lost heart at the start of your next planet.
- Your equipped ship flies in Solo. In Co-op and Versus, each pilot flies their own chosen ship with that ship's handling.

---

## Project Structure

```
src/
├── ASTRANUM.java            Main window, game loop, modes, input and state
├── AccountScreen.java       MY ACCOUNT screen
├── AccountManager.java      Account storage and sign-in
├── Account.java             Base account class (display name, stats, looks)
├── PlayerAccount.java       Registered pilot with password
├── GuestAccount.java        Guest session account
├── PasswordUtil.java        Password hashing
├── AuthScreenRenderer.java  Login and register screen
├── MainMenuRenderer.java    Main menu background, title, buttons and pilot card
├── CustomizeScreen.java     Customize Your Astronaut screen
├── PlayerLook.java          Cosmetic look for each pilot
├── PilotArt.java            Avatars, frames, titles and themes
├── SpaceshipGarage.java     Garage screen, ship catalog and save logic
├── ShipTuning.java          Ship handling values from garage stats
├── HudRenderer.java         In-game HUD and ship markers
├── SoundFX.java             Sound effects and music
├── AudioSettingsScreen.java Audio settings screen
├── FullScreenManager.java   Full-screen toggle
├── CosmosArt.java           Planet skies and background art
├── BossArt.java             Guardian and boss drawing
├── IntroArt.java            Opening intro sequence
├── FinalRevelation.java     Ending script
├── NovaDialogue.java       NOVA's lines for each memory and briefing
├── SpaceObject.java         Base class for asteroids, stars and pickups
├── ASTRANUM.java            (see above)
└── astranum/story/
    ├── DialogueBox.java         Story dialogue panel
    ├── LevelCompleteScreen.java Planet results screen
    ├── NovaHologram.java        NOVA portrait
    ├── NovaPortrait.java        Shared holographic NOVA drawing
    ├── StoryArt.java            Planet artwork for the hub
    ├── StoryCollectionPanel.java Story Collection screen
    ├── StoryPlanet.java         The eight memory fragments
    ├── StoryProgress.java       Fragment storage bound to the account
    └── VoiceService.java        Voice and speech service
```

Some files are helpers that only draw or hold data, and they have no separate run path. Start the game from `ASTRANUM`.

---

## Troubleshooting

- **The window is too small or too large.** Keep the game at its fixed size. The window resizes around the game canvas when the menu bars show or hide.
- **A ship or menu label overlaps.** Check the spacing constants in `CustomizeScreen.layout()` or the card sizes in `SpaceshipGarage`.
- **Garage ships are missing after an update.** Make sure `PlayerLook.LIMIT` and `PlayerLook.SHIP_NAMES` match the number of ships in `SpaceshipGarage.CATALOG`.
- **Sound does not play.** Press M to toggle sound, then check the SOUND button in the bottom bar.
- **A save looks wrong.** Garage saves live in `~/.astranum/`. Deleting the matching `garage_<username>.properties` resets that pilot's garage.

---

## Credits

Game design, programming and art by the ASTRANUM team. Planet, boss and ship artwork is drawn procedurally in code, so no external image assets are required.

---

## License

Add your license here, for example MIT, or "All rights reserved" for a private project.