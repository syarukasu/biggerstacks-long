# Bigger Stacks Long

<img src="src/main/resources/BiggerStacksLong.png" width="128" alt="">

[日本語](README_ja.md)

An **unofficial fork** of [Bigger Stacks](https://codeberg.org/PORTB/BiggerStacks) by PORTB for Minecraft Forge 1.20.1.
Upstream allows stacks of up to 1,073,741,823 items; this fork allows up to 9,223,372,036,854,775,807 (`Long.MAX_VALUE`).
Please report problems here, not to PORTB.

## Installing

Replace the Bigger Stacks jar with this one, on the client **and** the server. The mod id is still `biggerstacks`, so
rules, worlds and mods that look for Bigger Stacks keep working. Do not install both.

Going back to upstream is possible, but every stack above 1,073,741,823 is cut down to that number.

## Setting the stack size

`/biggerstacks quicksetup` takes numbers up to 9,223,372,036,854,775,807 and powers such as `2^40`. So does the rules file:

```xml
<rule stacksize="9223372036854775807">
    <condition>stacksize gt 1</condition>
</rule>
```

## What holds how much

`ItemStack.getCount()` is an int that every mod is compiled against, so it cannot return more. A larger stack shows
1,073,741,823 there (the *window*) and keeps the rest beside it; whatever is taken from the window is refilled.

| Where | Per slot |
| --- | --- |
| Player inventory, cursor, ender chest | long |
| Vanilla chests, barrels, shulker boxes, hoppers, dispensers, droppers, furnaces, chest and hopper minecarts, chest boats | long |
| Iron Chests | long |
| Crafting tables, the player's own 2x2 grid, stonecutters | long |
| AE2 interfaces and pattern providers (items they hold), and the amount an interface keeps in stock | long |
| Mekanism: input, output and plain storage slots of machines and factories, with auto-sort | long |
| Containers of other mods built on Forge's `ItemStackHandler`, unless they replace its storing | long, can be turned off |
| Dropped items | a drop keeps its amount; merging on the ground beyond the window is off by default |
| Everything else (anvils, Modular Routers, Mekanism's energy and upgrade slots, ...) | 1,073,741,823, as upstream |

- Pipes and machines move up to 1,073,741,823 items at a time and can fill a slot beyond that.
- AE2 (storage buses, pattern providers) sees the full amount in the storages above and moves long amounts in one step.
- Machines of Mekanism Extras, Evolved Mekanism, Mekanism: More Machine and Astral Mekanism & Energistics work too: their input
  and output slots hold longs, and auto-sort keeps every item even if the slots of a factory with 256 processes hold more than a
  long together.
- Mekanism's bins keep their own capacity per tier, which its config sets.
- A shift click on the output of a crafting table or stonecutter is one calculation, however many ingredients there are.
  Recipes that cannot be calculated stop after 2,304 crafts per click. JEI's shift click on "+" moves all at once, up to 1,073,741,823 per slot.
- A shift click in a crafting terminal of AE2, Mekanism's QIO, Tom's Storage or Integrated Terminals makes up to 1,024 items, as
  they look through the network for each of them.
- Crafting tables work with FastWorkbench, too.
- Shift click, number keys and middle click in the creative inventory give as many items as the rules allow; so do a middle click
  in an ME terminal and JEI's item list in cheat mode.
- Mods that sort inventories do not lose items: what is in the menu is counted before and after a sort, and if the numbers differ
  everything is put back and sorted by this mod instead. Sophisticated Backpacks and Storage are left unsorted if one kind of item
  is more than an int can count.
- With number shortening turned off, counts from 1,000,000 on are still shortened: `1M`.
- AE2 terminals store a long stack from the cursor or by shift click in one go.
- If another mod empties the cursor or a slot of the player after it handled the window only, the rest is given back.
- A mod that copies the contents of its `ItemStackHandler` when its block is broken drops at most the window. If you meet
  one, set `Long stacks in item handlers of other mods` to `false` in `biggerstacks-local.toml` (single player) or
  `biggerstacks-server.toml` (servers).

Also fixed against upstream: transfer rates and other scaled limits overflowed an int when the stack size was above
about 33 million (Refined Storage's stack upgrade fell to 1 item per operation at the maximum). Breaking a Modular Router
dropped its buffer in portions of 10 to 30 items, which are millions of entities for a big stack; it is one entity now.

## For other mods

`portb.biggerstacks.longstack.LongStacks` has `total`, `limit`, `grow`, `shrink` and `split` in longs.
Take items out of a menu slot with `take`, never by changing `slot.getItem()`: some slots only show a copy of what they hold.

## Building

```bash
./gradlew build
```

`./gradlew selftestJar` builds an extra mod that checks the long stacks. On a dedicated server it runs once the server is
up, logs every check and stops the server; on a client it needs a world opened with `--quickPlaySingleplayer` and takes
screenshots. Use it on throwaway worlds only.

## License

GNU LGPL v3, as upstream. See [NOTICE.md](NOTICE.md) for what comes from where.
