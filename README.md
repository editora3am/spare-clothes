[README.md](https://github.com/user-attachments/files/36597836/README.md)
# spare clothes

switch skins and capes **in-game**, without leaving your world. pick one in a small window, see it on your character right away, and keep it in sync with the official minecraft launcher.

**repository:** https://github.com/editora3am/spare-clothes-repository

## requirements

- minecraft **26.4.1**
- java **25+**
- fabric loader **>= 0.20.1**
- **fabric api** (any version for 26.4.1)

## how to use

1. drop the `.jar` into your `mods` folder.
2. in-game, press **f10** to open the window (rebindable in options > controls).
3. press **f10** again, or **esc**, to close it.
4. use the arrows at the top to switch tabs: **skins** and **capes**. the arrow of the tab you are on is locked, only the other one works. on skins, `<` is locked and `>` goes to capes. on capes, `>` is locked and `<` goes back to skins.
5. scroll the list with the mouse wheel.
6. click **equip** on the one you want. the icon turns colored and the button locks.
7. **undo** goes back to what was equipped before it.

colored icon = equipped, gray icon = not equipped.

## how it works

**what you see.** every skin and cape found is shown as a small icon with a name. the list is loaded in the background, so the window opens right away and fills in a moment later. it refreshes at most once a minute.

**what equip does.** the mod swaps the texture the game uses for your player. nothing in the game files is changed, and the swap lasts until you undo it or equip something else. the choice is saved in `config/spareclothes.json`, so it is still there next time you open the game.

**what undo does.** each time you equip something, the mod remembers what was equipped just before. undo on that item goes back to it. if nothing was equipped before, it goes back to your normal skin (or to no cape).

**capes.** a cape can be equipped, or you can pick "no cape" by undoing back to it. capes from outside services (optifine, tlauncher) are **locked** when equipped: they can only be removed on their own service, so undo stays disabled.

**other players.** if you play with other people who also have the mod, you see each other's skin and cape changes in real time. the host (lan or dedicated server) needs the mod so changes can be relayed. players without the mod will not see custom swaps.

**slim / wide.** the arm model is detected automatically (from the skin's metadata or its pixels) and applied when you equip.

## skin sources

| source | when it shows up |
|--------|------------------|
| **official launcher** | reads `launcher_custom_skins.json` (the skins you added in the launcher) |
| **default skins** | steve, alex, ari, efe, kai, makena, noor, sunny, zuri (read from the game itself) |
| **tlauncher** | only if tlauncher folders/files are detected |
| **`skins/` folder** | always. place 64x64 (or 64x32) `.png` files in your game folder |

## cape sources

| source | notes |
|--------|-------|
| **mojang account** | every cape your account owns (needs a real, logged-in account) |
| **optifine** | fetched by nickname. locked when equipped |
| **tlauncher** | only if detected. also locked |
| **`capes/` folder** | always. place cape `.png` files (64x32, 46x22 or 22x17, hd multiples also work) |

if **custom skin loader** is installed, your optifine cape is treated as the one the game shows by default. equipping a mojang cape in the mod replaces it right away, and **undo** brings it back.

older versions called the cape folder `capas/`. if it exists and `capes/` does not, the mod renames it for you, so nothing is lost.

## launcher sync (both ways)

this works with a real, logged-in mojang account.

**game to launcher.** when you equip a skin or a mojang cape, the mod also saves it to your mojang account. the launcher shows the same selection the next time it opens, or when you reopen its skins tab. saves wait 1.5 s after your last change, because mojang rate-limits these requests.

**launcher to game.** the mod checks your account every few seconds while the game is running. if you pick another skin or cape in the launcher, the game switches to it by itself. when you open the game, it also follows whatever the launcher had selected.

**no duplicates.** the skin on your account is matched against the skins already in the list, so the mod never adds a second copy of the same skin. if a skin is not in the list yet, the list is refreshed instead.

**things to know.**
- for 15 seconds after the mod saves something to your account, changes coming from the account are ignored. this stops an old value from undoing what you just picked.
- only mojang capes and "no cape" are written to the account. optifine and tlauncher capes stay local.
- the access token is only ever sent to `api.minecraftservices.com`.
- offline / cracked accounts have no valid token, so only the local part works there.
- turn the sync off with `"syncAccount": false` in `config/spareclothes.json`.

## known issues

- **fresh animations**, **just expressions**, and related face/animation packs read the player texture through other mods (entity texture features and entity model features). if the eyes look wrong after swapping a skin, open an issue with your `latest.log`.

## config

- `config/spareclothes.json`: equipped skin and cape, undo history, extra nicknames to look up capes for, `syncAccount`
- `skins/` and `capes/`: local png folders (created automatically)

## build

```bash
./gradlew build
```

jar output: `build/libs/` (use the one without `-sources`)

## license

mit. see the `LICENSE` file.

## credits

creator: editora3am
