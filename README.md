# BypassLoadingScreen (BLS) 1.0.0

Choose the BLS JAR matching your Minecraft Java Edition version. Use Java 21 for 1.21.11 or Java 25 for 26.x. Pick one installation method for each launcher profile.

- **Fabric Loader 0.19.5 or newer** — Put the JAR in the instance's `mods` folder. Fabric API, Iris, Sodium and Distant Horizons are optional.
- **Standard Release or standalone OptiFine** — Starting with build 3, save the matching JAR as `BLS.jar` in the profile's game directory. Open the launcher's installation settings, select Edit → More Options and append `-javaagent:BLS.jar` to the existing JVM arguments. If the launcher uses a different working directory, use a quoted absolute argument such as `"-javaagent:C:\Minecraft\BLS.jar"`. Save and restart Minecraft. To uninstall, remove the argument before moving or deleting the JAR. Only use a trusted BLS download.

A standard profile with the agent enabled runs BLS locally. A completely unmodified client can still accept and load the server pack with Minecraft's usual loading screen. Standalone checks cover stock 1.21.11 and 26.x plus OptiFine 1.21.11 J9 pre1 and 26.3 K3. These are headless checks. Other OptiFine builds and live rendering remain unverified.

## How it works

- BLS replies to a server query on `bypassloadingscreen:present` with an empty message so HaggaMobs can skip its installation reminder. BLS also reports when it is older than the release version queried by HaggaMobs.

- The server offers the pack. Minecraft handles permission, downloads, verification and cache storage. BLS leaves those steps intact.
- After a successful load of one or more server packs with valid SHA-1 hashes, BLS keeps the ordered stack active at the multiplayer menu. This can leave the server's fonts, sounds and textures visible there. Reconnecting to the same server address can reuse it when the order, UUIDs, SHA-1 hashes and Minecraft cache paths all match. The server still receives the success response.
- Retention lasts until the game closes, the server explicitly removes the pack, the player switches server addresses or enters a local world, or the pack is declined or replaced. Servers sharing one selected address can look identical to the client. A retained pack can remain visible if that address stops requesting it. Disable retention if this is undesirable.
- Missing or invalid hashes, incomplete loads and errors fall back to normal handling. A changed pack still needs a reload. Minecraft may check or refill its cache.
- Applying, removing or reordering local packs from Options → Resource Packs uses the crimson bar, including from the title screen. The menu remains visible during the reload. In-game reloads keep gameplay input available. Startup and recovery retain the vanilla splash screen. With RRLS installed, BLS leaves the overlay and input to RRLS. Minecraft and graphics mods may still stall the render thread during asset uploads or shader compilation.

The download progress toast is hidden by default. Approval, failure and chat verification messages are unchanged. Set `hideDownloadToast=false` to show progress notifications. Existing config files can omit this key.

## Using multiple plugins

BLS works on the client with standard Java server resource-pack requests. It has no plugin allowlist and needs no server API, special handshake or particular host. A private mod-specific downloader outside Minecraft's pack system is outside this integration.

- Give each logical pack a unique stable UUID, its own public ZIP URL and its own asset namespace. Never reuse the boss UUID for music. Keep ZIP bytes stable when assets are unchanged.
- Add each pack independently. A plugin that replaces the server's entire selection or removes all packs can displace another plugin's assets. BLS honors explicit removal, priority and consent.
- Send packs in consistent order, together when practical. BLS starts downloads normally and delays the reload decision until 1.5 seconds after the latest request, with a four-second cap from the first request. Minecraft still waits for accepted downloads to finish. Packs arriving after activation, separate approval decisions or plugins that wait for a previous success can require another reload. If the server sends no packs on a later visit, BLS cannot tell whether it will offer them later. Set `retainServerPack=false` to disable retention and reuse.
- Test with both packs, then change just one ZIP, remove one pack, and try declining an offer. Verify both the boss models and the disc sounds in a client.

### Music disc plugin

Copy `examples/DiscPack.java` into the Paper plugin's source tree under `dev/aushaif/discs` or adjust the package. It is a server-side example, separate from the Fabric JAR. The boss plugin already sends its own UUID and filters status events. No changes to that plugin are needed.

1. Publish the final disc ZIP at a separate URL. Create a new `DiscPack(zipPath, directUrl)` off the server thread once per published version. The helper computes the SHA-1 of those exact bytes.
2. Call `pack.offer(player)` on the server thread after the player chooses to download. Minecraft handles client approval and caching.
3. In a `PlayerResourcePackStatusEvent` handler, ignore events unless `DiscPack.owns(event)`. Enable custom playback for that player on `SUCCESSFULLY_LOADED`. Handle repeat success events idempotently and clear per-player readiness on disconnect.
4. Use `DiscPack.remove(player)` only to remove the disc pack. Players without BLS use standard Minecraft loading.

## Settings

After first use edit `config/bypassloadingscreen.properties` in the client instance and restart Minecraft. Each setting works independently.

```properties
retainServerPack=true
compactReload=true
batchWindowMillis=1500
hideDownloadToast=true
```

The batch window applies to server packs only. It adds a short wait even for a single cached pack. Set `batchWindowMillis` between 0 and 4000 milliseconds. Zero disables batching. Existing files without this key use 1500.

## Verification and building

Fabric Loader class transformation checks cover 1.21.11, 26.1, 26.1.1, 26.1.2, 26.2 and 26.3. Additional 26.3 checks used Iris 1.11.7, Sodium 0.9.2 and Distant Horizons 3.3.3 together, using Loader 0.20.1. These checks load the target classes without launching a graphical game. They do not benchmark FPS or verify a live multiplayer session.

Build with Python 3 and a JDK 25 toolchain. The scripts use a local Minecraft launcher installation. Set `MINECRAFT_DIR` for a custom path. Install and run the vanilla 26.3 and Fabric 0.19.5 for 26.3 profiles for libraries. Set `LOADER_PROFILE` to use another installed Fabric profile. Supply each target's vanilla client in its launcher version folder or place it in `CLIENT_DIR/<version>.jar`. For 1.21.11 launch Fabric for that version once to populate the intermediary client in `.fabric/remappedJars`. The 26.3 sources are adapted at build time for earlier client names and input handling.

```sh
python3 build.py 26.3
python3 policy.py
python3 smoke.py 26.3
```

Omit the version from build.py or smoke.py to build or check all six. policy.py tests retention and runs Minecraft's 26.3 server pack manager with simulated downloads and reloads. smoke.py uses isolated game directories under build/. Set MODS to comma-separated JAR name prefixes for additional local compatibility checks.

Before public release, test joining, accepting, leaving, reconnecting, changing pack contents and declining on a live server. Check an in-world resource reload while moving with and without shaders.

## Builds and releases

Pushes to `main` build and test BLS without publishing a release. The Minecraft version stays in the filename and compatibility metadata. The mod version comes from `MOD_VERSION` in `build.py`.

Only publish when explicitly requested. Run **Build BLS** manually on `main`, select **Publish a public GitHub release**, and supply release notes describing the changes and any installation or compatibility requirements. Increment only `BUILD_NUMBER` for subsequent releases. The release tag includes this number so clients can distinguish builds. Change `MOD_VERSION` only on explicit request.
