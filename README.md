# CdrMoonFishing

Crossplay-first custom fishing progression for Paper servers. Core gameplay stays server-side so Java and Bedrock players through Geyser share the same fishing loop.

## Current version

`1.4.0-RC5` — World access, fishing XP, quests and administration

**Upgrade:** stop Paper, back up plugins/CdrMoonFishing and replace the old JAR.
Keep the RC4 ItemsAdder pack. Missing config keys are added automatically.
Run /fishdoctor after startup. No new required plugins or database.

- /fishadmin requires cdrmoonfishing.admin (OP by default). The nine entries edit
  spawn weights, grant rods/bait to online players, edit base prices per kg,
  start/stop/cancel tournaments, adjust today's contract targets, manage loaded
  worlds, toggle features, inspect online statistics and reload configuration.
  Left/right changes weights, prices or targets by one. Confirm before writing.
  Back up your data and review custom contract descriptions after target changes.
- Worlds default to BLACKLIST with no blocked worlds. In WHITELIST mode only
  names in enabled can fish. disabled always wins. Names ignore case. Edit
  unloaded worlds in config.yml. A blocked world cancels casting and custom
  sessions, including vanilla fishing. Existing bait consumption is not refunded.
  Menus and shops remain available. Example using placeholder world names:

```yaml
worlds:
  mode: WHITELIST
  enabled: [world_rp, wilderness]
  disabled: [lobby]
```

- /fishquests or the hub profile opens XP and one-time objectives. Survival
  and adventure catches earn rounded base XP by rarity plus kg times xp-per-kg.
  Creative and spectator are excluded. XP and goals live under fisher in the
  existing players/<uuid>.yml profile and share its normal flush interval.
  Completed sessions are consumed once, with 32 recent catch IDs as a second
  guard. Broadcasting the public notification does not modify this tracker.
- VephilimProfessions RC3.6 provides a read-only profile. This plugin queries
  vephilim.professions major 1 via aruApiBridgeV1. No external XP or money is
  minted. By default every profession can earn local XP. Setting
  fisher.required-professions to a nonempty list requires a matching profile
  for XP. If that provider is missing or incompatible, restricted XP is skipped.
  Quests remain independent.
- Each unique goal ID completes once. Conditions combine species, min-rarity,
  min-kg per fish, count and total-kg. Use a new ID for a new challenge.
  BetonQuest integration is optional and off by default. To enable it, define
  the event in BetonQuest first, then add its ID to the corresponding objective.
  Example replacing the default objectives list:

```yaml
quests:
  enabled: true
  betonquest: true
  objectives:
    - id: river_master
      name: Pemancing Sungai
      species: river_carp
      min-rarity: COMMON
      min-kg: 0.5
      count: 3
      total-kg: 2
      event: fishing.river_master
```

  This adapter targets the BetonQuest 2.x q event command owned by BetonQuest.
  A completion is checkpointed before dispatch. Delivery is best effort. There
  is no automatic retry after a crash or provider error. Check console and
  BetonQuest history before manually compensating. A successful command return
  does not prove that an external reward was paid. The three defaults are local
  goals only. Run /fishing reload after edits.

### RC4 — Per-player GUI fallback

Replace the old JAR while stopped and keep the existing data folder.
The optional [ItemsAdder pack](assets/itemsadder/) contains five textures
for the hub and the 3–6 row menus. The plugin preserves menu slots, NPC access,
gameplay items and the existing ui.icons IDs. These settings only affect menus.

- AUTO waits for a successful pack status. Missing backgrounds retain the
  standard chest frame. Missing icons fall back individually. Detected Bedrock
  clients, rejected packs and failed downloads always get vanilla menus.
- VANILLA disables menu textures and custom menu icons for everyone.
- CUSTOM prefers the pack with the same safety checks. For manually installed
  local packs only, CUSTOM plus gui.vanilla-fallback=false permits unknown
  status when no pack UUID is pinned. This can show missing glyphs.
- gui.custom-background and gui.custom-icons work independently. On multi-pack
  servers set gui.pack-id to the actual ItemsAdder resource pack UUID, then
  reconnect. Without this value the last pack event is used. A server cannot
  verify individual texture files on a client. A server enforcing mandatory
  packs can disconnect players before they can use fallback.
- /fishing gui reports the current mode. /fishing gui vanilla stores a personal
  override in player data. /fishing gui auto removes it. /fishdoctor includes
  the configured mode. Use /fishing reload and reopen menus after config edits.
  A pack change may close an open custom menu. Reopen shops through their NPC.
- Run gradle clean check to verify the GUI selection matrix and simulated font
  provider. Check in game on Java with the actual pack and on Bedrock.

### RC3 — Market and reward persistence

Stop the server, back up plugins/CdrMoonFishing, replace the old plugin JAR
and restart. Keep existing data and UI assets. Run /fishdoctor after startup.

- Sell All reserves new catch IDs in a single atomic file replacement. A confirmed
  rejection rolls back the whole reservation. Legacy fish without IDs still use
  the existing compatibility rules. A sale with an uncertain Vault response
  returns items but retains their IDs for manual verification. Check the console
  for the player UUID, amount and IDs. Only release those IDs from sold-catches.yml
  with the server stopped and after verifying the payment failed.
- Player statistics are snapshotted every 100 ticks and on disconnect. One worker
  writes snapshots in order. A clean shutdown drains writes. Abrupt shutdown can
  lose recent unflushed stats, especially during disk stalls. Rankings use cached
  stats while writes are pending.
- Tournament closure and prizes share one checkpoint. Contract completion and
  money owed are also saved together before delivery. Confirmed rejections stay
  pending. Retry runs for tournaments every minute and for contracts on profile
  access. Pending money from earlier versions is supported.
- Vault, inventory and local files do not share an atomic transaction. If a payment
  is interrupted, check review-payments in tournament.yml or contracts/players/<uuid>.yml.
  /fishdoctor shows the tournament review count. Compare UUID, amount and time
  (Unix milliseconds) against the economy history. Do not pay again if already
  credited. If definitely unpaid, settle manually once. Back up the file and
  remove only resolved review entries while stopped. Unresolved entries are never
  automatically replayed. Check review-items for interrupted bait/rod XP grants.
- Use storage that supports atomic replacement. Run gradle clean check to exercise
  habitat and transaction regression checks. No live Vault provider is used by tests.

### Fishing World Expansion

The plugin ID, data folder, PDC namespace, existing commands and fish IDs remain
`CdrMoonFishing` for safe in-place upgrades. Use `/vephilimfishing`, `/vfish` or
`/cdrfish` to open the redesigned hub. Do not rename the installed data folder.

- Antique gold / slate inventory theme, 45-slot hub with a centered status card.
- Paginated FishDex, rod tiers, daily contracts, bait selection, milestones,
  ranking and tournament menus; arrow-based navigation. The market and supply
  shops are refreshed without bypassing their Citizens NPC flow.
- Optional custom ItemsAdder menu icons via `ui.icons` in config.yml; the ten default IDs
  match the separately shipped [ItemsAdder content pack](assets/itemsadder/).
  Blank IDs and unavailable assets fall back to vanilla.
- One minigame HUD renderer, driven by the existing gameplay ticker.
- Catch identity, custom provider conversion and size metadata finalized before
  inventory delivery, including overflow drops. Legacy UID-less catches remain
  accepted unless strict mode is enabled.
- Configurable optional sale price cap (`economy.max-price-per-catch: 0.0` leaves
  existing economy unchanged).
- Post-catch Bukkit API event `id.menki.cdrmoonfishing.api.FishingCatchEvent` for
  future VephilimProfessions / quest adapters. No external XP or currency is
  granted by this event alone. Vault continues to handle currency.

Requires Paper 1.21.11 + Java 21. Test on a copy of server data before enabling
strict catch IDs or installing a new resource pack.

### RC2 — Fishing habitats

37 default species: all 25 legacy species and their settings unchanged, plus 12
original fantasy fish restricted to six named habitats. `/fishzones` (or
`/fzones`) opens the habitat guide; the same guide is accessible from FishDex.
Undiscovered entries still hide their species names but now show habitat, depth,
bait and time hints. All seven habitat entries (six exclusive zones plus general
waters) display species progress where applicable.

| Habitat | Exclusive species |
| --- | --- |
| Silverleaf River (`river`) | Silverleaf Minnow, Amberfin Trout |
| Sunreach Coast (`coast`) | Sunreach Sardine, Pearlveil Ray |
| Mirewood Swamp (`swamp`) | Mossback Pike, Mireglow Eel |
| Frostveil Waters (`frozen`) | Frostveil Char, Iceglass Koi |
| Crystal Cavern (`cavern`) | Crystal Cave Loach, Echo Bloom Fish |
| Abyssal Trench (`deep_sea`) | Abyssal Moonray, Starfall Serpent (three phases) |

Rules are based on the bobber location at bite time, not player position.
Edit `plugins/CdrMoonFishing/zones.yml` to bind a habitat to specific world
names, biome keys, depth bounds and optional inclusive X/Z boundaries. The
highest-priority matching zone wins; equal priorities sort by ID. An explicit
`zones: []` (or no zones field) means an unrestricted fish; exclusive fish
cannot roll in other zones even during Fishing Fever. `wild_waters` is the
fallback for unmatched water. Use `enabled: false` to disable a shipped zone.
The habitat file is created only when absent; reloads preserve the administrator’s
zone definitions rather than re-inserting removed zones.

Example of an administrator-defined location:

```yaml
zones:
  moon_lake:
    enabled: true
    display-name: "Danau Bulan"
    description: "Contoh saja; ubah koordinat ke lokasi server yang nyata."
    priority: 120
    worlds: ["aruvale"]
    biomes: ["*"]
    min-depth: 2
    max-depth: 64
    min-x: 100
    max-x: 200
    min-z: -400
    max-z: -300
```

Assign a fish to `zones: ["moon_lake"]` in fish.yml and run `/fishing reload`.
The example coordinates are illustrative only and are not applied by default.
New caught items include `catch_zone` and `catch_world` metadata, retained
during custom item conversion and cooking. The existing Bukkit event now
provides `getZoneId()` and `getWorldName()` without removing earlier methods.

RC2 adds edible COD/SALMON fantasy species via existing cooking support; new
recipes and profession-specific XP are not enabled. Custom fish models may
be linked via the existing ItemsAdder/MMOItems provider in fish.yml, but the
new species currently use vanilla materials.

**Testing:** `gradle verifyHabitatRules` runs deterministic habitat/eligibility
checks. In-game: test one fish per habitat, depth boundary, wrong-world cast,
Fishing Fever, fallback waters, full-inventory drop, resource-pack fallback,
reload and an old FishDex profile. The 37-species catalog increases collection
completion denominator; already claimed milestones remain claimed.

### ItemsAdder GUI setup

1. Install the JAR. Copy `assets/itemsadder/contents/vephilim_fishing` from the
   separate GitHub Actions asset artifact (or repository) into
   `plugins/ItemsAdder/contents/`. Keep any other namespaces intact.
2. Regenerate the resource pack with `/iazip` and reconnect with the pack accepted.
3. Verify `/iaget vephilim_fishing:fishdex`, then open `/vfish`.
4. Fresh installs and upgrades from v1.3.2 receive the default icon IDs.
   If RC1 was previously installed with blank IDs, the synchronizer deliberately
   preserves that administrator configuration. To enable all ten icons, replace
   only the existing `ui.icons` mapping with the following and run `/fishing reload`:

```yaml
ui:
  icons:
    fishdex: "vephilim_fishing:fishdex"
    rod: "vephilim_fishing:rod"
    contracts: "vephilim_fishing:contracts"
    profile: "vephilim_fishing:profile"
    market: "vephilim_fishing:market"
    tournament: "vephilim_fishing:tournament"
    leaderboard: "vephilim_fishing:leaderboard"
    bait: "vephilim_fishing:bait"
    milestones: "vephilim_fishing:milestones"
    supply: "vephilim_fishing:supply"
```

Do not replace the rest of the config or remove the existing data folder.
An empty ID or missing ItemsAdder icon continues to use its vanilla fallback.
See [Vephilim GUI style guide](docs/VEPHILIM-GUI-STYLE.md) for the shared visual standard.

### RC1 manual verification

1. Open /vfish; navigate every menu, change pages, choose/remove bait, return.
2. Cast and catch common/rare fish: one stable lane HUD, success/failure paths.
3. Catch with full inventory; recover dropped fish and confirm UID, size and
   provider model (when configured). Sell once; duplicate UID sale must fail.
4. At bound Citizens NPCs, test buy, sequential upgrade, sell and return.
5. Click shift/hotbar/drag and close menus rapidly; items must remain locked.
6. Confirm old files, balances, collection records and legacy fish remain valid.

Historical documentation below refers to previous releases.

## v1.0.1 Fishing Hub GUI

The main player entry point is now:

```text
/cdrfish
/fish
```

`/cdrfish` is the primary command. `/fish` is an alias and may be unavailable if another installed plugin owns that alias.

The 27-slot chest hub is intentionally compact and exposes only the core player flow:

```text
FishDex
Fishing Rod
Daily Contracts
Fishing Status
Fish Market
Tournament
Stats & Rankings
```

The center status card summarizes FishDex completion, selected bait and the current Featured Catch. Feature cards show live data such as rod tier/XP, completed contracts, tournament timer, collection progress and fishing statistics.

FishDex, Tournament and Leaderboard GUIs now include a `Fishing Hub` back button for quick navigation.

## Core gameplay

- Fish rarity, weight, biome, depth, weather and time conditions
- Bait system
- CALM, ERRATIC, AGGRESSIVE and DIVING behavior profiles
- Rare/Epic/Legendary multi-phase encounters
- Persistent FishDex and lifetime player statistics
- FishDex milestones with permanent Collection Luck
- Progression fishing rods with tier XP, reel power and rarity luck
- Daily fishing contracts
- Vault-backed Fish Market + Featured Catch
- Live tournaments + lifetime leaderboards
- ItemsAdder/MMOItems custom fish item providers with vanilla fallback

## v1.0.0 production polish

### FishDex GUI

`/fishdex [page]` opens a crossplay-safe chest GUI.

- 45 species per page
- undiscovered species stay hidden as `???`
- discovered cards show rarity, catch count and personal best weight
- depth and required bait hints
- FishDex completion and permanent Collection Luck summary
- direct access to milestone progress

### Leaderboard GUI

`/fishleaderboard [catches|weight|biggest|legendary] [page]`

Players get an interactive chest GUI and can switch between metrics without retyping commands. Console still receives text output.

### Tournament GUI

`/fishtournament` or `/fishtournament top`

Players get a live tournament board with score, catch count, mode, remaining time and participant count. Admin start/stop/cancel commands remain command based.

### Market anti-duplicate protection

New v1.0 catches receive a unique `catch_uid` PDC identity. The Fish Market stores redeemed identities in:

```text
plugins/CdrMoonFishing/sold-catches.yml
```

A duplicated/copied catch with the same identity cannot be sold twice. Custom ItemsAdder/MMOItems fish preserve the identity when their base item is replaced.

Batch selling also blocks:

- already redeemed catch IDs
- duplicate IDs inside the same sale batch
- identified fish stacked above amount 1

Legacy pre-v1 fish remain sellable by default. After old stock has left the economy, strict mode can be enabled:

```yaml
security:
  market:
    require-catch-uid: true
```

### Safer upgrades

`config.yml` has `config-version`. Missing default keys are copied into existing configs automatically during startup and `/fishing reload`, so normal upgrades do not require deleting configuration files.

### Production diagnostics

```text
/fishdoctor
```

Aliases: `/fdoctor`, `/fishingdoctor`.

The doctor reports plugin/server/Java versions, registry counts, encounter state, statistics cache, tournament state, Vault/integration status, anti-dupe ledger state and data-folder writability.

### Stability fixes

- caches hook location before removing the fishing bobber
- FishDex percentage milestones count only species still present in the active fish registry
- FishDex GUI independently counts active species, preventing removed/renamed fish from pushing completion above 100%

## FishDex milestones

```text
/fishmilestones
/fishmilestones status
```

Aliases: `/fmilestones`, `/fishdexrewards`, `/fdrewards`.

Default progression:

```text
25% FishDex   FishDex Explorer
50% FishDex   FishDex Collector
75% FishDex   FishDex Hunter
100% FishDex  Master of the FishDex
First LEGENDARY catch  Legendary Discovery
```

Rewards can combine Vault money, bait, Rod XP and permanent Collection Luck.

## Daily Fishing Contracts

```text
/fishcontracts
```

Three contracts are selected globally each day by default, with per-player progress. Conditions can use rarity, total weight, species, bait, depth, time and weather.

## Fishing Rod Progression

```text
/fishrod
/fishrod info
/fishrod tiers
/fishrod give <player> [tier]
```

Default tiers:

```text
Driftwood   0 XP     • reel 1.00x • luck +0%  • XP 1.00x
Reinforced  250 XP   • reel 1.06x • luck +5%  • XP 1.05x
Oceanic     750 XP   • reel 1.12x • luck +12% • XP 1.10x
Abyssal     1750 XP  • reel 1.20x • luck +22% • XP 1.18x
Lunar       4000 XP  • reel 1.30x • luck +35% • XP 1.30x
```

## Fish Market

```text
/fishmarket
/fishmarket price
/fishmarket sellhand
/fishmarket sellall
/fishmarket featured
```

Fish value uses species base price, weight, rarity multiplier, global multiplier and optional Featured Catch bonus.

## Tournament

```text
/fishtournament
/fishtournament top [page]
/fishtournament start <minutes> [points|weight|biggest]
/fishtournament stop
/fishtournament cancel
```

Modes: `POINTS`, `TOTAL_WEIGHT`, `BIGGEST`.

## Requirements

- Paper 1.21.11
- Java 21

Optional:

- Vault + economy provider
- ItemsAdder
- MMOItems
- Floodgate
- Geyser-Spigot

## Build

```bash
gradle clean build
```

Output:

```text
build/libs/CdrMoonFishing-1.4.0-RC5.jar
```

## Commands

```text
/cdrfish
/fish
/fishdex [page]
/fishmilestones [status|reload|reset]
/fishcontracts [reload|reset]
/fishrod [info|tiers|give]
/fishmarket [open|price|sellhand|sellall|featured]
/fishtournament [status|top|start|stop|cancel]
/fishleaderboard [catches|weight|biggest|legendary] [page]
/fishdoctor
/fishing stats [player]
/fishing bait [id|none]
/fishing givebait <player> <id> [amount]
/fishing debug
/fishing cancel
/fishing status
/fishing reload
```

## Post-1.0 direction

The next progression layer is intended to move further toward collection-heavy fishing games: fish mutations/variants, larger species catalogs, rod perk builds and fishing streak/combo systems.
