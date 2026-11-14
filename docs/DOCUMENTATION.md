# ASTRANUM - Project Documentation

## 1. Overview
ASTRANUM is a side-scrolling space game written in Java Swing. The window is one `JPanel` (`ASTRANUM`) driven
by a 16 ms `javax.swing.Timer`. A `State` enum (INTRO, AUTH, MENU, PLAYING, ...) decides what is updated and
painted each frame.

## 2. Game flow
```
INTRO -> AUTH (login / register / guest) -> MENU -> MODE_SELECT -> LEVEL_INTRO -> PLAYING
                                              |                                    |-> REVIVE (math)
                                              |-> PROFILE (colours)                |-> LEVEL_COMPLETE -> next level
                                              |-> ACCOUNT -> ACCOUNT_FORM          |-> GAME_OVER / VICTORY
                                              |-> LOG OUT -> AUTH
```
If no one is logged in, `goMenu()` redirects to the login screen, so the game cannot be played anonymously
by accident.

## 3. Class design
```
Account (abstract)              SpaceObject (abstract)
 |- PlayerAccount                |- Hazards:      Asteroid, Comet, SolarFlare
 '- GuestAccount                 '- Collectibles: Star, Crystal, PowerUp

AccountManager --uses--> PlayerAccount, GuestAccount, PasswordUtil, AccountException
ASTRANUM       --uses--> AccountManager, Account, SpaceObject
```

### Account family
| Member | Purpose |
|---|---|
| `Account` (abstract) | private fields (username, display name, colours, best score, unlocked level, games, stars, dates), validated setters, abstract `getRole()`, `canSaveProgress()`, `getRankTitle()` |
| `PlayerAccount` | adds salt + password hash, `verifyPassword()`, `changePassword()`; saved to disk; rank from unlocked level |
| `GuestAccount` | no password; `canSaveProgress()` is `false` so `AccountManager.save()` skips it |

### SpaceObject family
Common abstract methods: `bounds()`, `draw(Graphics2D)`, `isHazard()`, `centerX()`, `offscreenX()`; optional
override `speedBonus()` (comets +3, flares +1). The game builds one `List<SpaceObject>` per frame, calls
`update(scroll)` on each, removes `isOffscreen()` ones, sorts by `centerX()` and calls `draw()` - one loop, six
different behaviours.

## 4. Account management (CRUD)
| Operation | Method | Rules |
|---|---|---|
| Create | `register()` | username 3-16 chars (letters, digits, `_`), unique ignoring case; password 4+ chars; confirm must match |
| Read | `getCurrent()`, account screen | shows username, type, dates, score, levels, games, stars |
| Update | `updateDisplayName()`, `changePassword()`, `save()` | password change needs the current password |
| Delete | `deleteCurrent()` | needs password; removes record from file immediately |
| Login | `login()` | same message for unknown user and wrong password |
| Logout | `logout()` | saves, clears session, returns to login screen |
| Guest | `loginGuest()` | nothing written to disk |

### Storage
File: `<user home>/.astranum/accounts.dat`, one account per line, fields separated by `|` (text fields
URL-encoded). The file is written to a temporary file and then moved over the old one, so a crash during a save
cannot corrupt existing accounts. Passwords: `SHA-256(salt + password)` repeated 5000 times, random 16-byte salt.

### How progress is saved
`ASTRANUM.syncAccount()` copies score, unlocked level, colours, name and star count into the `Account` and calls
`AccountManager.save()`. It runs when a level is completed, on game over, when leaving to the menu, when
colours change and on exit.

## 5. Testing
`test/AccountManagerTest.java` (32 checks) covers every CRUD path, validation errors, persistence after
"restart" (new `AccountManager` on the same file), password hashing, and guest behaviour. Run with `./test.sh`.

Manual test checklist:
1. Start game -> login screen appears.
2. Register with a mismatched confirm password -> error shown; fix it -> menu opens.
3. Play and finish a level, log out, log back in -> score and unlocked level are still there.
4. Close and reopen the game -> log in still works.
5. MY ACCOUNT -> change name, change password, log out, log in with the new password.
6. MY ACCOUNT -> delete with wrong password (refused), then correct password -> back at login; login now fails.
7. Play as guest -> account buttons are disabled, nothing saved.

## 6. Known limitations / ideas
- Player 2 (co-op/versus) is a local profile (name and colours stored with Java Preferences), not an account.
- `ASTRANUM.java` still holds the game loop, screens and sound engine in one file; they could be split further.
- Possible additions: leaderboard across accounts, more power-ups, gamepad support.
