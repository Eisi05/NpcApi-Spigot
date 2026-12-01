[![](https://jitpack.io/v/Eisi05/NpcApi.svg)](https://jitpack.io/#Eisi05/NpcApi)

[NPC Plugin on SpigotMC](https://www.spigotmc.org/resources/npc-plugin-1-17.87761/)

[NpcApi for PaperMC](https://github.com/Eisi05/NpcApi-Paper)

# NpcAPI

A powerful and easy-to-use NPC (Non-Player Character) API for Minecraft Spigot plugins that allows you to create, manage, and customize NPCs with
advanced features.

## Wiki

See the in-repo wiki pages under:
[📚 Project Wiki](https://github.com/Eisi05/NpcApi-Spigot/wiki)

## Features

- Create custom NPCs with ease
- Customize NPC appearance (skins, glowing effects, etc.)
- Handle click events and interactions
- Play animations and control NPC behavior
- Save and load NPCs persistently
- Show/hide NPCs for specific players
- Comprehensive NPC management system
- Advanced pathfinding with A* and Theta* algorithms
- Entity-specific navigation capabilities (climb, swim, jump, doors)
- AI Goals system for autonomous NPC behavior

## Installation
Choose your preferred installation method based on your project needs:

### Method 1: Plugin Dependency (Recommended)

This method requires [NpcPlugin](https://www.spigotmc.org/resources/npc-plugin-1-17.87761/) to be installed as a separate plugin on the server.

#### Maven
```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>

<dependency>
    <groupId>com.github.Eisi05</groupId>
    <artifactId>NpcApi</artifactId>
    <version>3.6.4</version>
    <scope>provided</scope>
</dependency>
```

#### Gradle
```gradle
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}

dependencies {
    compileOnly 'com.github.Eisi05:NpcApi:3.6.4'
}
```

#### Plugin Configuration
Add NpcPlugin as a dependency in your `plugin.yml`:
```yaml
# Required dependency (hard dependency)
depend: [NpcPlugin]

# Or optional dependency (soft dependency)
soft-depend: [NpcPlugin]
```
---

### Method 2: Shaded Dependency

This method bundles NpcApi directly into your plugin JAR file.

#### Maven
Add the repository and dependency to your `pom.xml`:
```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>

<dependencies>
    <dependency>
        <groupId>com.github.Eisi05</groupId>
        <artifactId>NpcApi</artifactId>
        <version>3.6.4</version>
    </dependency>
</dependencies>
```

#### Gradle
Add the following to your `build.gradle`:
```gradle
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}

dependencies {
    implementation 'com.github.Eisi05:NpcApi:3.6.4'
}
```

#### Plugin Configuration
To enabled/disable the NpcApi add this to your Plugin Main class:
```java

@Override
public void onEnable()
{
    // Initialize NpcAPI with default configuration
    NpcApi.createInstance(this, new NpcConfig());
}

@Override
public void onDisable()
{
    // Properly disable NpcAPI
    NpcApi.disable();
}
```
---

## Usage Examples

### Creating a Basic NPC

```java
// Create a location where the NPC should spawn
Location location = new Location(world, x, y, z);

// Create a new NPC with a name
NPC npc = new NPC(location, WrappedComponent.create("Test"));

// Enable the NPC to make it visible to all players
npc.setEnabled(true);
```

### Customizing NPC Appearance

```java
// Make the NPC glow with a red color
npc.setOption(NpcOption.GLOWING, ChatColor.RED);

// Set a custom skin from a player
npc.setOption(NpcOption.SKIN, NpcSkin.of(Skin.fromPlayer(player)));
```

### Handling Click Events

```java
// Set up a click event handler
npc.setClickEvent(event -> {
    Player player = event.getPlayer();
    NPC clickedNpc = event.getNpc();
    player.sendMessage("You clicked " + clickedNpc.getName().toLegacy());
});
```

### Managing NPC State

```java
npc.save();
npc.setName(NpcName.of(WrappedComponent.create("New Name")));
npc.setLocation(newLocation);
npc.reload();
```

### Advanced NPC Control

```java
npc.playAnimation(/* animation parameters */);
npc.showNPCToPlayer(player);
npc.hideNpcFromPlayer(player);
npc.lookAtPlayer(player);
npc.delete();
npc.walkTo(path, player, walkSpeed, changeRealLocation);
```

### Pathfinding

NpcAPI provides advanced pathfinding with A* and Theta* algorithms, along with entity-specific navigation capabilities.

#### Basic Pathfinding

```java
import de.eisi05.npc.api.pathfinding.Path;
import de.eisi05.npc.api.pathfinding.util.PathfindingUtils;

List<Location> waypoints = List.of(start, mid, end);

// Synchronous pathfinding (simple)
Path path = PathfindingUtils.findPath(
    waypoints,
    50_000,     // maxIterations
    true,       // allowDiagonalMovement
    null        // progressListener
);

// Asynchronous pathfinding (simple)
PathfindingUtils.findPathAsync(waypoints, 50_000, true, (progress) -> {
    // progress updates (0.0 to 1.0)
}).thenAccept(path -> {
    // use the path
});
```

#### Step Height

Set the highest ledge an NPC can walk up without jumping through `NavOptions.stepHeight(...)`. The default is `0.55` blocks.
The calculated `Path` carries this value into `npc.walkTo(...)` and live path validation, including after reversing or saving the path.

```java
import de.eisi05.npc.api.pathfinding.algorithm.AbstractPathfinder.PathfinderFactory;
import de.eisi05.npc.api.pathfinding.movement.NavOptions;

NavOptions options = NavOptions.natural().stepHeight(1.0);
Path path = npc.findPath(PathfindingUtils.builder(waypoints)
    .factory(PathfinderFactory.boundingBox(0.25, options)));
npc.walkTo(path, 0.25, true, result -> { });
```

For manually constructed paths, pass the step height to `new Path(nodes, waypoints, moves, stepHeight)`
(use `null` for unknown move types). `path.getStepHeight()` returns the value. Existing constructors and older saved paths use `0.55`.
Values must be finite; negative values are clamped to zero.

#### Navigation Capabilities

```java
import de.eisi05.npc.api.pathfinding.movement.NavCapabilities;
import org.bukkit.entity.EntityType;

// Get capabilities for an entity type
NavCapabilities caps = NavCapabilities.of(EntityType.PLAYER);

// Check capabilities
boolean canClimb = caps.canClimb();           // Can use ladders/vines
boolean canSwim = caps.canSwim();             // Can swim in water
boolean canGapJump = caps.canGapJump();       // Can jump over gaps
double maxJumpHeight = caps.maxJumpHeight();  // Jump apex in blocks

// Register custom capabilities
NavCapabilities custom = NavCapabilities.DEFAULT
    .maxJumpHeight(3.0)
    .canClimbWalls(true);
NavCapabilities.register(EntityType.VILLAGER, custom);
```

### AI Goals

The AI Goals system allows NPCs to have autonomous behavior with configurable priorities.

#### Adding Goals

```java
import de.eisi05.npc.api.ai.goals.WalkToLocationGoal;
import de.eisi05.npc.api.ai.goals.WanderGoal;
import de.eisi05.npc.api.ai.goals.FollowEntityGoal;
import de.eisi05.npc.api.ai.goals.AttackEntityGoal;

// Walk to a specific location
WalkToLocationGoal walkGoal = new WalkToLocationGoal.Builder(targetLocation)
    .speed(0.4)
    .maxIterations(5000)
    .allowDiagonal(true)
    .build();
npc.addGoal(walkGoal, GoalPriority.HIGH);

// Wander randomly
WanderGoal wanderGoal = new WanderGoal(15, centerLocation);
npc.addGoal(wanderGoal, GoalPriority.MEDIUM);

// Follow an entity
FollowEntityGoal followGoal = new FollowEntityGoal(player.getUniqueId(), 5.0, 2.0, 0.5);
npc.addGoal(followGoal, GoalPriority.HIGH);

// Attack entities
AttackEntityGoal attackGoal = new AttackEntityGoal(
    entity -> entity instanceof Monster,
    15.0,  // attack range
    0.5    // movement speed
);
npc.addGoal(attackGoal, GoalPriority.HIGHEST);
```

#### Goal Priorities

Goals are executed based on priority:
- `ALWAYS` - Always executes
- `HIGHEST` - Highest priority
- `HIGH` - High priority
- `MEDIUM` - Medium priority
- `LOW` - Low priority

## NPC Management

### Getting All NPCs

```java
// Get a list of all available NPCs
List<NPC> allNpcs = NpcManager.getList();
```

### Finding NPCs by UUID

```java
// Get a specific NPC by its UUID
UUID npcUuid = /* your NPC's UUID */;
NPC npc = NpcManager.fromUUID(npcUuid);
```

## API Reference

### NPC Class

| Method                                  | Description                                                                 |
|-----------------------------------------|-----------------------------------------------------------------------------|
| `setOption(NpcOption, Object)`          | Set NPC options like glowing, skin, etc.                                    |
| `setClickEvent(Consumer<ClickEvent>)`   | Set the click event handler                                                 |
| `setEnabled(boolean)`                   | Enable/disable NPC visibility                                               |
| `save()`                                | Save NPC to persistent storage                                              |
| `reload()`                              | Reload NPC data                                                             |
| `setName(NpcName)`                      | Update NPC display name                                                     |
| `setLocation(Location)`                 | Move NPC to new location                                                    |
| `playAnimation(...)`                    | Play NPC animation                                                          |
| `showNPCToPlayer(Player)`               | Show NPC to specific player                                                 |
| `hideNpcFromPlayer(Player)`             | Hide NPC from specific player                                               |
| `lookAtPlayer(Player)`                  | Make NPC look at player                                                     |
| `delete()`                              | Remove NPC permanently                                                      |
| `walkTo(Path, double, boolean, Consumer<Result>, players)` | Let the NPC walk along a path (can be created with PathfindingUtils class)  |

## Requirements

- Java 21+
- Spigot 1.20.6+ (compatible with newer versions)
- Minecraft server with NPC support
