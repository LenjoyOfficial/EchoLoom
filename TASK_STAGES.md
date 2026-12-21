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

          | Left                      | Center                    | Right                     |
          |:--------------------------|:--------------------------|:--------------------------|
          | `Material.AMETHYST_SHARD` | *(empty)*                 | `Material.AMETHYST_SHARD` |
          | `Material.COPPER_INGOT`   | `Material.AMETHYST_SHARD` | `Material.COPPER_INGOT`   |
          | *(empty)*                 | `Material.IRON_INGOT`     | *(empty)*                 |

    - **Classes & Methods:**
        - `me.lenjoy.echoloom.storage.EchoLoomConfig`:
            - `load()` — Loads default settings from `config.yml` and caches them in memory.
            - `reload()` — Re-reads `config.yml` from disk and updates cached configuration settings.
        - `me.lenjoy.echoloom.ui.TuningForkItem` (or helper methods on `EchoLoomPlugin`):
            - `create()` — Builds a new `1×` Harmonic Tuning Fork `ItemStack` with display name, lore, glint, and PDC identity tag.
            - `isTuningFork(ItemStack)` — Checks whether an item is a valid Tuning Fork via its `PersistentDataContainer` key.
            - `registerRecipe(Plugin)` — Registers the shaped Y-pattern crafting recipe for the Tuning Fork with Bukkit.
            - `unregisterRecipe()` — Removes the Tuning Fork crafting recipe cleanly on shutdown or reload.
        - `me.lenjoy.echoloom.EchoLoomPlugin`:
            - `onEnable()` — Initializes configuration, data structures, recipe, listeners, tasks, and commands on plugin startup.
            - `onDisable()` — Cancels active tasks, cleans up UI/recipe state, flushes persistence, and releases resources.
            - `getInstance()` — Returns the active singleton instance of `EchoLoomPlugin`.
            - `getConfiguration()` — Returns the loaded `EchoLoomConfig` instance.
    - **API Hints:** `JavaPlugin#saveDefaultConfig`, `JavaPlugin#getConfig`, `ItemStack`, `ItemMeta#setMaxStackSize`, `ItemMeta#setEnchantmentGlintOverride`, `ItemMeta#getPersistentDataContainer`, `PersistentDataContainer#set`, `PersistentDataContainer#has`, `PersistentDataType`, `NamespacedKey`, `ShapedRecipe` (`shape`, `setIngredient`), `Bukkit#addRecipe`, `Bukkit#removeRecipe`; **(Paper addition)** `ItemMeta#displayName` and `ItemMeta#lore` with Adventure `Component#text`, `NamedTextColor`,
      and `TextDecoration`.
    - **Edge Cases to Watch:** Never match custom items by display name (players can rename items in an anvil). Check for null `ItemMeta` before accessing PDC. Guard against duplicate recipe registration on reloads. Also consider preventing players from accidentally crafting a regular vanilla Amethyst Block or Tinted Glass using a Tuning Fork (or note it as a polish check in Stage 5).

2. **Step 1.2 — 3D Spatial Hash Grid**
    - **What to Build:** Create an immutable 3D block-position key (`worldId`, integer `x`, `y`, `z`) and implement your 3D Spatial Hash Grid mapping integer cell coordinates `(floorDiv(x, cellSize), floorDiv(y, cellSize), floorDiv(z, cellSize))` to collections of Anchor IDs. Support insertion, removal (pruning empty buckets so memory doesn't leak), exact-position lookup, spherical radius queries, and axis-aligned bounding-box queries.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.structure.BlockKey` (record fields `worldId`, `x`, `y`, `z`):
            - `distanceSquared(BlockKey)` — Computes the squared Euclidean distance between two block keys in the same world.
            - `distance(BlockKey)` — Computes the Euclidean distance between two block keys in the same world.
        - `me.lenjoy.echoloom.structure.SpatialHashGrid`:
            - `put(BlockKey, Integer)` (or `put(Location, Integer)`) — Inserts an Anchor ID into the spatial cell corresponding to its block position.
            - `remove(BlockKey, Integer)` — Removes an Anchor ID from its cell and prunes the cell bucket if empty.
            - `queryRadius(BlockKey, double)` — Returns all Anchor IDs within a spherical radius of a center `BlockKey`.
            - `queryBox(BlockKey, BlockKey)` — Returns all Anchor IDs intersecting an axis-aligned bounding box defined by two corners.
            - `clear()` — Removes all indexed Anchors and clears every cell bucket from the grid.
    - **API Hints:** Pure Java (`Math#floorDiv`, `UUID`, immutable record/value classes).
    - **Edge Cases to Watch:** Standard integer division truncates toward zero and produces wrong cells for negative Minecraft coordinates—always use `Math#floorDiv`. Remember to clean up empty cell buckets when the last Anchor leaves a cell.

3. **Step 1.3 — Fixed-Capacity Ring Buffer & Disjoint-Set (Union-Find)**
    - **What to Build:** Implement the Fixed-Capacity Ring Buffer backed by a fixed-length array with write-head index and current size, supporting newest-first traversal and overwrite-on-full semantics. Implement Disjoint-Set (Union-Find) supporting dynamic element addition, path-compressed `find`, rank/size-balanced `union`, connectivity checks, and cluster-member lookup.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.structure.RingBuffer<T>`:
            - `add(T)` — Appends an item at the write head, overwriting the oldest entry when at capacity.
            - `get(int)` — Retrieves the element at a logical index within the buffer's current elements.
            - `getNewestFirst()` — Returns buffered elements ordered from most recently added to oldest.
            - `size()` — Returns the current number of stored elements up to capacity.
            - `capacity()` — Returns the fixed maximum number of elements the buffer can hold.
            - `isEmpty()` — Returns whether the buffer currently contains zero elements.
            - `clear()` — Resets the buffer size and head pointer, clearing stored references.
        - `me.lenjoy.echoloom.structure.DisjointSet<T>`:
            - `makeSet(T)` — Registers a new element as its own singleton disjoint set.
            - `findRoot(T)` — Finds the representative root of an element's set using path compression.
            - `unionBySize(T, T)` — Merges the sets containing two elements, attaching the smaller tree under the larger.
            - `unionByRank(T, T)` — Merges the sets containing two elements, attaching the shallower tree under the taller.
            - `contains(T)` — Checks whether an element is currently tracked in the disjoint-set structure.
            - `areConnected(T, T)` — Checks whether two elements belong to the same set (share the same root).
            - `setSize(T)` — Returns the number of elements in the set containing the given element.
            - `getSetElements(T)` — Returns all elements belonging to the same set as the given element.
            - `getSetCount()` — Returns the total number of distinct disjoint sets currently tracked.
            - `removeElement(T)` — Removes an element from the structure cleanly without corrupting remaining members.
            - `rebuildComponent(Collection<T>, Function<T, Collection<T>>)` — Resets and re-unions an affected component from a neighbor function after edge removal.
    - **API Hints:** Pure Java; design Union-Find so a disconnected subset can be reset and re-unioned cleanly when an edge is removed in Stage 2.
    - **Edge Cases to Watch:** Handle modulo wrap-around cleanly in the Ring Buffer when reading backwards from the head index. In Union-Find, never mutate parent pointers inconsistently when removing an element—rebuild only the affected component.

4. **Step 1.4 — Custom Binary Min-Heap & Weighted Resonance Graph**
    - **What to Build:** Implement a generic Binary Min-Heap with a configurable comparator (sift-up on push, sift-down on pop, $O(1)$ peek). Build the Weighted Resonance Graph on top of adjacency maps storing positive edge weights and tick delays, and implement Dijkstra's shortest-path algorithm using your Min-Heap to find the lowest-cost path from a source Anchor to the closest reachable Receiver matching a target predicate.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.structure.BinaryMinHeap<T>`:
            - `push(T)` — Inserts an element into the heap and sifts it up to restore heap order.
            - `pop()` — Removes and returns the minimum element, sifting down the replacement to restore heap order.
            - `peekMinimum()` — Returns the minimum element without removing it from the heap.
            - `size()` — Returns the current number of elements in the heap.
            - `isEmpty()` — Returns whether the heap contains no elements.
            - `clear()` — Removes all elements from the heap.
        - `me.lenjoy.echoloom.structure.WeightedGraph<T>` (with nested `Edge<T>` holding target vertex, `weight`, `delayTicks` and `PathResult<T>` holding ordered vertex list and `totalCost`):
            - `addVertex(T)` — Registers a new vertex with an empty adjacency map if not already present.
            - `removeVertex(T)` — Removes a vertex and all incident edges connected to it.
            - `putEdge(T, T, double, int)` — Adds or updates an undirected weighted edge with a positive weight and tick delay.
            - `removeEdge(T, T)` — Removes the edge connecting two vertices if present.
            - `hasVertex(T)` — Returns whether the specified vertex exists in the graph.
            - `hasEdge(T, T)` — Returns whether an edge exists between two vertices.
            - `getNeighbors(T)` — Returns the collection of outgoing `Edge<T>` records for a vertex.
            - `getVertices()` — Returns an unmodifiable view of all vertices currently in the graph.
            - `size()` — Returns the number of vertices in the graph.
            - `findShortestPath(T, Predicate<T>)` — Runs Dijkstra's algorithm via `BinaryMinHeap` to find the lowest-cost path to the closest matching target vertex.
        - `me.lenjoy.echoloom.structure.StructureSelfTest` (optional):
            - `runAll()` — Executes automated assertions verifying all five custom data structures and their edge cases.
    - **API Hints:** Pure Java; if using lazy decrease-key in Dijkstra, skip popped entries whose recorded cost is already worse than the best known distance.
    - **Edge Cases to Watch:** Enforce strictly positive edge weights (clamp amplified amethyst edges to a small positive floor) because Dijkstra's algorithm breaks on zero or negative cycles. Always guard against unreachable targets returning an empty path.

- **End-of-Stage Playtest Check:** Start the local server with Gradle `runServer`. Confirm `EchoLoom` enables with zero warnings, the default `config.yml` generates in the plugin data folder, the Tuning Fork is craftable at a crafting table, and an internal self-test routine (triggered via a temporary startup check or `/echoloom selftest`) verifies all 5 data structures—including negative-coordinate Spatial Grid queries, Ring Buffer wrap-around, Union-Find merges/splits, Min-Heap ordering, and
  Dijkstra shortest paths.

---

### Stage 2: World Anchors, Acoustic Links & Dynamic Occlusion

**Stage Objective:** Bring Resonance Anchors into the Minecraft world, form line-of-sight acoustic links with material physics, and dynamically update the graph and clusters whenever blocks change.

1. **Step 2.1 — Anchor Attunement & Lifecycle**
    - **What to Build:** Listen for players sneak-right-clicking eligible blocks (`NOTE_BLOCK`, `BELL`, `TARGET`, `AMETHYST_BLOCK`, `LODESTONE`, `COPPER_BULB`) while holding the Tuning Fork to create or remove an Anchor. Map each Anchor's `BlockKey` to its Anchor object, insert it into the Spatial Hash Grid, add it as a vertex in the Weighted Resonance Graph, and register it in Union-Find. Play an amethyst chime and spawn subtle confirmation particles.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.model.AnchorRole` (enum: `CHIME_EMITTER`, `TOLL_EMITTER`, `BULLSEYE_EMITTER`, `RELAY`, `RECEIVER`):
            - `fromMaterial(Material)` — Maps an eligible Bukkit block `Material` to its corresponding `AnchorRole`, or empty/null if ineligible.
        - `me.lenjoy.echoloom.model.HarmonicAspect` (enum: `KINETIC`, `MENDING`, `WARDING`, `BEACON`):
            - `next()` — Cycles to the next `HarmonicAspect` enum value for GUI aspect selection.
        - `me.lenjoy.echoloom.model.FrequencyBand`:
            - `accepts(int)` — Checks whether a given pulse frequency (0–24) falls within `[min, max]`.
            - `shiftMin(int)` — Adjusts the minimum accepted frequency by a delta, clamped to valid pitch bounds and `max`.
            - `shiftMax(int)` — Adjusts the maximum accepted frequency by a delta, clamped to valid pitch bounds and `min`.
        - `me.lenjoy.echoloom.model.Anchor`:
            - Getters/setters for `id`, `position` (`BlockKey`), `role`, `frequencyBand`, `emitFrequency`, `aspect`, `launchDirection`, `lastEmitTick`, and `pulseHistory` (`RingBuffer<PulseRecord>`) — Provide controlled access and updates to an Anchor's identity, tuning settings, cooldown timestamp, and recent pulse log.
        - `me.lenjoy.echoloom.network.ResonanceNetwork`:
            - `attuneAnchor(Block)` — Creates and registers a new Anchor at the block in the Grid, Graph, and Union-Find, then forms nearby links.
            - `unattuneAnchor(BlockKey)` — Removes an existing Anchor from the Grid, Graph, and Union-Find and rebuilds affected clusters.
            - `getAnchorAt(BlockKey)` — Looks up the registered Anchor at a specific block coordinate, if any.
            - `getAnchorById(int)` — Looks up a registered Anchor by its unique integer ID.
            - `getAllAnchors()` — Returns a collection of all currently attuned Anchors in the network.
        - `me.lenjoy.echoloom.listener.TuningForkListener`:
            - `onPlayerInteract(PlayerInteractEvent)` — Handles main-hand Tuning Fork clicks to attune/unattune blocks, open the Tuner GUI, or toggle link beams.
    - **API Hints:** `Listener`, `EventHandler`, `PlayerInteractEvent`, `Action`, `EquipmentSlot`, `Block#getType`, `World#playSound`, `Sound.BLOCK_AMETHYST_BLOCK_PLACE`, `Sound.BLOCK_AMETHYST_CLUSTER_BREAK`.
    - **Edge Cases to Watch:** `PlayerInteractEvent` fires twice (once for `EquipmentSlot.HAND` and once for `EquipmentSlot.OFF_HAND`)—filter to main hand to avoid instant double-toggle! Cancel the event when attuning so right-clicking a Note Block or Bell with the Tuning Fork doesn't also trigger it.

2. **Step 2.2 — Acoustic Line-of-Sight & Weighted Link Formation**
    - **What to Build:** When an Anchor is created, query the Spatial Hash Grid for all other Anchors in the same world within the max link radius. For each candidate pair, march along the line segment between block centers, checking every intervening block's material: pass air/transparent blocks freely, add light attenuation for glass, subtract a clamped amplification bonus for non-anchor `AMETHYST_BLOCK`s, and immediately reject the link if `Tag.WOOL`, `Tag.WOOL_CARPETS`, or excess solid
      attenuation is encountered. Add valid links as weighted edges in the Graph and union the two Anchors in Union-Find.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.network.AcousticLinkResult` (record holding `connected`, `weight`, `delayTicks`) — Represents the outcome of an acoustic line-of-sight evaluation between two Anchors.
        - `me.lenjoy.echoloom.network.AcousticRaycaster`:
            - `evaluateLink(World, BlockKey, BlockKey)` — Marches the 3D segment between two block centers, computing medium attenuation, travel delay, and occlusion status.
        - `me.lenjoy.echoloom.network.ResonanceNetwork`:
            - `connectNearbyAnchors(Anchor)` — Queries the Spatial Hash Grid around an Anchor and attempts to link it with all in-range peers.
            - `tryLink(Anchor, Anchor)` — Evaluates line-of-sight between two Anchors and adds a Graph edge and Union-Find union if connected.
            - `severLink(int, int)` — Removes an edge between two Anchor IDs from the Graph and triggers cluster updates.
    - **API Hints:** `BlockIterator` or `World#rayTraceBlocks` with `FluidCollisionMode`, `Location#distance`, `Vector`, `Tag.WOOL`, `Tag.WOOL_CARPETS`, `Material.AMETHYST_BLOCK`, `World#isChunkLoaded`.
    - **Edge Cases to Watch:** Before reading any block along the ray, verify its chunk is loaded via `World#isChunkLoaded`—never force-load chunks during link checks. Skip the exact start and end Anchor block coordinates while iterating so an Anchor doesn't occlude its own beam.

3. **Step 2.3 — Dynamic Occlusion & Destruction Invalidation**
    - **What to Build:** Whenever a block is placed, broken, exploded, pushed/pulled by a piston, or otherwise destroyed in the world:
        - If the block *was* an Anchor, remove it from the Grid, Graph, and Union-Find and rebuild affected connected components so split networks become distinct clusters.
        - Regardless of whether the block was an Anchor, query the Spatial Hash Grid around the changed block (within max link radius) and re-evaluate line-of-sight for candidate Anchor pairs whose connecting segment could pass near that block. Add newly unblocked edges, remove newly occluded edges, and run a localized cluster rebuild whenever an edge is removed.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.network.ResonanceNetwork`:
            - `handleBlockChanged(World, BlockKey)` — Responds to a world block change by removing any destroyed Anchor and revalidating nearby links.
            - `handleAnchorDestroyed(BlockKey)` — Removes a destroyed Anchor from all network structures and rebuilds its former neighbors' clusters.
            - `revalidateLinksNear(World, BlockKey)` — Re-evaluates line-of-sight for nearby Anchor pairs around a changed block, adding unblocked or severing occluded edges.
            - `rebuildClustersFor(Collection<Integer>)` — Reconstructs Union-Find components for the given Anchor IDs from current Graph edges after an edge removal.
        - `me.lenjoy.echoloom.listener.WorldOcclusionListener`:
            - `onBlockPlace(BlockPlaceEvent)` — Triggers link revalidation around newly placed blocks that may occlude or amplify beams.
            - `onBlockBreak(BlockBreakEvent)` — Invalidates broken Anchors and revalidates nearby links when a player breaks a block.
            - `onBlockDestroy(BlockDestroyEvent)` — Handles Paper non-player block destruction (e.g., fluids or falling blocks) to update Anchors and links.
            - `onBlockExplode(BlockExplodeEvent)` — Updates Anchors and nearby links for all blocks destroyed in a block-caused explosion.
            - `onEntityExplode(EntityExplodeEvent)` — Updates Anchors and nearby links for all blocks destroyed in an entity explosion.
            - `onPistonExtend(BlockPistonExtendEvent)` — Handles Anchors or occluding blocks shifted forward by an extending piston.
            - `onPistonRetract(BlockPistonRetractEvent)` — Handles Anchors or occluding blocks pulled back by a retracting sticky piston.
    - **API Hints:** `BlockPlaceEvent`, `BlockBreakEvent`, `BlockExplodeEvent`, `EntityExplodeEvent`, `BlockPistonExtendEvent`, `BlockPistonRetractEvent`, `EventPriority` (use `MONITOR` with `ignoreCancelled = true` for post-decision state updates); **(Paper addition)** `com.destroystokyo.paper.event.block.BlockDestroyEvent`.
    - **Edge Cases to Watch:** For `BlockBreakEvent` and `BlockPlaceEvent`, inspect whether the world block state has already updated at the moment the event fires—either schedule a 1-tick deferred revalidation via `BukkitScheduler#runTask` or explicitly treat the breaking block as air during the check! For pistons, remember to handle both the old and new positions of moved blocks.

4. **Step 2.4 — Acoustic Link Visualization**
    - **What to Build:** Allow players holding the Tuning Fork (or toggling link-vision via left-click) to see nearby acoustic links rendered periodically as colored dust particle beams along each edge—tinted by edge attenuation quality (e.g., bright aqua for amplified/clear links, amber for muffled links) and showing distinct colors per cluster ID.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.ui.LinkVisualizer`:
            - `start()` — Starts the periodic Bukkit task that renders link particle beams for inspecting players.
            - `stop()` — Cancels the visualizer task and clears active viewer state.
            - `togglePlayer(UUID)` — Toggles persistent link-vision mode on or off for a player's UUID.
            - `removePlayer(UUID)` — Removes a player's UUID from active visualization tracking (e.g., on disconnect).
            - `renderNearbyLinks(Player)` — Finds all acoustic edges near a player and renders each beam tinted by link quality and cluster.
            - `renderBeam(World, BlockKey, BlockKey, Color, Collection<Player>)` — Spawns sampled dust particles along the segment between two Anchors for the target receivers.
    - **API Hints:** `BukkitScheduler#runTaskTimer`, `World#spawnParticle`, `Particle.DUST`, `Particle.DustOptions`, `Color`; **(Paper addition)** `Particle#builder()` with `ParticleBuilder#color`, `ParticleBuilder#location`, `ParticleBuilder#receivers`, and `ParticleBuilder#spawn`.
    - **Edge Cases to Watch:** Only render edges within a modest view radius of players actively inspecting/holding the Tuning Fork, and sample particles at coarse intervals (e.g., every 0.5–0.75 blocks every 6–10 ticks) to keep client and network load light.

- **End-of-Stage Playtest Check:** Launch `runServer`. Attune a Note Block, an Amethyst Block, and a Lodestone within 24 blocks of each other. Hold the Tuning Fork and verify glowing links appear between them. Place a Wool block in the path of a link—verify the beam disappears immediately and the two sides report separate clusters. Break the Wool block (or push it out of the way with a piston!) and verify the link reforms and clusters merge.

---

### Stage 3: Pulse Engine, Relay Interference & Receiver Aspects

**Stage Objective:** Bring networks to life with time-delayed pulse propagation driven by the Min-Heap scheduler, Ring Buffer interference physics, and playable Receiver effects.

1. **Step 3.1 — Discrete-Event Pulse Scheduler & Stability Throttling**
    - **What to Build:** Create a `PulseScheduler` backed by your custom **Binary Min-Heap** ordered by `arrivalTick`, paired with a single repeating main-thread tick counter (`BukkitScheduler#runTaskTimer` running every 1 tick). Each tick, increment `currentTick`, peek the Min-Heap, and pop/process all pulses with `arrivalTick <= currentTick` up to a configurable per-tick execution cap. Maintain per-cluster active pulse counts and rolling stability (regenerating gradually over time) so
      overloaded clusters throttle new emissions instead of lagging the server.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.model.PulseRecord` (fields `arrivalTick`, `waveId`, `frequency`, `amplitude`, `overdrive`, `consumed`):
            - `markConsumed()` — Flags this pulse record as already fused in constructive interference so it cannot fuse twice.
        - `me.lenjoy.echoloom.model.ScheduledPulse` (fields `arrivalTick`, `waveId`, `targetAnchorId`, `nextAnchorId`, `clusterRootId`, `frequency`, `amplitude`, `overdrive`, `hopCount`, `plannedPath`, `visitedAnchors`) — Carries in-flight pulse state, planned path, and visited-node history inside the scheduler heap.
        - `me.lenjoy.echoloom.model.ClusterStability`:
            - `getStability()` — Returns the cluster's current rolling stability level.
            - `getActivePulses()` — Returns the count of pulses currently in flight within the cluster.
            - `canEmit()` — Checks whether the cluster has enough stability and active-pulse headroom for a new emission.
            - `consumeEmission()` — Deducts emission cost from stability when a new pulse enters the cluster.
            - `incrementActive()` — Increments the active in-flight pulse count when a pulse is scheduled.
            - `decrementActive()` — Decrements the active in-flight pulse count when a pulse arrives or dissipates.
            - `regenerate(double)` — Restores cluster stability over time up to the configured cap.
        - `me.lenjoy.echoloom.simulation.PulseScheduler`:
            - `start()` — Starts the 1-tick repeating Bukkit task that advances the pulse simulation loop.
            - `stop()` — Cancels the repeating simulation task and clears pending queued pulses.
            - `tick()` — Advances `currentTick`, pops due pulses from the `BinaryMinHeap` up to the tick budget, and regenerates cluster stability.
            - `schedule(ScheduledPulse)` — Pushes a future pulse arrival into the Min-Heap ordered by `arrivalTick`.
            - `getCurrentTick()` — Returns the scheduler's current monotonic simulation tick counter.
            - `getClusterStability(int)` — Retrieves or initializes the `ClusterStability` tracker for a cluster root ID.
            - `tryConsumeClusterBudget(int)` — Checks and consumes emission stability for a cluster, returning false if throttled.
    - **API Hints:** `Bukkit#getScheduler`, `BukkitScheduler#runTaskTimer`, `BukkitTask#cancel`.
    - **Edge Cases to Watch:** If the per-tick cap is hit, leave remaining pulses in the heap for the next tick (or shed lowest-amplitude excess pulses if the queue exceeds a hard safety ceiling) to prevent runaway memory growth. Cancel the scheduler task cleanly in `onDisable()`.

2. **Step 3.2 — Emitter Stimulus Listeners**
    - **What to Build:** Wire live Minecraft events to inject pulses into attuned Emitters:
        - `NotePlayEvent` on an attuned `NOTE_BLOCK` -> emits a targeted pulse with frequency from `Note#getId` (0–24).
        - `BellRingEvent` on an attuned `BELL` -> emits a high-amplitude broadcast wave across neighboring links.
        - **(Paper addition)** `io.papermc.paper.event.block.TargetHitEvent` on an attuned `TARGET` -> emits a targeted pulse whose amplitude scales linearly with `TargetHitEvent#getSignalStrength` (1–15).
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.simulation.PulseEngine`:
            - `emitTargeted(Anchor, int, double)` — Computes a frequency-matched Dijkstra path to a reachable Receiver and schedules the first hop.
            - `emitBroadcast(Anchor, int, double)` — Initiates a flood-routed wave across all neighboring links from a Toll Emitter.
            - `isOnCooldown(Anchor)` — Checks whether an Emitter has fired too recently to prevent redstone or volley spam.
        - `me.lenjoy.echoloom.listener.EmitterStimulusListener`:
            - `onNotePlay(NotePlayEvent)` — Emits a targeted pulse at the played note's pitch when an attuned Note Block plays.
            - `onBellRing(BellRingEvent)` — Emits a broadcast pulse when an attuned Bell is rung.
            - `onTargetHit(TargetHitEvent)` — Emits a targeted pulse scaled by arrow hit signal strength when an attuned Target block is struck.
    - **API Hints:** `NotePlayEvent`, `Note#getId`, `BellRingEvent`; **(Paper addition)** `io.papermc.paper.event.block.TargetHitEvent`, `TargetHitEvent#getSignalStrength`.
    - **Edge Cases to Watch:** Enforce a short per-Emitter cooldown (configurable ticks) so redstone clocks spamming a Note Block or rapid arrow volleys cannot flood the cluster. Check Union-Find connectivity before running Dijkstra on targeted emissions—if no compatible Receiver exists in the cluster, give immediate dissonant feedback instead of wasting a graph search.

3. **Step 3.3 — Travelling Pulse Hops & Ring Buffer Interference**
    - **What to Build:** When a pulse is popped at an Anchor:
        - Verify the Anchor still exists and its chunk is loaded.
        - Animate the arriving hop with a directional particle trail and a pitch-shifted sound matching the pulse's frequency (converting note ID 0–24 to Minecraft's 0.5–2.0 sound pitch curve).
        - If the Anchor is an **Acoustic Relay**: inspect its **Fixed-Capacity Ring Buffer** for recent pulses within the interference window from a different wave ID. Resolve **Constructive Interference** (exact pitch or octave match -> fuse into an Overdrive Pulse with boosted amplitude and `Particle.ELECTRIC_SPARK`) or **Destructive Interference** (1–2 semitone dissonance -> cancel both with `Particle.SMOKE` and a low discordant sound). Record the arrival into the Ring Buffer, then schedule
          the next hop(s) into the Min-Heap with `currentTick + edge.delayTicks`.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.simulation.InterferenceOutcome` (enum/result holding `type` (`NONE`, `CONSTRUCTIVE`, `DESTRUCTIVE`) and `resultingAmplitude`) — Encapsulates the physics outcome when an arriving pulse interacts with recent entries at a Relay.
        - `me.lenjoy.echoloom.simulation.InterferenceResolver`:
            - `resolve(Anchor, ScheduledPulse, long)` — Scans a Relay's Ring Buffer within the tick window to detect constructive fusion or destructive cancellation.
        - `me.lenjoy.echoloom.simulation.PulseEngine`:
            - `handlePulseArrival(ScheduledPulse)` — Processes a popped pulse at its target Anchor, resolving Relay interference, triggering Receivers, or forwarding hops.
            - `forwardTargeted(Anchor, ScheduledPulse)` — Schedules the next hop along a targeted pulse's precomputed path after applying amplitude decay.
            - `forwardBroadcast(Anchor, ScheduledPulse)` — Schedules next hops to unvisited neighbors for a broadcast pulse while preventing cycles.
            - `playHopFeedback(World, Anchor, ScheduledPulse)` — Renders directional particles and pitch-matched chime sounds for an arriving pulse hop.
    - **API Hints:** `World#playSound`, `Sound.BLOCK_AMETHYST_BLOCK_CHIME`, `Sound.BLOCK_AMETHYST_BLOCK_RESONATE`, `Particle.NOTE`, `Particle.ELECTRIC_SPARK`, `Particle.SMOKE`, `SoundCategory.BLOCKS`.
    - **Edge Cases to Watch:** When two pulses fuse constructively, mark the earlier pulse entry in the Ring Buffer as consumed so a third pulse doesn't double-fuse with the same already-consumed wave. Enforce a maximum hop count per pulse to guarantee termination even if topology changes mid-flight.

4. **Step 3.4 — Receiver Harmonic Aspects**
    - **What to Build:** When a pulse reaches a **Harmonic Receiver** whose frequency band `[minFreq, maxFreq]` includes the pulse's frequency, record the arrival in the Receiver's Ring Buffer and execute its configured Aspect:
        - **Kinetic:** Push nearby entities/items with `Entity#setVelocity` (plus `Particle.SONIC_BOOM` burst on Overdrive).
        - **Mending:** Heal/apply `PotionEffectType.REGENERATION` to friendly `LivingEntity` targets and advance nearby `Tag.CROPS` blocks whose `BlockData` is `Ageable` (`Ageable#getAge`, `Ageable#setAge`, `Ageable#getMaximumAge`).
        - **Warding:** Damage nearby `Monster` entities (`LivingEntity#damage`) and apply `PotionEffectType.SLOWNESS` + `PotionEffectType.GLOWING`.
        - **Beacon:** Trigger vertical light/spark particles, play a beacon/amethyst chime, and dispatch a harmonic summary ping to nearby inspecting players (and across cluster Anchors on Overdrive).
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.simulation.ReceiverEffectExecutor`:
            - `execute(Anchor, ScheduledPulse)` — Dispatches a frequency-matched pulse arriving at a Receiver to the handler for its configured `HarmonicAspect`.
            - `applyKinetic(Location, Anchor, ScheduledPulse)` — Launches nearby entities and items along the Anchor's launch vector (adding a sonic boom on Overdrive).
            - `applyMending(Location, ScheduledPulse)` — Applies regeneration to friendly living entities and advances growth stages on nearby crops.
            - `applyWarding(Location, ScheduledPulse)` — Damages nearby hostile monsters and applies slowness and glowing effects.
            - `applyBeacon(Location, Anchor, ScheduledPulse)` — Spawns vertical beacon particles, plays a chime, and sends harmonic summary pings to inspecting players.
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
        - `me.lenjoy.echoloom.ui.AnchorTunerHolder` (implements `InventoryHolder`):
            - `getAnchorKey()` — Returns the immutable `BlockKey` of the Anchor being edited in this GUI session.
            - `getInventory()` — Returns the backing 27-slot `Inventory` instance required by `InventoryHolder`.
        - `me.lenjoy.echoloom.ui.AnchorTunerGui`:
            - `open(Player, Anchor)` — Creates a holder-backed inventory populated with Anchor controls and opens it for the player.
            - `refresh(Inventory, Anchor)` — Redraws GUI buttons, cluster metrics, and Ring Buffer pulse log items to reflect current Anchor state.
            - `handleClick(Player, AnchorTunerHolder, int, ClickType)` — Validates the Anchor still exists and applies frequency, aspect, or direction edits from a GUI slot click.
            - `closeAllViewers()` — Safely closes any open Anchor Tuner GUIs across online players (used during plugin shutdown).
        - `me.lenjoy.echoloom.listener.TunerGuiListener`:
            - `onInventoryClick(InventoryClickEvent)` — Cancels all interactions in `AnchorTunerHolder` inventories and delegates valid top-slot clicks to `AnchorTunerGui`.
            - `onInventoryClose(InventoryCloseEvent)` — Cleans up any per-viewer GUI tracking state when a player closes the Tuner inventory.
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
        - `me.lenjoy.echoloom.command.EchoLoomCommand` (implements `CommandExecutor`, `TabCompleter`):
            - `onCommand(...)` — Validates sender permissions and dispatches `/echoloom` subcommands to their respective handlers.
            - `onTabComplete(...)` — Suggests permission-filtered subcommands and player names matching the current typed prefix.
            - `handleGive(...)` — Grants a Harmonic Tuning Fork to the sender or a specified target player.
            - `handleInspect(...)` — Displays detailed network, cluster, and Ring Buffer telemetry for the Anchor the player is targeting.
            - `handleClusters(...)` — Lists all active Resonance Clusters with their node counts, edge counts, and stability percentages.
            - `handleDebug(...)` — Toggles live Dijkstra routing and interference trace messages for the executing player.
            - `handleReload(...)` — Triggers a safe reload of `config.yml` and recalculates loaded link weights.
    - **API Hints:** `CommandExecutor`, `TabCompleter`, `PluginCommand#setExecutor`, `PluginCommand#setTabCompleter`, `CommandSender#hasPermission`, `Player#getTargetBlockExact`.
    - **Edge Cases to Watch:** Guard player-only subcommands when executed from the console (`sender instanceof Player`). Filter tab-completion suggestions by what the sender has permission to run and by current typed prefix.

3. **Step 4.3 — Adventure Components, Action Bars & Cluster BossBar**
    - **What to Build:** Polish all player-facing feedback using targeted Paper additions and Bukkit `BossBar`:
        - Format chat messages, GUI button lore, and Tuning Fork tooltips with Adventure `Component` styling (distinct accent colors per Aspect and interference state).
        - While holding the Tuning Fork near an Anchor or clicking an Anchor, display a concise live action-bar readout (`Audience#sendActionBar`) showing frequency band, cluster size, and link count.
        - Display a Bukkit `BossBar` for players inspecting a cluster showing live **Cluster Stability** (`BossBar#setProgress` from 0.0 to 1.0, changing `BarColor` from green to yellow to red under heavy load) and hide it cleanly when they put away the Tuning Fork or leave the area.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.ui.MessageFormatter`:
            - `formatNoteName(int)` — Converts a numeric pitch ID (0–24) into its human-readable musical note name (e.g., `F#3`).
            - `formatAnchorInfo(Anchor, int, int)` — Builds a styled Adventure `Component` summarizing an Anchor's role, frequency, cluster size, and links.
            - `formatClusterSummary(int, int, double)` — Builds a styled Adventure `Component` displaying a cluster's ID, size, and stability percentage.
        - `me.lenjoy.echoloom.ui.ClusterHudManager`:
            - `start()` — Starts the periodic task that refreshes action bars and stability `BossBar`s for players holding the Tuning Fork.
            - `stop()` — Cancels the HUD update task and removes all players from active `BossBar`s.
            - `updatePlayerHud(Player)` — Updates or hides a player's cluster stability `BossBar` and action bar based on held item and nearby Anchors.
            - `sendAnchorActionBar(Player, Anchor)` — Sends a concise live Adventure action-bar readout for a specific Anchor.
            - `clearPlayer(UUID)` — Detaches a player from any active `BossBar` and removes their HUD tracking state.
            - `clearAll()` — Removes all viewers from every managed `BossBar` and clears HUD tracking maps.
    - **API Hints:** `Bukkit#createBossBar`, `BossBar`, `BarColor`, `BarStyle`; **(Paper addition)** `net.kyori.adventure.text.Component`, `NamedTextColor`, `TextDecoration`, `Audience#sendMessage`, `Audience#sendActionBar`, `Particle#builder()` with `ParticleBuilder#receivers`.
    - **Edge Cases to Watch:** Always remove players from `BossBar` instances when they switch items, log out, or when the plugin disables (`BossBar#removeAll`)—otherwise orphaned BossBars stay stuck on screen.

- **End-of-Stage Playtest Check:** Launch `runServer`. Use `/echoloom` tab completion across all subcommands, tune a Receiver's pitch range and Aspect through the GUI, verify shift-click/hotbar-swap cannot steal GUI items, watch the Ring Buffer log populate as pulses arrive, and verify the live action bar and cluster stability `BossBar` appear and disappear cleanly.

---

### Stage 5: Persistence, Chunk Lifecycle & Server Hardening

**Stage Objective:** Ensure EchoLoom survives restarts, chunk unloads, player disconnects, and adversarial edge cases with zero leaks or console exceptions.

1. **Step 5.1 — YAML Anchor Persistence & Cold-Start Reconstruction**
    - **What to Build:** Save all Anchor records (world UUID, block coordinates, role, tuned frequency band, aspect, kinetic direction) into `anchors.yml` inside `JavaPlugin#getDataFolder` using `YamlConfiguration`. Save on a periodic dirty-flagged autosave timer and unconditionally during `onDisable()`. On `onEnable()`, load saved Anchors back into the Spatial Hash Grid and Union-Find, and rebuild links for Anchors whose chunks are currently loaded (deferring unloaded chunks until they load).
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.storage.AnchorStorage`:
            - `loadAll()` — Reads saved Anchor records from `anchors.yml`, skipping missing worlds or mismatched block types.
            - `saveAll(Collection<Anchor>)` — Serializes all current Anchors and their tuned settings unconditionally to `anchors.yml`.
            - `markDirty()` — Marks persisted Anchor state as modified so the next autosave cycle writes it to disk.
            - `saveIfDirty(Collection<Anchor>)` — Writes `anchors.yml` only if dirty changes are pending, then clears the dirty flag.
            - `startAutosave(Supplier<Collection<Anchor>>)` — Starts a repeating task that periodically calls `saveIfDirty` using the supplied Anchor collection.
            - `stopAutosave()` — Cancels the periodic autosave task on plugin disable.
        - `me.lenjoy.echoloom.network.ResonanceNetwork`:
            - `loadAnchors(Collection<Anchor>)` — Inserts persisted Anchors into the network map, Spatial Hash Grid, Graph vertices, and Union-Find.
            - `rebuildLoadedLinks()` — Forms acoustic edges among loaded Anchors without force-loading any unloaded chunks.
    - **API Hints:** `YamlConfiguration`, `YamlConfiguration#loadConfiguration`, `FileConfiguration#set`, `FileConfiguration#getConfigurationSection`, `JavaPlugin#getDataFolder`, `Bukkit#getWorld`.
    - **Edge Cases to Watch:** Gracefully skip or warn about saved Anchors whose world no longer exists or whose block material changed offline (e.g., removed via WorldEdit while the server was stopped). Never save transient in-flight pulses or derived Graph edges—reconstruct topology from the live world so persisted state never drifts out of sync.

2. **Step 5.2 — Chunk Load/Unload & Player Disconnect Hygiene**
    - **What to Build:** Handle `ChunkLoadEvent` and `ChunkUnloadEvent`:
        - On `ChunkLoadEvent`, validate Anchors located in that chunk (removing stale ones whose blocks no longer match) and establish any missing line-of-sight links to neighboring loaded Anchors using the Spatial Hash Grid.
        - On `ChunkUnloadEvent`, ensure no active particle rendering or link checks touch the unloading chunk (keying chunk-indexed lookups by `Chunk#getChunkKey` if desired).
        - On `PlayerQuitEvent`, remove the player from any active `BossBar`, debug-mode set, link-visualization set, and open GUI tracker.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.listener.LifecycleListener`:
            - `onChunkLoad(ChunkLoadEvent)` — Notifies the network to validate Anchors and form missing links in the newly loaded chunk.
            - `onChunkUnload(ChunkUnloadEvent)` — Marks the unloading chunk inactive so visualizers, raycasters, and pulses avoid touching it.
            - `onPlayerQuit(PlayerQuitEvent)` — Cleans up a disconnecting player from BossBars, visualizers, debug mode, and GUI trackers.
        - `me.lenjoy.echoloom.network.ResonanceNetwork`:
            - `onChunkLoaded(World, long)` — Validates Anchors in the loaded chunk (pruning stale ones) and links them to loaded neighbors.
            - `onChunkUnloading(UUID, long)` — Registers a `(worldId, chunkKey)` pair as unloading so active queries treat it as unloaded immediately.
            - `isChunkActive(UUID, long)` — Checks whether a chunk is loaded and not currently in the middle of unloading.
    - **API Hints:** `ChunkLoadEvent`, `ChunkUnloadEvent`, `Chunk#getChunkKey`, `World#isChunkLoaded`, `PlayerQuitEvent`.
    - **Edge Cases to Watch:** During `ChunkUnloadEvent`, `World#isChunkLoaded` may still report true until the event finishes—treat the event's chunk coordinates as unloading immediately. Never store `Chunk` objects in collections; store `(worldId, chunkKey)` pairs instead.

3. **Step 5.3 — Edge-Case Hardening & Clean Teardown**
    - **What to Build:** Audit and harden all failure modes:
        - Verify `onDisable()` cancels every `BukkitTask`, removes all players from all `BossBar`s, closes any open Tuner GUIs (`Player#closeInventory`), removes the custom recipe, flushes dirty Anchor data to disk, and clears all in-memory structures.
        - Verify piston-pushed Anchors either cancel piston movement of attuned blocks or cleanly detach/relocate them without leaving ghost entries in the Spatial Hash Grid or Graph.
        - Verify `/echoloom reload` safely reloads `config.yml` parameters (like max radius and attenuation weights) and re-evaluates loaded links without duplicating listeners or tasks.
    - **Classes & Methods:**
        - `me.lenjoy.echoloom.EchoLoomPlugin`:
            - `onDisable()` — Performs clean teardown: cancels tasks, closes GUIs, clears BossBars, unregisters recipes, flushes `anchors.yml`, and clears structures.
            - `reloadPlugin()` — Reloads `config.yml` parameters and recalculates loaded acoustic link weights without duplicating tasks or listeners.
        - `me.lenjoy.echoloom.network.ResonanceNetwork`:
            - `recalculateAllLoadedLinks()` — Re-evaluates all edges among loaded Anchors using updated configuration weights and rebuilds clusters.
            - `clear()` — Clears all Anchors, Spatial Hash Grid entries, Graph vertices/edges, and Union-Find sets from memory.
    - **API Hints:** `JavaPlugin#onDisable`, `JavaPlugin#reloadConfig`, `Player#closeInventory`, `Cancellable#setCancelled`.
    - **Edge Cases to Watch:** Avoid `ConcurrentModificationException` when iterating over open GUI viewers or active BossBar players during teardown—iterate over a defensive copy before closing/removing.

- **End-of-Stage Playtest Check:** Build a network spanning at least two chunk borders with tuned Receivers and a Wool shutter. Run `/stop` and restart via `runServer`. Confirm all Anchors, frequency bands, Aspects, and links restore automatically. Fly far away to unload the chunks, return, disconnect while holding the Tuning Fork and while viewing the Tuner GUI, and verify zero exceptions in the server console.
