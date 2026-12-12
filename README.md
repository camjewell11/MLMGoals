# Motherlode Mine Goals

A RuneLite plugin that predicts how many more Motherlode Mine sacks it'll take to reach a Mining
level goal, or to afford the Prospector Percy rewards and upgrades you're saving golden nuggets for.

Sibling of [Guardians of the Rift Goals](../GotRGoals) and
[Mage Training Arena Goals](../MageTrainingArenaGoals), with the same overlay layout.

## How it works

Everything is off by default. Turn on **Track level goal** for the level overlay, tick a reward for
the nugget overlay, and turn on **Show estimates overlay** for the sacks-remaining overlay.

- **Reward Tracking** (config): checkboxes for everything non-consumable in Prospector Percy's
  Nugget Shop, plus the one-time upgrades. Tick several to track their *combined* nugget cost.
  - Prospector helmet (40), jacket (60), legs (50), boots (30)
  - Coal bag (100), Gem bag (100)
  - Upper level access (100, needs 57 Mining), Upper level hopper (50, needs upper level access)
  - Bigger pay-dirt sack (200, 108 to 189 pay-dirt)
  - The soft clay pack and bag full of gems are left out: they're consumables you buy over and over.
- **Owned rewards are skipped**, so you can tick everything and the total only counts what you
  still need. The overlay shows how many it skipped (or *All owned*); turn off **Show owned
  rewards** to hide that. Buying something mid-goal
  takes it out of the total, so the nuggets spent don't show up as lost progress.
  - **Items**: seen in your inventory, worn equipment, or bank (as of the last time you opened
    it). Golden prospector pieces count as the prospector piece, and the gem bag's upgrades
    (gem pouch, satchel, tote, sack, open or closed) count as the gem bag.
  - **Bigger sack**: read from the game (`VarbitID.MOTHERLODE_BIGGERSACK`).
  - **Upper level access**: there's no varbit for it, so it's remembered the first time you're
    seen upstairs (`VarbitID.MOTHERLODE_IN_RESTRICTED_AREA`, which also switches the ladders).
  - **Upper level hopper**: no client-side state at all, so it's remembered the first time pay-dirt
    leaves your inventory while you're upstairs, which only a deposit into that hopper does.
- **Level Goal** (config): a target Mining level (default 0, meaning *your next level*), or an exact
  **Target XP** for anything past 99. Turn off **Show level overlay** to keep the goal only as a
  row in the estimates overlay.
- **Nuggets** are your inventory plus your bank as of the last time you opened it. Nuggets put in
  the deposit box are added to the remembered bank count too, since the deposit box never shows
  the bank. **Use manual total** switches to a typed-in value.
- **Overlays** (150px wide by default, resizable): a **level** overlay with the Mining XP bar, and a
  **reward** overlay with the reward header (icon, name, % complete), a nugget bar and the
  pay-dirt in your sack. The translucent part of the nugget bar is the nuggets your already-mined
  pay-dirt (sack plus inventory) is *expected* to give.
- **Completion Estimates** (second overlay), counted in **sacks**. A sack is one full cycle: fill
  the pay-dirt sack from empty, then search it back down to empty. It's MLM's version of a GotR
  game.
  - **Rewards**: nuggets remaining × 32 = pay-dirt needed (each cleaned pay-dirt has a flat 1/32
    chance of a nugget, per the wiki), minus pay-dirt already in the sack and inventory, divided
    by your **average pay-dirt per sack**.
  - **Level**: XP remaining divided by your **average Mining XP per sack** (mining plus the
    cleaning bonus).
  - Until a sack is recorded, a full sack of your size (108 or 189) stands in, at 60 XP per
    pay-dirt. Values based on that are drawn in gray.
  - **Hover** the estimates overlay to see what the numbers are based on: pay-dirt needed, how
    many sacks are averaged, and their pay-dirt, XP, nuggets and time per sack.
  - **Sacks to average** (default 10) sets how many recent sacks the averages cover. History is
    saved per character, so it survives restarts.
  - Only sacks **watched from empty** count. A sack that was already part-full when you logged in
    or turned the plugin on is left out, and so is one where you left the mine for over 2 minutes.
  - **Show time estimates** adds `(~X h)`. Each sack is timed from when the previous one was
    emptied, so the first inventory counts. If the first pay-dirt takes more than 10 minutes to
    reach the sack, that sack is recorded without a time.
  - **Reset averages** forgets every recorded sack. The config panel can't hold buttons, so it's a
    checkbox that unticks itself.

## Not yet verified in-game

- The sack's pay-dirt count is `VarbitID.MOTHERLODE_SACK_TRANSMIT` and the sack upgrade is
  `VarbitID.MOTHERLODE_BIGGERSACK`. RuneLite's built-in Motherlode plugin uses both, but this plugin
  hasn't been run against them yet.
- Nuggets coming out of the sack are counted from inventory increases within 2 ticks of the sack's
  count dropping, so bank withdrawals aren't mistaken for sack loot. That's only used for the
  "Nuggets / sack" tooltip line, not the estimates. A saved sack with more nuggets than pay-dirt
  (possible in the first version) has its nugget count ignored.
- Upper level detection relies on `MOTHERLODE_IN_RESTRICTED_AREA` being 1 while upstairs. The
  ladders' object definitions switch on it, but it hasn't been watched in-game yet.
- Upper level hopper detection would be fooled by dropping pay-dirt upstairs.

## Running the dev client

```
./gradlew run
```

Follow the [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts)
instructions to log in to the development client.

## License

BSD 2-Clause, see [LICENSE](LICENSE).
