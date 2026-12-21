# TwizKit

**An all-in-one client mod that works on new snapshots the day they come out.**

TwizKit bundles the features of about fifteen popular client mods into one jar that needs **only Fabric Loader**: no Fabric API and no other libraries. When a new snapshot drops, there's nothing else to wait for.

If a new Minecraft version changes something one of TwizKit's features relies on, that feature **switches itself off instead of crashing your game**, and chat tells you which features are off. Everything else keeps working.

Open the settings with **J**, from Mod Menu, or with the TwizKit button in Options. Every feature can be turned off.

---

## Features

### 🎨 Visuals
- **Fullbright** toggle that also works with shader packs
- Remove the Warden's **darkness** effect
- **Fog** controls: terrain, liquid and blindness fog
- **FOV** slider past 110
- **Block outline**: rainbow, a colour of your choice or a versatile mode, with and without shaders
- Lower **fire, shield and totem** in first person; turn off the pumpkin and Elder Guardian overlays

### 📊 HUD
- **Info overlay**: coordinates, nether/overworld coordinates, direction, FPS, ping, biome, light, speed, chunk, world time and clock
- **Armor HUD** with durability
- **Crosshair indicator** that shows when you're aiming at a mob
- **Look-at info**: what block or mob you're looking at, the right tool, mob health, villager jobs, horse stats and more
- Move boss bars, effect icons and subtitles, and **drag everything where you want it** in the HUD editor

### 🍗 Food (AppleSkin-style)
- Saturation and exhaustion on the hunger bar
- Preview of the hunger and health you'll get from the food you're holding
- Food values in tooltips and on F3
- Uses your resource pack's AppleSkin textures when it has them

### ⚔️ Tools and inventory
- **Durability guard**: stops you using a diamond or netherite tool that's about to break (hold Left Alt to override)
- **Slot lock**: lock items so they can't be dropped or moved (N over a slot)
- **Recipe viewer**: search any item next to your inventory and see how to craft, smelt, smith or brew it (vanilla recipes)

### 🗺️ Minimap, waypoints and zoom
- **Surface minimap** in vanilla map colours: round or square, north-up or turning with you, with your waypoints on it. No caves, no mobs, so it's fine on any server
- **World map (M)** that remembers everywhere you explore: drag to move, scroll to zoom, right-click to add a waypoint. **Imports your Xaero World Map** so nothing you've explored is lost
- **Waypoints** with in-world markers and a list, plus an automatic **death waypoint**
- **Zoom** with smooth animation, scroll to zoom further, and a second zoom level

### 💬 Chat
- **Timestamps**, repeated messages **stacked** as (x3), up to 5000 messages of history, and chat **kept when you leave** a server
- **Search** chat (Find button or Ctrl+F) and **right-click to copy** a message
- **Text formatter** (Aa button): solid colours or **gradients**, a colour picker and presets, bold/italic/underline/strikethrough/magic, **fancy letters** (ᴛɪɴʏ ᴄᴀᴘꜱ, ⓒⓘⓡⓒⓛⓔⓓ, 𝓼𝓬𝓻𝓲𝓹𝓽, 𝖋𝖗𝖆𝖐𝖙𝖚𝖗...), Minecraft's own fonts and a symbol picker

### 🧭 Server helpers
- **Find Item (H)**: TwizKit remembers what's in every chest, barrel, shulker box and your ender chest when you open them. Search for an item and a marker shows you which chest it's in
- **Restart countdown**: spots restart warnings in chat and counts down on screen, so a restart never catches you mid-flight
- **Tabbed-out alerts**: while Minecraft is in the background, your taskbar flashes and Windows notifies you if you take damage, get low on health, are mentioned in chat or the server is about to restart

### 🔊 Sound
- A **volume slider for every mob and world sound**, with search

### 📸 Screenshots
- F2 preview card, **copy to clipboard**, a gallery, a viewer and cropping

### 🌐 Loading and servers
- **Animated loading screens** instead of the Mojang logo, each with its own look
- **Live server list**: servers are re-checked every few seconds, with a pop-up and a ding when one comes back online after a restart

---

## Good to know

- **Server rules:** some servers don't allow fullbright, removing darkness or look-at info. Check the rules of the server you play on and turn off anything that isn't allowed. TwizKit never automates gameplay.
- **Text formatter:** it writes tags like `<gradient:#FF512F:#F9D423>text</gradient>`. These only work on servers that support that tag format (for example servers using Placeholder API or MiniMessage). Fancy letters work everywhere; Minecraft's fonts only show for others if the server allows the font tag.
- **Mod Menu** is supported but not required.

## Default keys

| Key | Action |
| --- | --- |
| J | Open settings |
| Right Ctrl | Fullbright |
| C | Zoom |
| F6 | Second zoom level |
| N | Lock or unlock a slot |
| Left Alt | Override the durability guard |
| B | Add a waypoint |
| U | Waypoint list |
| F7 | Screenshot gallery |
| H | Find an item in your chests |
| M | World map |
| Z | Minimap zoom |
| Left Shift | More look-at details |
| Ctrl+F (in chat) | Search chat |

All keys can be changed under TwizKit in Controls.

---

## Thanks

TwizKit's code is written from scratch, but many of its features are modelled on these mods. Go and support them:
[AppleSkin](https://modrinth.com/mod/appleskin) (food display, public domain logic) · [Euphoria Patches](https://modrinth.com/mod/euphoria-patches) (outline colours) · [Crosshair Indicator](https://modrinth.com/mod/crosshair-indicator) · [Bactromod](https://modrinth.com/mod/bactromod) · [Full Brightness Toggle](https://modrinth.com/mod/fullbrightness-toggle) · [FOV Unbound](https://modrinth.com/mod/fov-unbound) · [Zoomify](https://modrinth.com/mod/zoomify) · [uku's Armor HUD](https://modrinth.com/mod/ukus-armor-hud) · [JEI](https://modrinth.com/mod/jei) · [Jade](https://modrinth.com/mod/jade) · [Xaero's Minimap](https://modrinth.com/mod/xaeros-minimap) · [Essential](https://modrinth.com/mod/essential) · [Vanilla Tweaks](https://vanillatweaks.net) · [Sodium](https://modrinth.com/mod/sodium)

Not affiliated with any of these mods, Mojang or Microsoft.

Source code and issues: [GitHub](https://github.com/Twizxlxr/twizkit)
