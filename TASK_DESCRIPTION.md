# EchoLoom — Living Acoustic Resonance Networks

**Project Name:** `EchoLoom` (`me.lenjoy.echoloom.EchoLoomPlugin`)
**Target Platform:** Minecraft 26.3 (Paper API `26.3`, Java 25, Gradle + `runServer`)
**Primary API Focus:** Core Bukkit & Spigot API with targeted Paper API additions
**Estimated Difficulty:** Intermediate to Advanced (solo learning project)

---

## 1. High-Level Concept

**EchoLoom** turns sound into tangible, routable energy across a Minecraft world.

Instead of laying redstone dust, players weave invisible **acoustic resonance networks** by attuning ordinary blocks—Note Blocks, Bells, Target blocks, Amethyst Blocks, and Lodestones—into **Resonance Anchors** using a custom-crafted **Tuning Fork**. Anchors within line-of-sight automatically link together through the air, forming living spatial graphs whose links react physically to the world around them: glass dims a beam slightly, intervening amethyst crystals amplify it, and placing wool between two anchors absorbs the sound and severs the connection in real time.

When a player plays a Note Block, rings a Bell, or lands a bullseye arrow on a Target block, a **Harmonic Pulse** enters the network carrying a **Frequency** (pitch 0–24) and **Amplitude** (energy). Pulses travel hop-by-hop along links as glowing beams and musical chimes, route toward frequency-matched **Receivers**, and even physically interfere at **Relays**: two synchronized pulses converging at the same pitch fuse into a supercharged **Overdrive Pulse**, while dissonant pulses cancel each other out in a puff of smoke. Depending on how a Receiver is tuned through an interactive GUI, arriving pulses unleash distinct world effects—launching entities across gaps, healing players and blooming crops, repelling hostile mobs, or chiming cluster-wide status beacons.

Because the world changes constantly (blocks placed/broken, pistons sliding wool shutters, chunks unloading, dozens of pulses flying concurrently), the plugin relies on **five custom data structures built from scratch**—not as artificial exercises, but because naive scans and polling loops would either break correctness or drag down server TPS.

---

## 2. Learning Objectives

### Core Bukkit & Spigot API
- **Plugin Lifecycle & Configuration:** Managing startup/shutdown teardown, default YAML configuration loading/reloading, and structured file persistence (`JavaPlugin`, `FileConfiguration`, `YamlConfiguration`).
- **Custom Items, Metadata & Crafting:** Building custom tool items, tagging them safely with `PersistentDataContainer` and `NamespacedKey`, and registering custom recipes (`ShapedRecipe`).
- **Event-Driven World Simulation:** Handling player interactions, block placement/breakage, piston movement, explosions, chunk load/unload lifecycle, and acoustic block events (`NotePlayEvent`, `BellRingEvent`) with proper cancellation and priority hygiene.
- **Spatial World Queries & Line-of-Sight:** Marching through blocks along 3D line segments (`BlockIterator`, `World#rayTraceBlocks`), checking block material groups (`Tag.WOOL`, `Tag.CROPS`), and performing bounded entity queries.
- **Tick Scheduling & Budgets:** Running a single main-thread simulation loop (`BukkitScheduler`) with bounded work per tick and zero stale references.
- **Interactive Inventory GUIs & Commands:** Creating holder-backed chest UIs (`InventoryHolder`, `InventoryClickEvent`), displaying live cluster metrics with `BossBar`, and implementing structured `CommandExecutor` + `TabCompleter` commands.

### Targeted Paper API Additions
- **Unified Non-Player Block Destruction:** Listening to `com.destroystokyo.paper.event.block.BlockDestroyEvent` to catch indirect block destruction cleanly alongside standard Bukkit events.
- **Precision Archery Stimuli:** Using `io.papermc.paper.event.block.TargetHitEvent` to convert bullseye accuracy directly into pulse amplitude.
- **Adventure Component Integration:** Formatting chat messages, action bars, item names/lore, and inventory titles cleanly with Adventure `Component` rather than legacy color codes.
- **Scoped Particle Rendering & Typed Entity Lookups:** Using `Particle#builder()` (`ParticleBuilder`) to restrict particle packets to nearby receivers and `World#getNearbyEntitiesByType` for cleaner, type-safe entity filtering.

### Data Structures, Algorithms & Architecture
- Designing and testing **five custom data structures** from scratch (3D Spatial Hash Grid, Weighted Graph with Dijkstra routing, Binary Min-Heap, Disjoint-Set / Union-Find, and Fixed-Capacity Ring Buffer) cleanly decoupled from Bukkit world objects.
- Reasoning about amortized and worst-case time complexity under a 50 ms Minecraft server tick budget.
- Preventing classic Minecraft plugin bugs: memory leaks from retained `Player`/`Chunk`/`Entity` references, accidental synchronous chunk loading during ray-traces, GUI item duplication/stealing, and infinite signal feedback loops.

---

## 3. Gameplay & Functional Specification

### 3.1 The Tuning Fork Tool
- Players craft a **Harmonic Tuning Fork** via a custom `ShapedRecipe` (see **Step 1.1** for the exact crafting grid and item specification) or obtain one via `/echoloom give`.
- The item is identified strictly through a custom `NamespacedKey` stored in its `PersistentDataContainer`—never by matching display name text.
- **Interactions with the Tuning Fork:**
  - **Sneak + Right-Click an eligible block:** Attunes the block into a Resonance Anchor (or unattunes an existing Anchor if already attuned, refunding no extra blocks).
  - **Right-Click an existing Anchor (without sneaking):** Opens the **Anchor Tuner & Inspector GUI**.
  - **Left-Click air or Hold in main hand:** Toggles or displays nearby acoustic links as particle beams and updates a live cluster stability `BossBar` / action bar readout.

### 3.2 Anchor Roles & Block Types
Each attuned block takes a role determined by its `Material`:

| Anchor Role | Eligible Block(s) | Gameplay Purpose |
| :--- | :--- | :--- |
| **Chime Emitter** | `NOTE_BLOCK` | Triggered when played (`NotePlayEvent`). Fires a targeted pulse whose frequency (0–24) matches the played note (`Note#getId`) and whose base amplitude comes from config. |
| **Toll Emitter** | `BELL` | Triggered when rung (`BellRingEvent`). Fires a high-amplitude omnidirectional broadcast wave at a configurable resonant frequency across outgoing links. |
| **Bullseye Emitter** | `TARGET` | Triggered when struck by a projectile (`TargetHitEvent` — Paper addition). Fires a targeted pulse whose amplitude scales proportionally with `TargetHitEvent#getSignalStrength` (1–15) and whose frequency is configured on the Anchor. |
| **Acoustic Relay** | `AMETHYST_BLOCK` | Bridges long distances, routes pulses around corners, and acts as an **Interference Chamber** where converging pulses can amplify into Overdrive or cancel out. |
| **Harmonic Receiver** | `LODESTONE` or `COPPER_BULB` | Terminal node tuned to a frequency range (minimum and maximum pitch 0–24) and one of four **Harmonic Aspects**. Executes its effect when a matching pulse arrives. |

### 3.3 Acoustic Links & Medium Physics
- Two Anchors in the same world automatically form an undirected **Resonance Link** when:
  - Their Euclidean distance is within the configured maximum resonance radius (default: 24 blocks).
  - An acoustic line-of-sight scan between their block centers succeeds without exceeding the maximum attenuation threshold.
- **Medium Attenuation Rules** (evaluated for every intermediate block traversed along the 3D segment between the two Anchor block centers, skipping the start and end Anchor blocks themselves):
  - **Air & passable non-solid blocks:** `+0.0` attenuation (raw cost equals Euclidean distance $d$).
  - **Glass & transparent non-wool blocks:** Small positive attenuation penalty per traversed block (`acoustics.glass-attenuation-per-block`, default `+1.5`).
  - **Amethyst Blocks (non-anchor crystals placed in the beam's path):** Negative attenuation / amplification bonus per traversed block (`acoustics.amethyst-amplification-per-block`, default `-1.5`), lowering the edge's weight so Dijkstra prefers amplified paths and pulses lose less amplitude.
  - **Wool & Carpets (`Tag.WOOL`, `Tag.WOOL_CARPETS`):** Complete sound absorption—immediately severs/blocks the link regardless of distance. Players can use pistons pushing wool blocks as live acoustic switches and shutters.
  - **Other opaque solid blocks:** Heavy attenuation penalty per traversed block (`acoustics.solid-attenuation-per-block`, default `+12.0`), allowing thin 1–2 block walls to muffle a short link while thicker walls push total cost past the cutoff and block it completely.
- **Acoustic Edge Weight (`double weight`):**
  - **Formula:** Sum the Euclidean distance $d$ between the two Anchor centers and the per-block medium modifiers for all intervening blocks:
    $$\text{rawWeight} = d + \sum_{\text{block}} \Delta_{\text{medium}}(\text{block})$$
  - **Cutoff:** If $\text{rawWeight} > \text{acoustics.max-attenuation-cost}$ (default `32.0`), the link fails to form (or severs on revalidation).
  - **Positive Floor Clamp:** Valid links clamp their stored weight to:
    $$\text{weight} = \max(\text{rawWeight},\; \text{acoustics.min-edge-weight})$$
    (default floor `0.5`). Keeping every edge weight strictly positive (`double`, not truncated to `int`) is a required invariant for Dijkstra's shortest-path algorithm and prevents zero/negative cycles when multiple Amethyst Blocks line a beam.
  - **Where `weight` is Used:**
    - *Shortest-Path Routing:* Dijkstra minimizes cumulative `weight`, routing pulses around muffled walls and through amethyst-amplified corridors.
    - *Amplitude Decay:* Each traversed hop reduces pulse amplitude by `weight * pulses.amplitude-decay-per-weight` (default `0.8`).
    - *Beam Visualization:* Comparing `weight` against $d$ (and `max-attenuation-cost`) tints rendered link beams (e.g., bright aqua when amplified `weight < d`, clean cyan when clear `weight ≈ d`, amber when muffled `weight > d`).
- **Travel Delay (`int delayTicks`):**
  - **Formula:** Derived from the physical Euclidean distance $d$ divided by `acoustics.pulse-travel-speed` (default `4.0` blocks/tick), floored by `acoustics.min-hop-delay-ticks` (default `2` ticks):
    $$\text{delayTicks} = \max\left(\text{min-hop-delay-ticks},\; \text{round}\left(\frac{d}{\text{pulse-travel-speed}}\right)\right)$$
    For example, at default settings (`speed = 4.0`, `min = 2`), a 1–8 block link takes `2` ticks, a 16-block link takes `4` ticks, and a 24-block link takes `6` ticks.
  - **Design Invariants:**
    - `delayTicks` is strictly positive ($\ge 1$, default $\ge 2$) so scheduled hops always advance forward in simulation time and pulses visibly travel hop-by-hop across space.
    - `delayTicks` depends only on Euclidean distance $d$ (not medium attenuation), keeping undirected edges symmetric and letting players reliably synchronize converging Relay branches within `interference.window-ticks` (default `6` ticks) even when one branch passes through glass or amethyst.
  - **Where `delayTicks` is Used:** When a pulse leaves an Anchor along an edge, `PulseScheduler` inserts the next hop into the Binary Min-Heap with `arrivalTick = currentTick + edge.delayTicks`.

### 3.4 Pulse Propagation & Interference Mechanics
- A **Harmonic Pulse** carries: unique wave ID, current Anchor ID, source cluster ID, frequency (0–24), remaining amplitude, Overdrive flag, hop count, and either a precomputed path (for targeted routing) or broadcast state (for flood waves).
- **Targeted vs. Broadcast Routing:**
  - **Chime & Bullseye Emitters** run frequency-filtered shortest-path routing to locate the lowest-attenuation Receiver(s) in the same cluster whose tuned frequency band accepts the pulse's pitch, then schedule hop-by-hop travel along the computed path.
  - **Toll Emitters** propagate outward wave-by-wave across neighboring links (each wave tracks visited Anchor IDs so a single wave never loops back on itself).
- **Amplitude Decay:** Each traversed edge reduces the pulse's amplitude based on edge attenuation. If amplitude drops to zero or below, the pulse dissipates with subtle smoke particles.
- **Relay Interference (Sliding-Window Detection):**
  - Every Relay records incoming pulses into its **Fixed-Capacity Ring Buffer**.
  - When a new pulse arrives at a Relay, the Relay inspects recent entries in its Ring Buffer that arrived within the configured **interference window** (for example, 5 ticks) from a *different* wave ID:
    - **Constructive Interference:** If the frequencies match exactly (or differ by exactly one octave, i.e., 12 semitones), the pulses fuse into an **Overdrive Pulse** with boosted amplitude (capped by config), an amethyst chime, and `Particle.ELECTRIC_SPARK` visuals.
    - **Destructive Interference:** If the frequencies are dissonant (differing by 1 or 2 semitones), both pulses cancel out, aborting further forwarding and spawning `Particle.SMOKE` with a low dissonant note.

### 3.5 Receiver Harmonic Aspects
When a pulse matching a Receiver's configured frequency range arrives, the Receiver fires its configured Aspect (with enhanced effects if the pulse is in **Overdrive**):

| Aspect | Standard Effect | Overdrive Enhancement |
| :--- | :--- | :--- |
| **Kinetic** | Launches nearby entities or dropped items along a configured direction/upward boost proportional to pulse amplitude. | Stronger launch impulse accompanied by a `Particle.SONIC_BOOM` shockwave that also knocks back hostile mobs. |
| **Mending** | Applies brief regeneration to nearby friendly players/creatures and advances growth stages (`Ageable`) of nearby `Tag.CROPS`. | Larger radius, stronger regeneration, and accelerates multiple crop growth stages at once. |
| **Warding** | Deals scaled magic/sonic damage to nearby `Monster` entities and applies brief `PotionEffectType.SLOWNESS` and `PotionEffectType.GLOWING`. | Higher damage, wider knockback away from the Receiver, and sparks radiating outward. |
| **Beacon** | Emits a resonant chord, vertical particle column, and notifies nearby tuning players of the pulse's frequency, hop count, and remaining amplitude. | Broadcasts a celebratory harmonic chime across every Anchor in the same Resonance Cluster. |

### 3.6 Cluster Stability, Persistence & Edge-Case Invariants
- **Cluster Stability Budget:** Every connected Resonance Cluster has a rolling energy/pulse-rate budget (for example, a maximum number of active pulses per cluster and a minimum cooldown per Emitter). Exceeding the cap drains cluster stability, visibly reflected on the cluster `BossBar`, and temporarily throttles new emissions until stability recovers.
- **Chunk Safety Invariant:** Ray-tracing, link rebuilding, and pulse delivery must **never** force-load an unloaded chunk. If a pulse's next hop lies in an unloaded chunk, the pulse cleanly dissipates rather than triggering synchronous chunk loads.
- **Entity & Player Reference Invariant:** Data structures and GUI/BossBar trackers must store `UUID`s and immutable block coordinates—never long-lived `Player`, `Entity`, `Block`, or `Chunk` object references.
- **Persistence:** All attuned Anchors and their user-tuned settings (role, frequency band, aspect, kinetic vector) persist across server restarts in YAML storage; derived structures (Spatial Hash Grid, Graph edges, Union-Find clusters) are reconstructed cleanly when worlds/chunks are available.

---

## 4. Data Structures & Architecture Design

### 4.1 Required Custom Data Structures (Built From Scratch)
Implement each of the following in a dedicated pure-Java package (for example, `me.lenjoy.echoloom.structure`) with **zero Bukkit imports**, so every structure has clean invariants and can be verified independently of Minecraft:

| Data Structure | Problem Solved in EchoLoom | Required Operations | Target Complexity |
| :--- | :--- | :--- | :--- |
| **3D Spatial Hash Grid** | Avoids scanning all world Anchors when placing/breaking blocks, linking nearby Anchors, or checking which beams might be occluded by newly placed wool. Partitions 3D space into fixed-size integer cells (e.g., 8×8×8 or 16×16×16 blocks) keyed by world ID + packed cell coordinates. | Insert Anchor at `(worldId, x, y, z)`; remove Anchor; query all Anchors within radius $R$ of a point; query all Anchors/cells intersecting a bounding box around a changed block. | $O(1)$ average insert/remove; $O(k + C)$ radius query where $k$ is returned Anchors and $C$ is touched cells. |
| **Weighted Resonance Graph** | Represents the live acoustic topology of Anchors (vertices) and line-of-sight links (undirected weighted edges with strictly positive acoustic weight and tick delay). Runs frequency-aware shortest-path routing. | Add/remove vertex; add/update/remove weighted edge; retrieve neighbors of a vertex; compute shortest path(s) from a source vertex to the best matching target vertex predicate using Dijkstra's algorithm (backed by your custom Min-Heap). | $O(1)$ edge lookup/insert/remove (with adjacency maps); $O((V + E) \log V)$ per cluster shortest-path query. |
| **Custom Binary Min-Heap** | Dual-purpose priority queue: (1) drives the **Discrete-Event Pulse Scheduler** ordered by `arrivalTick` without polling idle Anchors every tick, and (2) drives **Dijkstra's frontier extraction** ordered by cumulative path cost. | Push element with priority; peek minimum; pop minimum; size/isEmpty; clear (and optionally indexed decrease-key or lazy stale-entry skipping—document your choice). | $O(1)$ peek; $O(\log N)$ push and pop; $O(N)$ space. |
| **Disjoint-Set (Union-Find)** | Tracks **Resonance Clusters** (connected components of Anchors) for instant reachability short-circuits before running Dijkstra, cluster-wide stability budgets, and cluster summary views in the GUI/BossBar. Uses path compression and union by rank/size. | Make-set for a new Anchor; find cluster root; union two Anchors when a link forms; check if two Anchors are connected; query cluster size and members; rebuild affected component(s) cleanly when a link is severed. | $O(\alpha(N))$ amortized find/union/connected; $O(V_c + E_c)$ localized BFS/DFS rebuild on edge deletion for the affected cluster only. |
| **Fixed-Capacity Ring Buffer** | Stores a bounded, allocation-free sliding window of recent pulse arrivals on each Relay/Receiver (e.g., last 16 pulses) to detect constructive/destructive interference within the coincidence tick window and show recent pulse logs in the GUI. | Push newest record (overwriting oldest when full); iterate newest-to-oldest or query entries within `[currentTick - window, currentTick]`; count/clear. | $O(1)$ push and overwrite; $O(W)$ scan where capacity $W$ is a small fixed constant (e.g., 16). |

### 4.2 Conceptual Module Architecture
Organize the plugin around clean, single-responsibility packages under `me.lenjoy.echoloom`:

- **Core Data Structures (`structure`)**: Pure-Java implementations of the 5 data structures (`BlockKey`, `SpatialHashGrid`, `RingBuffer`, `DisjointSet`, `BinaryMinHeap`, `WeightedGraph`) plus `StructureSelfTest`.
- **Domain Model (`model`)**: `Anchor`, `AnchorRole`, `HarmonicAspect`, `FrequencyBand`, `PulseRecord`, `ScheduledPulse`, and `ClusterStability`.
- **Network & Acoustic Engine (`network`)**: `ResonanceNetwork` and `AcousticRaycaster` (with `AcousticLinkResult`) coordinating the Spatial Hash Grid, Weighted Resonance Graph, and Union-Find for line-of-sight evaluation, incremental occlusion updates, and cluster rebuilds.
- **Simulation & Effects (`simulation`)**: `PulseScheduler`, `PulseEngine`, `InterferenceResolver` (with `InterferenceOutcome`), and `ReceiverEffectExecutor`.
- **Listeners (`listener`)**: Thin Bukkit/Paper event adapters (`TuningForkListener`, `WorldOcclusionListener`, `EmitterStimulusListener`, `TunerGuiListener`, `LifecycleListener`) translating world events into calls on the Network, Simulation, and UI layers.
- **Presentation & Commands (`ui`, `command`)**: `TuningForkItem`, `AnchorTunerHolder`, `AnchorTunerGui`, `LinkVisualizer`, `ClusterHudManager`, `MessageFormatter`, and `EchoLoomCommand`.
- **Persistence (`storage`)**: `EchoLoomConfig` (`config.yml`) and `AnchorStorage` (`anchors.yml`) with safe load/save and dirty-flagged autosaving.

---

## 6. Playtest & Verification Checklist

Run every check below on a live Paper 26.3 server via Gradle `runServer`:

- **Core Gameplay Loop**
  - Crafting the Tuning Fork works and produces a PDC-tagged item; renaming a normal stick/shard in an anvil does **not** mimic a Tuning Fork.
  - Attuning all 5 Anchor types (`NOTE_BLOCK`, `BELL`, `TARGET`, `AMETHYST_BLOCK`, `LODESTONE`/`COPPER_BULB`) registers links automatically within range and rejects out-of-range pairs.
  - Playing a Note Block routes a pulse along the lowest-attenuation path to the frequency-matched Receiver; changing the Note Block's pitch outside the Receiver's band prevents activation.
  - Hitting a Target Anchor near the center produces noticeably stronger pulse amplitude (and longer travel range / stronger Receiver effect) than grazing the outer edge.
  - Ringing a Bell floods outward across connected links without looping infinitely on cycles.
- **Acoustic Physics & Interference**
  - Placing Wool (`Tag.WOOL`) between two linked Anchors immediately severs the link, splits their Union-Find clusters if it was a bridge, and reroutes future targeted pulses around an alternate path if one exists.
  - Placing an Amethyst Block along a beam lowers its path cost so Dijkstra prefers the amplified path over an equal-length plain-air path.
  - Converging two same-pitch pulses at a Relay within the interference window triggers an **Overdrive** burst; converging two dissonant pulses (1–2 semitones apart) cancels them both with smoke.
- **UI, Commands & Feedback**
  - Opening the Tuner GUI displays accurate cluster info and live Ring Buffer pulse history; all click types (left, right, shift-click, number keys, offhand swap) fail to extract GUI items.
  - `/echoloom` subcommands validate permissions, console safety, and tab completion.
  - Cluster `BossBar` and action-bar readouts update smoothly and vanish cleanly on item switch or logout.
- **Persistence, Lifecycle & Performance**
  - Restarting the server restores all Anchors and tuned settings accurately; blocks removed offline do not crash startup.
  - Destroying an Anchor via Creeper/TNT explosion, piston, or water/non-player destruction (`BlockDestroyEvent`) leaves zero ghost links or stale Spatial Grid entries.
  - Spamming a fast redstone clock into a Note Block Emitter triggers cluster stability throttling and respects the per-tick Min-Heap pulse budget without dropping server TPS.

---

## 7. Optional Stretch Goals

Once the full core project works cleanly, pick any of these extensions to push your Bukkit/Paper skills and data structures even further:

1. **Dynamic Acoustic Lenses (Directed Weighted Graph & One-Way Diodes):** Introduce a directional Anchor (such as a `DISPENSER` or `OBSERVER` facing a `BlockFace`) that creates **directed** edges in the Weighted Resonance Graph, letting players construct one-way acoustic diodes, signal gates, and priority bypasses.
2. **Spatial Edge-Cell Indexing (3D DDA / Amanatides–Woo Traversal):** Upgrade your 3D Spatial Hash Grid so it also indexes which grid cells every active link segment passes through using fast 3D voxel traversal—reducing block-placement occlusion checks from a radius scan to exact cell-hit lookups!
3. **Harmonic Chord Locks (Trie / Prefix Matcher on Anchor Sequences):** Add a **Chord Lock Receiver** backed by a custom **Trie** (or finite state machine) that only activates when a specific multi-note melody arrives in sequence within a rhythm window, unlocking doors or firing redstone power via `BlockData` updates.
4. **Live Network Path Highlighter & Acoustic Telemetry:** Add a `/echoloom trace <from> <to>` tool that animates Dijkstra's explored frontier step-by-step in 3D space using Paper's `ParticleBuilder`, letting players literally watch their shortest-path algorithm search their Minecraft base in real time.
