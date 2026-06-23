# SleepPlus

**Join the SQWARE Discord: [discord.sqware.gg](https://discord.sqware.gg).**

SleepPlus is a Paper plugin for percentage-based sleeping and night-skip quality-of-life behavior. It lets a configurable percentage of eligible players skip the night, clears weather, respects AFK/sleep-ignored players from other plugins, and gives players clear progress feedback.

Use it when you want multiplayer sleep rules that are easier to tune than vanilla gamerules while still respecting AFK, vanished, exempt, and sleep-ignored players.

## Requirements

- Paper `26.2+`
- Java `25+`
- Optional: PlaceholderAPI
- Maven wrapper included

## Features

- Configurable sleep percentage with minimum sleeper and eligible-player gates.
- Per-world enablement and per-world percentage overrides.
- Smooth or instant night skipping.
- Optional weather clearing after a successful skip.
- Thunderstorm sleep support, plus optional daytime rain bed entry for clearing rain.
- AFK compatibility through `Player#isSleepingIgnored`.
- Optional exclusions for spectators, creative players, vanished players, dead players, and explicit exempt permissions.
- Player opt-out with `/sleep ignore`.
- Boss bar, action bar, chat progress, and sound feedback.
- Phantom timer reset for sleepers, all eligible players, the whole world, or nobody.
- Vanilla `playersSleepingPercentage` gamerule management so SleepPlus owns the behavior consistently.
- PlaceholderAPI support when PlaceholderAPI is installed.
- API events for other plugins:
  - `SleepThresholdReachedEvent`
  - `SleepNightSkippedEvent`

## Commands

| Command | Permission | Description |
| --- | --- | --- |
| `/sleep` | `sleepplus.status` | Shows sleep status for your world. |
| `/sleep status [world]` | `sleepplus.status` | Shows sleep status. |
| `/sleep list [world]` | `sleepplus.list` | Lists sleeping and eligible players. |
| `/sleep ignore [on|off]` | `sleepplus.ignore` | Toggles whether you count toward sleep requirements. |
| `/sleepplus status [world]` | `sleepplus.admin` | Shows admin sleep status. |
| `/sleepplus reload` | `sleepplus.admin` | Reloads config and preferences. |
| `/sleepplus skip [world] [instant|smooth]` | `sleepplus.admin` | Forces a night or weather skip. |
| `/sleepplus cancel [world]` | `sleepplus.admin` | Cancels an active smooth skip. |
| `/sleepplus set <1-100> [world]` | `sleepplus.admin` | Sets global or per-world sleep percentage and saves config. |
| `/sleepplus gamerule` | `sleepplus.admin` | Reapplies managed vanilla sleep gamerules. |
| `/sleepplus list [world]` | `sleepplus.admin` | Lists sleeping and eligible players. |

## Permissions

| Permission | Default | Description |
| --- | --- | --- |
| `sleepplus.status` | true | Allows sleep status commands. |
| `sleepplus.list` | true | Allows viewing eligible sleepers. |
| `sleepplus.ignore` | true | Allows player opt-out from sleep calculations. |
| `sleepplus.notify` | true | Receives SleepPlus progress messages. |
| `sleepplus.exempt` | false | Excludes a player from sleep calculations. |
| `sleepplus.admin` | op | Allows administrative commands. |

## PlaceholderAPI

Identifier: `sleepplus`

- `%sleepplus_world%`
- `%sleepplus_sleeping%`
- `%sleepplus_required%`
- `%sleepplus_eligible%`
- `%sleepplus_percentage%`
- `%sleepplus_progress%`
- `%sleepplus_active%`
- `%sleepplus_threshold_met%`
- `%sleepplus_night%`
- `%sleepplus_weather_sleep%`
- `%sleepplus_ignored%`

## Build

```powershell
.\mvnw.cmd package
```

The jar is written to `target/SleepPlus-0.1.0.jar`.

## License

SleepPlus is licensed under the Apache License, Version 2.0.
