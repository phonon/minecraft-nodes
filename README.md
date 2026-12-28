# Minecraft nodes plugin
![Nodes map screenshot](docs/src/images/nodes_map_example.jpg)
Map painting but in block game. Contains server plugin and nodes dynmap viewer/editor extension.

**Documentation:** <https://nodes.soy>  
**Editor:** <https://editor.nodes.soy/earth.html>  
**Nodes in action (by Jonathan):** <https://www.youtube.com/watch?v=RVtcc010FpM>



# Repo structure
```
minecraft-nodes/
 ├─ docs/                 - Documentation source
 ├─ dynmap/               - Dynmap editor/viewer
 ├─ nodes/                - Dynmap editor/viewer
 |   └─ lib/              - Libs that had to be split out
 |       └─ block_edit/   - Fast block editing lib
 ├─ ports/                - Nodes ports plugin
 └─ scripts/              - Utility scripts
```



# Build
This repository contains the following separate projects:
1.  Nodes main server plugin (root directory)
2.  Dynmap viewer/editor
3.  Plugin documentation
4.  Ports plugin



## 1. Building main server plugin
Requirements:
- Java JDK 21 (current plugin target java version)

Paper API is resolved from Maven (repo.papermc.io), so no
BuildTools or Spigot jar is required.

The build targets Minecraft 1.21 by default. Any Paper version
can be targeted via `mcVersion` (and optionally `paperVersion`):

```
./gradlew build -P 1.21                    # default, paper-api 1.21.4-R0.1-SNAPSHOT
./gradlew build                            # same as above
./gradlew build -P mcVersion=26.2          # paper-api 26.2-R0.1-SNAPSHOT
./gradlew build -P mcVersion=1.21.4 -P paperVersion=1.21.4-R0.1-SNAPSHOT
./gradlew build -P 1.16                    # legacy 1.16.5 shortcut
./gradlew build -P 1.18                    # legacy 1.18.1 shortcut
```

There is no version whitelist — any Paper API version on
repo.papermc.io can be built.

### 1. Build final plugin `nodes.jar`:
Go inside `nodes/` and run
```
./gradlew build -P 1.21
```
Built `.jar` will appear in `build/libs/nodes.jar`.


### 6. *(Optional)* Build final plugin without `kotlin`:
By default the build process shadows kotlin runtime dependency
into the `nodes.jar` so that it can be used as a standalone plugin.
In situations where `kotlin` runtime is shared across plugins,
this will build `nodes` without kotlin:
```
./gradlew build -P 1.21 -P no-kotlin
```
Nodes instead has a soft dependency on any plugin named `kotlin`.
This is intended for use with this kotlin runtime plugin:
https://github.com/phonon/minecraft-kotlin

-----------------------------------------------------------

## 2. Building dynmap viewer/editor
*See internal folder `dynmap/README.md` for more details*

Requirements:
- node.js
- Rust

-----------------------------------------------------------

## 3. Building plugin documentation
### Generating main plugin documentation
*See `docs/README.md`*

Requirements:
- Rust

### Generating nodes commands documentation
Requirements:
- Python 3

This script reads in documentation comments from in-game command
files in `src/main/kotlin/phonon/nodes/commands/*` and generates
documentation for in-game commands:
```
python scripts/generate_commands_docs.py
```
Run this in the git root directory every time in-game commands
are edited in `nodes/` source before re-building documentation site.

-----------------------------------------------------------

## 4. Building ports plugin
Requirements:
- Java JDK 21 (current plugin target java version)

### 1. Build main `nodes` plugin first (follow steps above).
Make sure there is the nodes output `.jar` at path
```
nodes/build/libs/nodes.jar
```

### 2. Build ports plugin `nodes-ports.jar`:
Go inside `ports/` and run
```
./gradlew build -P 1.21
```
Built `.jar` will appear in `build/libs/nodes-ports-1.21-0.0.9.jar`.
The ports build uses the same `mcVersion`/`paperVersion` properties
as the main plugin. Build both for the same Minecraft version.



# Issues/Todo
See [TODO.md](./TODO.md) for current high-level todo list.



# License
Licensed under [GNU GPLv3](https://www.gnu.org/licenses/gpl-3.0.en.html).
See [LICENSE.md](./LICENSE.md).



# Acknowledgements
Special thanks to early contributors:
- **Jonathan**: coding + map painting
- **Doneions**: coding + testing + lole