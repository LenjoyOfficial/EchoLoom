## 5. Staged Implementation Roadmap

Work through the project one stage at a time. Complete each stage's **End-of-Stage Playtest Check** via Gradle `runServer` before moving to the next stage.

---

### Stage 1: Configuration, Tuning Fork & Pure Data Structures
**Stage Objective:** Establish plugin configuration, craftable Tuning Fork identity, and fully working, Bukkit-independent implementations of all five custom data structures.

1. **Step 1.1 — Plugin Configuration, Descriptor & Tuning Fork Item**
   - **What to Build:** Define default tunable settings in `config.yml` (max link radius, cell size, interference tick window, per-tick pulse budget, cluster stability cap, wool/glass/amethyst attenuation weights, and default amplitudes). Declare the `/echoloom` command and permissions in `plugin.yml`. Build a Tuning Fork factory and register its custom `ShapedRecipe` in `onEnable()` (unregistering it cleanly in `onDisable()`).
   - **Tuning Fork Result Item Specification:**
     - **Base Material & Quantity:** `1×` `Material.AMETHYST_SHARD` (chosen so right-clicking never triggers unintended vanilla block placement or projectile throws).
     - **Max Stack Size:** `1` via `ItemMeta#setMaxStackSize` so it behaves like a dedicated tool.
     - **Enchantment Glint:** Enabled via `ItemMeta#setEnchantmentGlintOverride` (`true`) for a shimmering resonance look without adding fake enchantments.
     - **Display Name:** `Harmonic Tuning Fork` styled in `NamedTextColor.AQUA`, bold, with `TextDecoration.ITALIC` explicitly disabled.
     - **Lore (non-italic):** Three concise lines—Line 1 (flavor, muted gray): *"Resonates with living acoustic networks."* • Line 2 (controls, gray/aqua): *"Sneak + Right-Click block to attune / unattune"* • Line 3 (controls, gray/aqua): *"Right-Click Anchor to tune • Left-Click air to toggle beams"*.
     - **Persistent Identity Tag:** Store a `PersistentDataType.BYTE` value of `1` under `NamespacedKey(plugin, "tuning_fork")` in the item's `PersistentDataContainer`. All item checks across the plugin must verify this key via `PersistentDataContainer#has`.
   - **Tuning Fork Shaped Recipe Specification (`NamespacedKey(plugin, "tuning_fork_recipe")`):**
     - Arranged in a Y-shaped tuning-fork silhouette on a standard 3×3 crafting table producing `1× Harmonic Tuning Fork`:

       | Left | Center | Right |
       | :--- | :--- | :--- |
       | `Material.AMETHYST_SHARD` | *(empty)* | `Material.AMETHYST_SHARD` |
       | `Material.COPPER_INGOT` | `Material.AMETHYST_SHARD` | `Material.COPPER_INGOT` |
       | *(empty)* | `Material.IRON_INGOT` | *(empty)* |

   - **Classes & Methods:**
     - `me.lenjoy.echoloom.storage.EchoLoomConfig`: `load()`, `reload()`
     - `me.lenjoy.echoloom.ui.TuningForkItem` (or helper methods on `EchoLoomPlugin`): `create()`, `isTuningFork(ItemStack)`, `registerRecipe(Plugin)`, `unregisterRecipe()`
     - `me.lenjoy.echoloom.EchoLoomPlugin`: `onEnable()`, `onDisable()`, `getInstance()`, `getConfiguration()`
   - **API Hints:** `JavaPlugin#saveDefaultConfig`, `JavaPlugin#getConfig`, `ItemStack`, `ItemMeta#setMaxStackSize`, `ItemMeta#setEnchantmentGlintOverride`, `ItemMeta#getPersistentDataContainer`, `PersistentDataContainer#set`, `PersistentDataContainer#has`, `PersistentDataType`, `NamespacedKey`, `ShapedRecipe` (`shape`, `setIngredient`), `Bukkit#addRecipe`, `Bukkit#removeRecipe`; **(Paper addition)** `ItemMeta#displayName` and `ItemMeta#lore` with Adventure `Component#text`, `NamedTextColor`, and `TextDecoration`.
   - **Edge Cases to Watch:** Never match custom items by display name (players can rename items in an anvil). Check for null `ItemMeta` before accessing PDC. Guard against duplicate recipe registration on reloads. Also consider preventing players from accidentally crafting a regular vanilla Amethyst Block or Tinted Glass using a Tuning Fork (or note it as a polish check in Stage 5).

2. **Step 1.2 — 3D Spatial Hash Grid**
   - **What to Build:** Create an immutable 3D block-position key (`worldId`, integer `x`, `y`, `z`) and implement your 3D Spatial Hash Grid mapping integer cell coordinates `(floorDiv(x, cellSize), floorDiv(y, cellSize), floorDiv(z, cellSize))` to collections of Anchor IDs. Support insertion, removal (pruning empty buckets so memory doesn't leak), exact-position lookup, spherical radius queries, and axis-aligned bounding-box queries.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.structure.BlockKey`: record fields `worldId`, `x`, `y`, `z`; helper methods `distanceSquared(BlockKey)` and `distance(BlockKey)`
     - `me.lenjoy.echoloom.structure.SpatialHashGrid`: `put(BlockKey, Integer)` (or `put(Location, Integer)`), `remove(BlockKey, Integer)`, `queryRadius(BlockKey, double)`, `queryBox(BlockKey, BlockKey)`, `clear()`
   - **API Hints:** Pure Java (`Math#floorDiv`, `UUID`, immutable record/value classes).
   - **Edge Cases to Watch:** Standard integer division truncates toward zero and produces wrong cells for negative Minecraft coordinates—always use `Math#floorDiv`. Remember to clean up empty cell buckets when the last Anchor leaves a cell.

3. **Step 1.3 — Fixed-Capacity Ring Buffer & Disjoint-Set (Union-Find)**
   - **What to Build:** Implement the Fixed-Capacity Ring Buffer backed by a fixed-length array with write-head index and current size, supporting newest-first traversal and overwrite-on-full semantics. Implement Disjoint-Set (Union-Find) supporting dynamic element addition, path-compressed `find`, rank/size-balanced `union`, connectivity checks, and cluster-member lookup.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.structure.RingBuffer<T>`: `add(T)`, `get(int)`, `getNewestFirst()`, `size()`, `capacity()`, `isEmpty()`, `clear()`
     - `me.lenjoy.echoloom.structure.DisjointSet<T>`: `makeSet(T)`, `findRoot(T)`, `unionBySize(T, T)`, `unionByRank(T, T)`, `contains(T)`, `areConnected(T, T)`, `setSize(T)`, `getSetElements(T)`, `getSetCount()`, `removeElement(T)`, `rebuildComponent(Collection<T>, Function<T, Collection<T>>)`
   - **API Hints:** Pure Java; design Union-Find so a disconnected subset can be reset and re-unioned cleanly when an edge is removed in Stage 2.
   - **Edge Cases to Watch:** Handle modulo wrap-around cleanly in the Ring Buffer when reading backwards from the head index. In Union-Find, never mutate parent pointers inconsistently when removing an element—rebuild only the affected component.

4. **Step 1.4 — Custom Binary Min-Heap & Weighted Resonance Graph**
   - **What to Build:** Implement a generic Binary Min-Heap with a configurable comparator (sift-up on push, sift-down on pop, $O(1)$ peek). Build the Weighted Resonance Graph on top of adjacency maps storing positive edge weights and tick delays, and implement Dijkstra's shortest-path algorithm using your Min-Heap to find the lowest-cost path from a source Anchor to the closest reachable Receiver matching a target predicate.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.structure.BinaryMinHeap<T>`: `push(T)`, `pop()`, `peekMinimum()`, `size()`, `isEmpty()`, `clear()`
     - `me.lenjoy.echoloom.structure.WeightedGraph<T>`: nested `Edge<T>` (holding target vertex, `weight`, `delayTicks`) and `PathResult<T>` (holding ordered vertex list and `totalCost`); methods `addVertex(T)`, `removeVertex(T)`, `putEdge(T, T, double, int)`, `removeEdge(T, T)`, `hasVertex(T)`, `hasEdge(T, T)`, `getNeighbors(T)`, `getVertices()`, `size()`, `findShortestPath(T, Predicate<T>)`
     - `me.lenjoy.echoloom.structure.StructureSelfTest` (optional): `runAll()`
   - **API Hints:** Pure Java; if using lazy decrease-key in Dijkstra, skip popped entries whose recorded cost is already worse than the best known distance.
   - **Edge Cases to Watch:** Enforce strictly positive edge weights (clamp amplified amethyst edges to a small positive floor) because Dijkstra's algorithm breaks on zero or negative cycles. Always guard against unreachable targets returning an empty path.

- **End-of-Stage Playtest Check:** Start the local server with Gradle `runServer`. Confirm `EchoLoom` enables with zero warnings, the default `config.yml` generates in the plugin data folder, the Tuning Fork is craftable at a crafting table, and an internal self-test routine (triggered via a temporary startup check or `/echoloom selftest`) verifies all 5 data structures—including negative-coordinate Spatial Grid queries, Ring Buffer wrap-around, Union-Find merges/splits, Min-Heap ordering, and Dijkstra shortest paths.

---

### Stage 2: World Anchors, Acoustic Links & Dynamic Occlusion
**Stage Objective:** Bring Resonance Anchors into the Minecraft world, form line-of-sight acoustic links with material physics, and dynamically update the graph and clusters whenever blocks change.

1. **Step 2.1 — Anchor Attunement & Lifecycle**
   - **What to Build:** Listen for players sneak-right-clicking eligible blocks (`NOTE_BLOCK`, `BELL`, `TARGET`, `AMETHYST_BLOCK`, `LODESTONE`, `COPPER_BULB`) while holding the Tuning Fork to create or remove an Anchor. Map each Anchor's `BlockKey` to its Anchor object, insert it into the Spatial Hash Grid, add it as a vertex in the Weighted Resonance Graph, and register it in Union-Find. Play an amethyst chime and spawn subtle confirmation particles.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.model.AnchorRole` (enum: `CHIME_EMITTER`, `TOLL_EMITTER`, `BULLSEYE_EMITTER`, `RELAY`, `RECEIVER`): `fromMaterial(Material)`
     - `me.lenjoy.echoloom.model.HarmonicAspect` (enum: `KINETIC`, `MENDING`, `WARDING`, `BEACON`): `next()`
     - `me.lenjoy.echoloom.model.FrequencyBand`: `accepts(int)`, `shiftMin(int)`, `shiftMax(int)`
     - `me.lenjoy.echoloom.model.Anchor`: getters/setters for `id`, `position` (`BlockKey`), `role`, `frequencyBand`, `emitFrequency`, `aspect`, `launchDirection`, `lastEmitTick`, and `pulseHistory` (`RingBuffer<PulseRecord>`)
     - `me.lenjoy.echoloom.network.ResonanceNetwork`: `attuneAnchor(Block)`, `unattuneAnchor(BlockKey)`, `getAnchorAt(BlockKey)`, `getAnchorById(int)`, `getAllAnchors()`
     - `me.lenjoy.echoloom.listener.TuningForkListener`: `onPlayerInteract(PlayerInteractEvent)`
   - **API Hints:** `Listener`, `EventHandler`, `PlayerInteractEvent`, `Action`, `EquipmentSlot`, `Block#getType`, `World#playSound`, `Sound.BLOCK_AMETHYST_BLOCK_PLACE`, `Sound.BLOCK_AMETHYST_CLUSTER_BREAK`.
   - **Edge Cases to Watch:** `PlayerInteractEvent` fires twice (once for `EquipmentSlot.HAND` and once for `EquipmentSlot.OFF_HAND`)—filter to main hand to avoid instant double-toggle! Cancel the event when attuning so right-clicking a Note Block or Bell with the Tuning Fork doesn't also trigger it.

2. **Step 2.2 — Acoustic Line-of-Sight & Weighted Link Formation**
   - **What to Build:** When an Anchor is created, query the Spatial Hash Grid for all other Anchors in the same world within the max link radius. For each candidate pair, march along the line segment between block centers, checking every intervening block's material: pass air/transparent blocks freely, add light attenuation for glass, subtract a clamped amplification bonus for non-anchor `AMETHYST_BLOCK`s, and immediately reject the link if `Tag.WOOL`, `Tag.WOOL_CARPETS`, or excess solid attenuation is encountered. Add valid links as weighted edges in the Graph and union the two Anchors in Union-Find.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.network.AcousticLinkResult`: record holding `connected`, `weight`, `delayTicks`
     - `me.lenjoy.echoloom.network.AcousticRaycaster`: `evaluateLink(World, BlockKey, BlockKey)`
     - `me.lenjoy.echoloom.network.ResonanceNetwork`: `connectNearbyAnchors(Anchor)`, `tryLink(Anchor, Anchor)`, `severLink(int, int)`
   - **API Hints:** `BlockIterator` or `World#rayTraceBlocks` with `FluidCollisionMode`, `Location#distance`, `Vector`, `Tag.WOOL`, `Tag.WOOL_CARPETS`, `Material.AMETHYST_BLOCK`, `World#isChunkLoaded`.
   - **Edge Cases to Watch:** Before reading any block along the ray, verify its chunk is loaded via `World#isChunkLoaded`—never force-load chunks during link checks. Skip the exact start and end Anchor block coordinates while iterating so an Anchor doesn't occlude its own beam.

3. **Step 2.3 — Dynamic Occlusion & Destruction Invalidation**
   - **What to Build:** Whenever a block is placed, broken, exploded, pushed/pulled by a piston, or otherwise destroyed in the world:
     - If the block *was* an Anchor, remove it from the Grid, Graph, and Union-Find and rebuild affected connected components so split networks become distinct clusters.
     - Regardless of whether the block was an Anchor, query the Spatial Hash Grid around the changed block (within max link radius) and re-evaluate line-of-sight for candidate Anchor pairs whose connecting segment could pass near that block. Add newly unblocked edges, remove newly occluded edges, and run a localized cluster rebuild whenever an edge is removed.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.network.ResonanceNetwork`: `handleBlockChanged(World, BlockKey)`, `handleAnchorDestroyed(BlockKey)`, `revalidateLinksNear(World, BlockKey)`, `rebuildClustersFor(Collection<Integer>)`
     - `me.lenjoy.echoloom.listener.WorldOcclusionListener`: `onBlockPlace(BlockPlaceEvent)`, `onBlockBreak(BlockBreakEvent)`, `onBlockDestroy(BlockDestroyEvent)`, `onBlockExplode(BlockExplodeEvent)`, `onEntityExplode(EntityExplodeEvent)`, `onPistonExtend(BlockPistonExtendEvent)`, `onPistonRetract(BlockPistonRetractEvent)`
   - **API Hints:** `BlockPlaceEvent`, `BlockBreakEvent`, `BlockExplodeEvent`, `EntityExplodeEvent`, `BlockPistonExtendEvent`, `BlockPistonRetractEvent`, `EventPriority` (use `MONITOR` with `ignoreCancelled = true` for post-decision state updates); **(Paper addition)** `com.destroystokyo.paper.event.block.BlockDestroyEvent`.
   - **Edge Cases to Watch:** For `BlockBreakEvent` and `BlockPlaceEvent`, inspect whether the world block state has already updated at the moment the event fires—either schedule a 1-tick deferred revalidation via `BukkitScheduler#runTask` or explicitly treat the breaking block as air during the check! For pistons, remember to handle both the old and new positions of moved blocks.

4. **Step 2.4 — Acoustic Link Visualization**
   - **What to Build:** Allow players holding the Tuning Fork (or toggling link-vision via left-click) to see nearby acoustic links rendered periodically as colored dust particle beams along each edge—tinted by edge attenuation quality (e.g., bright aqua for amplified/clear links, amber for muffled links) and showing distinct colors per cluster ID.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.ui.LinkVisualizer`: `start()`, `stop()`, `togglePlayer(UUID)`, `removePlayer(UUID)`, `renderNearbyLinks(Player)`, `renderBeam(World, BlockKey, BlockKey, Color, Collection<Player>)`
   - **API Hints:** `BukkitScheduler#runTaskTimer`, `World#spawnParticle`, `Particle.DUST`, `Particle.DustOptions`, `Color`; **(Paper addition)** `Particle#builder()` with `ParticleBuilder#color`, `ParticleBuilder#location`, `ParticleBuilder#receivers`, and `ParticleBuilder#spawn`.
   - **Edge Cases to Watch:** Only render edges within a modest view radius of players actively inspecting/holding the Tuning Fork, and sample particles at coarse intervals (e.g., every 0.5–0.75 blocks every 6–10 ticks) to keep client and network load light.

- **End-of-Stage Playtest Check:** Launch `runServer`. Attune a Note Block, an Amethyst Block, and a Lodestone within 24 blocks of each other. Hold the Tuning Fork and verify glowing links appear between them. Place a Wool block in the path of a link—verify the beam disappears immediately and the two sides report separate clusters. Break the Wool block (or push it out of the way with a piston!) and verify the link reforms and clusters merge.

---

### Stage 3: Pulse Engine, Relay Interference & Receiver Aspects
**Stage Objective:** Bring networks to life with time-delayed pulse propagation driven by the Min-Heap scheduler, Ring Buffer interference physics, and playable Receiver effects.

1. **Step 3.1 — Discrete-Event Pulse Scheduler & Stability Throttling**
   - **What to Build:** Create a `PulseScheduler` backed by your custom **Binary Min-Heap** ordered by `arrivalTick`, paired with a single repeating main-thread tick counter (`BukkitScheduler#runTaskTimer` running every 1 tick). Each tick, increment `currentTick`, peek the Min-Heap, and pop/process all pulses with `arrivalTick <= currentTick` up to a configurable per-tick execution cap. Maintain per-cluster active pulse counts and rolling stability (regenerating gradually over time) so overloaded clusters throttle new emissions instead of lagging the server.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.model.PulseRecord`: `arrivalTick`, `waveId`, `frequency`, `amplitude`, `overdrive`, `consumed`, `markConsumed()`
     - `me.lenjoy.echoloom.model.ScheduledPulse`: `arrivalTick`, `waveId`, `targetAnchorId`, `previousAnchorId`, `clusterRootId`, `frequency`, `amplitude`, `overdrive`, `hopCount`, `plannedPath`, `visitedAnchors`
     - `me.lenjoy.echoloom.model.ClusterStability`: `getStability()`, `getActivePulses()`, `canEmit()`, `consumeEmission()`, `incrementActive()`, `decrementActive()`, `regenerate(double)`
     - `me.lenjoy.echoloom.simulation.PulseScheduler`: `start()`, `stop()`, `tick()`, `schedule(ScheduledPulse)`, `getCurrentTick()`, `getClusterStability(int)`, `tryConsumeClusterBudget(int)`
   - **API Hints:** `Bukkit#getScheduler`, `BukkitScheduler#runTaskTimer`, `BukkitTask#cancel`.
   - **Edge Cases to Watch:** If the per-tick cap is hit, leave remaining pulses in the heap for the next tick (or shed lowest-amplitude excess pulses if the queue exceeds a hard safety ceiling) to prevent runaway memory growth. Cancel the scheduler task cleanly in `onDisable()`.

2. **Step 3.2 — Emitter Stimulus Listeners**
   - **What to Build:** Wire live Minecraft events to inject pulses into attuned Emitters:
     - `NotePlayEvent` on an attuned `NOTE_BLOCK` -> emits a targeted pulse with frequency from `Note#getId` (0–24).
     - `BellRingEvent` on an attuned `BELL` -> emits a high-amplitude broadcast wave across neighboring links.
     - **(Paper addition)** `io.papermc.paper.event.block.TargetHitEvent` on an attuned `TARGET` -> emits a targeted pulse whose amplitude scales linearly with `TargetHitEvent#getSignalStrength` (1–15).
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.simulation.PulseEngine`: `emitTargeted(Anchor, int, double)`, `emitBroadcast(Anchor, int, double)`, `isOnCooldown(Anchor)`
     - `me.lenjoy.echoloom.listener.EmitterStimulusListener`: `onNotePlay(NotePlayEvent)`, `onBellRing(BellRingEvent)`, `onTargetHit(TargetHitEvent)`
   - **API Hints:** `NotePlayEvent`, `Note#getId`, `BellRingEvent`; **(Paper addition)** `io.papermc.paper.event.block.TargetHitEvent`, `TargetHitEvent#getSignalStrength`.
   - **Edge Cases to Watch:** Enforce a short per-Emitter cooldown (configurable ticks) so redstone clocks spamming a Note Block or rapid arrow volleys cannot flood the cluster. Check Union-Find connectivity before running Dijkstra on targeted emissions—if no compatible Receiver exists in the cluster, give immediate dissonant feedback instead of wasting a graph search.

3. **Step 3.3 — Travelling Pulse Hops & Ring Buffer Interference**
   - **What to Build:** When a pulse is popped at an Anchor:
     - Verify the Anchor still exists and its chunk is loaded.
     - Animate the arriving hop with a directional particle trail and a pitch-shifted sound matching the pulse's frequency (converting note ID 0–24 to Minecraft's 0.5–2.0 sound pitch curve).
     - If the Anchor is an **Acoustic Relay**: inspect its **Fixed-Capacity Ring Buffer** for recent pulses within the interference window from a different wave ID. Resolve **Constructive Interference** (exact pitch or octave match -> fuse into an Overdrive Pulse with boosted amplitude and `Particle.ELECTRIC_SPARK`) or **Destructive Interference** (1–2 semitone dissonance -> cancel both with `Particle.SMOKE` and a low discordant sound). Record the arrival into the Ring Buffer, then schedule the next hop(s) into the Min-Heap with `currentTick + edge.delayTicks`.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.simulation.InterferenceOutcome`: enum/result holding `type` (`NONE`, `CONSTRUCTIVE`, `DESTRUCTIVE`) and `resultingAmplitude`
     - `me.lenjoy.echoloom.simulation.InterferenceResolver`: `resolve(Anchor, ScheduledPulse, long)`
     - `me.lenjoy.echoloom.simulation.PulseEngine`: `handlePulseArrival(ScheduledPulse)`, `forwardTargeted(Anchor, ScheduledPulse)`, `forwardBroadcast(Anchor, ScheduledPulse)`, `playHopFeedback(World, Anchor, ScheduledPulse)`
   - **API Hints:** `World#playSound`, `Sound.BLOCK_AMETHYST_BLOCK_CHIME`, `Sound.BLOCK_AMETHYST_BLOCK_RESONATE`, `Particle.NOTE`, `Particle.ELECTRIC_SPARK`, `Particle.SMOKE`, `SoundCategory.BLOCKS`.
   - **Edge Cases to Watch:** When two pulses fuse constructively, mark the earlier pulse entry in the Ring Buffer as consumed so a third pulse doesn't double-fuse with the same already-consumed wave. Enforce a maximum hop count per pulse to guarantee termination even if topology changes mid-flight.

4. **Step 3.4 — Receiver Harmonic Aspects**
   - **What to Build:** When a pulse reaches a **Harmonic Receiver** whose frequency band `[minFreq, maxFreq]` includes the pulse's frequency, record the arrival in the Receiver's Ring Buffer and execute its configured Aspect:
     - **Kinetic:** Push nearby entities/items with `Entity#setVelocity` (plus `Particle.SONIC_BOOM` burst on Overdrive).
     - **Mending:** Heal/apply `PotionEffectType.REGENERATION` to friendly `LivingEntity` targets and advance nearby `Tag.CROPS` blocks whose `BlockData` is `Ageable` (`Ageable#getAge`, `Ageable#setAge`, `Ageable#getMaximumAge`).
     - **Warding:** Damage nearby `Monster` entities (`LivingEntity#damage`) and apply `PotionEffectType.SLOWNESS` + `PotionEffectType.GLOWING`.
     - **Beacon:** Trigger vertical light/spark particles, play a beacon/amethyst chime, and dispatch a harmonic summary ping to nearby inspecting players (and across cluster Anchors on Overdrive).
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.simulation.ReceiverEffectExecutor`: `execute(Anchor, ScheduledPulse)`, `applyKinetic(Location, Anchor, ScheduledPulse)`, `applyMending(Location, ScheduledPulse)`, `applyWarding(Location, ScheduledPulse)`, `applyBeacon(Location, Anchor, ScheduledPulse)`
   - **API Hints:** `World#getNearbyEntities`, `Entity#setVelocity`, `LivingEntity#addPotionEffect`, `LivingEntity#damage`, `PotionEffect`, `PotionEffectType`, `Tag.CROPS`, `Ageable`, `Particle.SONIC_BOOM`, `Sound.BLOCK_BEACON_ACTIVATE`; **(Paper addition)** `World#getNearbyEntitiesByType`.
   - **Edge Cases to Watch:** Never call `LivingEntity#damage` on invulnerable/creative players or dead entities. Clamp `Ageable#setAge` to `Ageable#getMaximumAge` so Bukkit does not throw an `IllegalArgumentException`.

- **End-of-Stage Playtest Check:** Build a two-branch diamond network: one Bell or two synchronized Note Blocks feeding two equal-length Relay branches that meet at a central Amethyst Relay leading to a Lodestone Receiver. Test all four Aspects, verify a wool block dynamically reroutes a targeted Note Block pulse onto the alternate longer path, and tune two converging pulses to the same pitch (observing Overdrive) vs. 1 semitone apart (observing destructive cancellation).

---

### Stage 4: Interactive Tuner GUI, Commands & Paper UX Polish
**Stage Objective:** Give players intuitive in-game controls to tune Receivers/Emitters, inspect Ring Buffer pulse histories and Union-Find cluster stats, and experience rich Paper-enhanced feedback.

1. **Step 4.1 — Holder-Backed Anchor Tuner & Inspector GUI**
   - **What to Build:** Create a custom `InventoryHolder` representing an open Anchor Tuner session (storing the Anchor's `BlockKey`—never the `Block` object). Right-clicking an Anchor with the Tuning Fork opens a 27-slot chest GUI showing:
     - Anchor role, coordinates, link count, and its Union-Find **Cluster ID & size**.
     - Interactive buttons to shift **Min/Max Frequency** (0–24, displaying musical note names) for Receivers or emit frequency for Target Emitters.
     - Cycle button for **Receiver Aspect** (Kinetic / Mending / Warding / Beacon) and Kinetic launch direction.
     - A live **Recent Pulse Log** panel populated directly from the Anchor's **Fixed-Capacity Ring Buffer** (showing tick age, pitch, amplitude, and whether interference occurred).
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.ui.AnchorTunerHolder` (implements `InventoryHolder`): `getAnchorKey()`, `getInventory()`
     - `me.lenjoy.echoloom.ui.AnchorTunerGui`: `open(Player, Anchor)`, `refresh(Inventory, Anchor)`, `handleClick(Player, AnchorTunerHolder, int, ClickType)`, `closeAllViewers()`
     - `me.lenjoy.echoloom.listener.TunerGuiListener`: `onInventoryClick(InventoryClickEvent)`, `onInventoryClose(InventoryCloseEvent)`
   - **API Hints:** `InventoryHolder`, `Bukkit#createInventory`, `Player#openInventory`, `InventoryClickEvent` (`getInventory`, `getClickedInventory`, `getSlot`, `setCancelled`), `InventoryCloseEvent`; **(Paper addition)** `Bukkit#createInventory` accepting an Adventure `Component` title.
   - **Edge Cases to Watch:** Cancel *every* click when the top inventory's holder is your custom `InventoryHolder`—including shift-clicks from the player's bottom inventory, number-key swaps, and double-click collects—so players can never steal GUI icons or lose their own items. Re-validate that the Anchor still exists before applying any click mutation (another player might have broken it while the GUI was open!).

2. **Step 4.2 — `/echoloom` Command & Tab Completion**
   - **What to Build:** Implement a `CommandExecutor` and `TabCompleter` registered via `JavaPlugin#getCommand` supporting subcommands:
     - `give [player]` — grants a Tuning Fork.
     - `inspect` — prints detailed stats for the Anchor the player is looking at (links, edge weights, cluster ID, Ring Buffer entries).
     - `clusters` — lists all active Resonance Clusters, their node/edge counts, and current stability percentages.
     - `debug` — toggles verbose routing/interference trace messages for the player (showing Dijkstra path cost and hop counts).
     - `reload` — reloads `config.yml` and recalculates link weights safely.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.command.EchoLoomCommand` (implements `CommandExecutor`, `TabCompleter`): `onCommand(...)`, `onTabComplete(...)`, plus focused helpers `handleGive(...)`, `handleInspect(...)`, `handleClusters(...)`, `handleDebug(...)`, `handleReload(...)`
   - **API Hints:** `CommandExecutor`, `TabCompleter`, `PluginCommand#setExecutor`, `PluginCommand#setTabCompleter`, `CommandSender#hasPermission`, `Player#getTargetBlockExact`.
   - **Edge Cases to Watch:** Guard player-only subcommands when executed from the console (`sender instanceof Player`). Filter tab-completion suggestions by what the sender has permission to run and by current typed prefix.

3. **Step 4.3 — Adventure Components, Action Bars & Cluster BossBar**
   - **What to Build:** Polish all player-facing feedback using targeted Paper additions and Bukkit `BossBar`:
     - Format chat messages, GUI button lore, and Tuning Fork tooltips with Adventure `Component` styling (distinct accent colors per Aspect and interference state).
     - While holding the Tuning Fork near an Anchor or clicking an Anchor, display a concise live action-bar readout (`Audience#sendActionBar`) showing frequency band, cluster size, and link count.
     - Display a Bukkit `BossBar` for players inspecting a cluster showing live **Cluster Stability** (`BossBar#setProgress` from 0.0 to 1.0, changing `BarColor` from green to yellow to red under heavy load) and hide it cleanly when they put away the Tuning Fork or leave the area.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.ui.MessageFormatter`: `formatNoteName(int)`, `formatAnchorInfo(Anchor, int, int)`, `formatClusterSummary(int, int, double)`
     - `me.lenjoy.echoloom.ui.ClusterHudManager`: `start()`, `stop()`, `updatePlayerHud(Player)`, `sendAnchorActionBar(Player, Anchor)`, `clearPlayer(UUID)`, `clearAll()`
   - **API Hints:** `Bukkit#createBossBar`, `BossBar`, `BarColor`, `BarStyle`; **(Paper addition)** `net.kyori.adventure.text.Component`, `NamedTextColor`, `TextDecoration`, `Audience#sendMessage`, `Audience#sendActionBar`, `Particle#builder()` with `ParticleBuilder#receivers`.
   - **Edge Cases to Watch:** Always remove players from `BossBar` instances when they switch items, log out, or when the plugin disables (`BossBar#removeAll`)—otherwise orphaned BossBars stay stuck on screen.

- **End-of-Stage Playtest Check:** Launch `runServer`. Use `/echoloom` tab completion across all subcommands, tune a Receiver's pitch range and Aspect through the GUI, verify shift-click/hotbar-swap cannot steal GUI items, watch the Ring Buffer log populate as pulses arrive, and verify the live action bar and cluster stability `BossBar` appear and disappear cleanly.

---

### Stage 5: Persistence, Chunk Lifecycle & Server Hardening
**Stage Objective:** Ensure EchoLoom survives restarts, chunk unloads, player disconnects, and adversarial edge cases with zero leaks or console exceptions.

1. **Step 5.1 — YAML Anchor Persistence & Cold-Start Reconstruction**
   - **What to Build:** Save all Anchor records (world UUID, block coordinates, role, tuned frequency band, aspect, kinetic direction) into `anchors.yml` inside `JavaPlugin#getDataFolder` using `YamlConfiguration`. Save on a periodic dirty-flagged autosave timer and unconditionally during `onDisable()`. On `onEnable()`, load saved Anchors back into the Spatial Hash Grid and Union-Find, and rebuild links for Anchors whose chunks are currently loaded (deferring unloaded chunks until they load).
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.storage.AnchorStorage`: `loadAll()`, `saveAll(Collection<Anchor>)`, `markDirty()`, `saveIfDirty(Collection<Anchor>)`, `startAutosave(Supplier<Collection<Anchor>>)`, `stopAutosave()`
     - `me.lenjoy.echoloom.network.ResonanceNetwork`: `loadAnchors(Collection<Anchor>)`, `rebuildLoadedLinks()`
   - **API Hints:** `YamlConfiguration`, `YamlConfiguration#loadConfiguration`, `FileConfiguration#set`, `FileConfiguration#getConfigurationSection`, `JavaPlugin#getDataFolder`, `Bukkit#getWorld`.
   - **Edge Cases to Watch:** Gracefully skip or warn about saved Anchors whose world no longer exists or whose block material changed offline (e.g., removed via WorldEdit while the server was stopped). Never save transient in-flight pulses or derived Graph edges—reconstruct topology from the live world so persisted state never drifts out of sync.

2. **Step 5.2 — Chunk Load/Unload & Player Disconnect Hygiene**
   - **What to Build:** Handle `ChunkLoadEvent` and `ChunkUnloadEvent`:
     - On `ChunkLoadEvent`, validate Anchors located in that chunk (removing stale ones whose blocks no longer match) and establish any missing line-of-sight links to neighboring loaded Anchors using the Spatial Hash Grid.
     - On `ChunkUnloadEvent`, ensure no active particle rendering or link checks touch the unloading chunk (keying chunk-indexed lookups by `Chunk#getChunkKey` if desired).
     - On `PlayerQuitEvent`, remove the player from any active `BossBar`, debug-mode set, link-visualization set, and open GUI tracker.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.listener.LifecycleListener`: `onChunkLoad(ChunkLoadEvent)`, `onChunkUnload(ChunkUnloadEvent)`, `onPlayerQuit(PlayerQuitEvent)`
     - `me.lenjoy.echoloom.network.ResonanceNetwork`: `onChunkLoaded(World, long)`, `onChunkUnloading(UUID, long)`, `isChunkActive(UUID, long)`
   - **API Hints:** `ChunkLoadEvent`, `ChunkUnloadEvent`, `Chunk#getChunkKey`, `World#isChunkLoaded`, `PlayerQuitEvent`.
   - **Edge Cases to Watch:** During `ChunkUnloadEvent`, `World#isChunkLoaded` may still report true until the event finishes—treat the event's chunk coordinates as unloading immediately. Never store `Chunk` objects in collections; store `(worldId, chunkKey)` pairs instead.

3. **Step 5.3 — Edge-Case Hardening & Clean Teardown**
   - **What to Build:** Audit and harden all failure modes:
     - Verify `onDisable()` cancels every `BukkitTask`, removes all players from all `BossBar`s, closes any open Tuner GUIs (`Player#closeInventory`), removes the custom recipe, flushes dirty Anchor data to disk, and clears all in-memory structures.
     - Verify piston-pushed Anchors either cancel piston movement of attuned blocks or cleanly detach/relocate them without leaving ghost entries in the Spatial Hash Grid or Graph.
     - Verify `/echoloom reload` safely reloads `config.yml` parameters (like max radius and attenuation weights) and re-evaluates loaded links without duplicating listeners or tasks.
   - **Classes & Methods:**
     - `me.lenjoy.echoloom.EchoLoomPlugin`: `onDisable()`, `reloadPlugin()`
     - `me.lenjoy.echoloom.network.ResonanceNetwork`: `recalculateAllLoadedLinks()`, `clear()`
   - **API Hints:** `JavaPlugin#onDisable`, `JavaPlugin#reloadConfig`, `Player#closeInventory`, `Cancellable#setCancelled`.
   - **Edge Cases to Watch:** Avoid `ConcurrentModificationException` when iterating over open GUI viewers or active BossBar players during teardown—iterate over a defensive copy before closing/removing.

- **End-of-Stage Playtest Check:** Build a network spanning at least two chunk borders with tuned Receivers and a Wool shutter. Run `/stop` and restart via `runServer`. Confirm all Anchors, frequency bands, Aspects, and links restore automatically. Fly far away to unload the chunks, return, disconnect while holding the Tuning Fork and while viewing the Tuner GUI, and verify zero exceptions in the server console.

