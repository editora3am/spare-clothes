# spare clothes

switch skins **in-game**, without leaving your world. put your skin `.png` files in a folder, press **f10**, pick one, and see it on your character right away.

the mod works entirely offline: it only reads files from your own computer. it does not connect to the internet, to mojang, or to your account.

**repository:** https://github.com/editora3am/spare-clothes

## requirements

- minecraft **26.4.1**
- java **25+**
- fabric loader **>= 0.20.1**
- **fabric api** (any version for 26.4.1)

## how to use

1. drop the `.jar` into your `mods` folder.
2. open the game once. the mod creates a `skins` folder inside your game folder.
3. put your skin `.png` files in that `skins` folder (64x64, or the old 64x32 format).
4. in-game, press **f10** to open the window (rebindable in options > controls).
5. scroll the list with the mouse wheel.
6. click **equip** on the skin you want. the icon turns colored and the button locks.
7. **undo** goes back to what was equipped before it.
8. press **f10** again, or **esc**, to close the window.

colored icon = equipped, gray icon = not equipped.

## how it works

**where skins come from.** only the `skins` folder in your game folder. every valid `.png` in it shows up as a small icon (the face of the skin) with the file name as its label. up to 64 skins are listed. the same image never shows up twice. when you open the window, the folder is read again, so a skin you just dropped in appears right away.

**what equip does.** the mod swaps the texture the game uses for your player. nothing in the game files is changed, and the swap lasts until you undo it or equip something else. the choice is saved in `config/spareclothes.json`, so it is still there next time you open the game.

**what undo does.** each time you equip a skin, the mod remembers what was equipped just before. undo on that skin goes back to it. if nothing was equipped before, it goes back to your normal skin.

**capes.** the mod does not touch capes at all. whatever cape the game shows for you stays as it is.

**slim / wide.** the arm model is detected automatically from the skin's pixels and applied when you equip.

**other players.** if you play with other people who also have the mod, you see each other's skin changes in real time. the host (lan or dedicated server) needs the mod so changes can be relayed. players without the mod will not see custom swaps.

## privacy

the mod makes no web requests, never reads your access token, and never talks to your minecraft or microsoft account. the only network traffic it creates is the skin image sent to the server you are playing on (and only if that server also has the mod).

## incompatibilities

- **just expressions** is **not compatible**. with it enabled, the eyes of a skin equipped through the mod show up black. there is no workaround for this right now.

## config

- `config/spareclothes.json`: equipped skin and undo history
- `skins/`: your skin `.png` files (created automatically)

## build

```bash
./gradlew build
```

jar output: `build/libs/` (use the one without `-sources`)

## license

mit. see the `LICENSE` file.

## credits

creator: editora3am
