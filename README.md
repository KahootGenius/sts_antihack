# STS_antihack

STS_antihack is a dual-component anti-cheat system for Minecraft 1.21.4, consisting of a Fabric client-side mod and a Purpur/Spigot server-side plugin. It scans the client's game directory for known cheat clients and reports findings to the server upon joining.

## Features

### Client-Side (Fabric Mod)
- **Automated Scanning**: Scans the game directory (mods, configs, logs, resourcepacks, etc.) for traces of known cheat clients (e.g., Wurst, Meteor, Aristois).
- **Asynchronous Processing**: Runs the scan in a background thread to prevent game freeze during startup.
- **Deep Inspection**: Checks filenames and file contents (for small text files and compressed logs).
- **Automatic Reporting**: When joining a multiplayer server, if cheats are detected:
  - Sends a summary message in chat.
  - Transmits a detailed JSON report to the server via a secure plugin channel.

### Server-Side (Purpur Plugin)
- **Report Listener**: Listens for the `sts_antihack:report` custom payload channel.
- **Admin Notifications**: Alerts online admins (with `antihack.notify` permission) when a player joins with detected cheats.

## Installation

### Prerequisites
- Java 21 or higher
- Gradle

### Building the Project
1. Clone the repository.
2. Run the build command:
   ```bash
   ./gradlew build
   ```
3. Artifacts will be generated in:
   - Client Mod: `build/libs/sts_antihack-1.0.0.jar`
   - Server Plugin: `purpur-plugin/build/libs/purpur-plugin-1.0.0.jar`

### Setup
1. **Client**: Drop the `sts_antihack-1.0.0.jar` into your Minecraft `mods` folder (requires Fabric Loader).
2. **Server**: Drop the `purpur-plugin-1.0.0.jar` into your server's `plugins` folder.

## Technical Details

### Detection Logic
The `BlacklistScanner` checks against a hardcoded list of known cheat signatures. It scans:
- Filenames in `mods/`, `config/`, `resourcepacks/`, `shaderpacks/`, etc.
- Contents of text files (`.txt`, `.json`, `.cfg`, `.ini`, `.log`) smaller than 2MB.
- Contents of GZIP compressed logs (`.log.gz`).

### Network Protocol
The mod communicates with the server using the `sts_antihack:report` channel.
- **Payload**: A custom packet containing a JSON string.
- **JSON Structure**:
  ```json
  {
    "gameDir": "/path/to/game",
    "filesScanned": 123,
    "detections": {
      "wurst": ["/path/to/Wurst-Client.jar", "/path/to/wurst_options.txt"],
      "meteor": ["/path/to/meteor-client.jar"]
    }
  }
  ```

## Disclaimer
This mod scans files within the user's game directory. While it only looks for specific cheat signatures, users should be informed that their file names and specific file contents (logs/configs) are being analyzed locally and reported to the server if matches are found.
