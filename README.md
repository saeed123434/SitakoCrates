# SitakoCrates

> Next-gen Crate System for Paper 1.20.1 with per-player holograms, floating custom-head centerpieces, key items, and animations.

**Version:** `1.0.0` · **Platform:** `Paper 1.20+` · **Java:** `17+` · **Source Files:** `15 main / 1 test`

---

## How It Works

Turns physical world blocks into interactive reward crates (`/crate`, `/crates`) with floating custom-head centerpieces and live per-player holograms. Players preview drop tables and open crates with custom keys using multiple animated spin/reveal styles.

## Key Features

- Live per-player holograms and floating custom player-head centerpieces.
- Multiple opening animations (roulette, burst, instant) and visual reward preview GUIs.
- Custom physical/virtual crate keys and weighted loot tables.

## Commands

| Command | Usage | Description |
| :--- | :--- | :--- |
| `/crate` | `/crate <create|additem|addcmd|edit|givekey|giveall|takekey|setnonduplicate|setanimation|setdesc|setlevel|setaccent|sethead|setkeyhead|remove|reload|keys|massopen>` | Manage SitakoCrates, visuals, loot tables, and custom head keys |
| `/crates` | `/crates [menu|keys]` | Open the SitakoCrates menu or check your keys |

## Permissions

| Permission Node | Default | Description |
| :--- | :---: | :--- |
| `sitakocrates.use` | `true` | Allows players to open crates, preview rewards, and check keys |
| `sitakocrates.admin` | `op` | Administrative permission to manage crates, visuals, and keys |

## Build & Installation

```bash
mvn clean package
```

1. Copy the compiled JAR from `target/` into your server's `plugins/` folder.
2. Restart the server to generate default configuration files.

---

*Part of the **TakoMC / Sitako** custom Minecraft plugin suite.*
