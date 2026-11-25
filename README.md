# ASTRANUM - Space Math Adventure

A Java Swing arcade game. Fly an astronaut through the solar system, dodge asteroids, comets and solar
flares, collect stars to open the portal on each of the **8 planets**, and - when you run out of hearts -
**solve a quick math question to revive**. Play solo, co-op or split-screen versus.

Built for the Java OOP course project: playable game + OOP concepts + user account CRUD + GitHub documentation.

## Features
- 8 levels (Mercury to Neptune), each with its own sky, goal and difficulty
- Lost Astronaut Story Collection with 8 memory puzzle pieces and an interactive astronaut companion
- 3 modes: **Solo**, **Co-op** (2 players, shared goal) and **Versus** (split-screen race)
- Alien checkpoint encounters and a larger alien planet boss in Solo and Co-op; fire with `Space`
- Math revive system: answer within 5 seconds to come back; difficulty tiers grow with every revive
- Power-ups: Shield, Magnet, Speed, Double score, Extra life
- Procedurally generated music and sound effects (no audio files)
- Optional borderless full-screen mode (`F11` or `Alt+Enter`), keeping the original game canvas size
- **User accounts** (create, view, edit, delete, log in, log out) saved to a file
- Per-account progress: best score, unlocked levels, games played, stars collected, suit/visor colours, rank
- Guest mode (plays without saving)

## Requirements
- **JDK 11 or newer** (tested on JDK 21). No other libraries.

## Install and run
```bash
git clone <your-repo-url>
cd astranum

# Linux / macOS
./build.sh
java -jar astranum.jar

# Windows
build.bat
java -jar astranum.jar
```
No build tool? Just run: `javac -d out src/*.java && java -cp out ASTRANUM`

## Run the tests
```bash
./test.sh
```
Runs checks on registration, login, update, delete, persistence, guest rules, menus and boss gameplay.

## How to play
| Action | Keys |
|---|---|
| Move (Player 1) | `W` / `S` (arrow keys also work in Solo) |
| Move (Player 2, co-op/versus) | `Up` / `Down` arrows |
| Fire at alien bosses (Player 1) | Hold `Space` |
| Fire at alien bosses (Player 2, co-op) | Hold `Enter` |
| Pause | `P` or `Esc` |
| Toggle full screen | `F11` or `Alt` + `Enter` |
| Sound on/off | `M` |
| Answer revive question | `1` - `4` or click |
| Menus | Arrow keys + `Enter`, or mouse |

Collect enough stars to reach the checkpoint and planet goals. Defeat each alien with ship lasers to advance; dodge hazards and alien energy bolts.

## User accounts
On start you see the login screen: **Log in**, **Register**, or **Play as guest**. Use **SHOW** beside a password to reveal it temporarily. The registration screen's **SUGGEST USERNAME** control fills in an available pilot name.

| CRUD | Where in the game |
|---|---|
| Create | Login screen -> REGISTER tab |
| Read | Main menu -> MY ACCOUNT |
| Update | MY ACCOUNT -> EDIT DISPLAY NAME / CHANGE PASSWORD (colours via CUSTOMIZE PROFILE) |
| Delete | MY ACCOUNT -> DELETE ACCOUNT (password required) |
| Login / Logout | Login screen / Main menu -> LOG OUT |

Accounts are stored in `~/.astranum/accounts.dat` (your home folder), so they are still there after the game
is closed and reopened. Passwords are salted and hashed (SHA-256), never saved as plain text.

## Project structure
```
src/
  ASTRANUM.java        game loop, screens, input, rendering, sound
  SpaceObject.java     abstract parent of everything that flies through a level
  Account.java         abstract parent of all accounts
  PlayerAccount.java   registered player (password, saved)
  GuestAccount.java    temporary player (not saved)
  AccountManager.java  create / read / update / delete / login / logout + file storage
  PasswordUtil.java    salted password hashing
  AccountException.java
test/AccountManagerTest.java
docs/DOCUMENTATION.md  design notes and OOP mapping
```

## OOP concepts (short version)
| Concept | Example |
|---|---|
| Classes and objects | `Asteroid`, `Star`, `PlayerAccount`, `AccountManager` ... |
| Constructors | `PlayerAccount(username, displayName, salt, hash)` calls `super(...)` |
| Encapsulation | `Account` fields are `private`; changes go through validated setters (`submitScore` only raises the score) |
| Inheritance | `PlayerAccount`, `GuestAccount` extend `Account`; `Asteroid`, `Comet`, `SolarFlare`, `Star`, `Crystal`, `PowerUp` extend `SpaceObject` |
| Polymorphism | the game updates and draws every object through `SpaceObject`; `canSaveProgress()` differs for player and guest |
| Methods and object interaction | `ASTRANUM` <-> `AccountManager` <-> `Account`, collision checks between player and objects |

Full details in [docs/DOCUMENTATION.md](docs/DOCUMENTATION.md).

## Team
Add your names and roles here.
