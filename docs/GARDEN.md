# Garden in NoammAddons

Use the Desktop Minecraft 26.2 build with NoammAddons 1.3.8 cheat. Open /na → Garden → Garden Assistant. Enable the feature before scanning. The separate Macro Relaunch entry kept its original crits_macro_relaunch key and behavior. The assistant itself never moves, clicks, buys, plants, accepts offers or sends chat commands.

## On each profile

Run /profileid after joining SkyBlock or changing worlds. The assistant waits for the server's Profile ID message. It keeps observations in memory while waiting and discards unconfirmed observations on world change. Confirmed records use config/crits-addons/garden/<player UUID>_<profile ID>.json. No player data goes to the price service. The host stores display toggles, goal and Max Upgrades Only in its current configuration.

## Visitors

Open each Visitor's Logbook page and let the inventory populate. Reopen after talking to an NPC or accepting an offer. Garden reads visible named slots and positive unlock messages. It never assumes unseen visitors are locked. Locked, unlocked with unknown offer history, never accepted, accepted and unscanned are distinct. Confirmed acceptance wins over an older page. Left or right click the island selector and Garden level to change them. Level zero means unknown. Hover for coordinates and prerequisites. Click the row to open the NPC source. Completion requires all listed island visitors to have confirmed unlock evidence.

Island waypoints and the line from near the bottom of the camera target locked visitors with mapped positions and listed requirements. The level filter excludes higher known gates. Include unscanned NPCs is optional. A waypoint indicates where to find a visitor, not that the NPC is currently spawned or that every quest, event, mayor or prerequisite is available. Unmapped, mobile and generated locations have no fabricated coordinates. No location is assigned to a player-moved Jerry or Sam. Host GoldMine is used for Golemforge and TheBarn for the Farming Islands. Check host island recognition after game updates.

## Planting

Garden 7 and the Carpenter offer unlock the blueprint. Open the Desk, greenhouse management and mutation menus. Recognized unlocked plot actions and explicit discovery text update the profile. Unknown slots require manual confirmation. In Planting planner choose plot 1–3 and click grid squares to mark inaccessible soil. Each plot has its own mask and anchor. Stand on the northwest soil and use Set northwest soil under feet. East is +X, south is +Z. Turn on Planting overlay and Plant names. Hover a cell for the row, column and exact label. The plan assumes one block per cell and a level 10 by 10 footprint.

Use Missing only to cycle confirmed missing recipes. Leave cyan + cells empty for the target. The planner shares nearby support plants, fits large parents as whole footprints and avoids masked soil. Shellfruit, Godseed and Jerryflower show special conditions instead of an invented pattern. Fire, Fermento and Dead Plant are materials or states to supply manually. Check surface, water, maturity and current planting before following the plan. No success probability or inventory sufficiency is guaranteed.

Personal best compares layouts for a selected crop against filling all open cells with that crop. Other types means extra distinct crops on other plots excluding types already counted here. The local search models orthogonal +20% or +30% harvest boosts, harvest loss, immunity and capped crop diversity. It reports relative base-drop units, not guaranteed harvested amounts. It does not simulate Wild Rose propagation, chips, Flora level, mutation drops, growth timing or global optimality. All 14 base planting types are selectable.

## Next Upgrade

Choose Pest Farming, Farming Fortune or Pest Chance in Garden. Scan Attributes or Shards, then verify level inputs. Click an unknown level once for zero. Left increases, right decreases. Adjust Spare for unspent shards only. Edit maxed reveals completed entries for corrections. Level and spare controls are profile specific. Equipped Pesterminator lore can refresh levels. Confirm after changing gear. Pesthunter tiers 0–4 correspond to none, Badge, Ring, Artifact and Relic.

Refresh prices makes one user-initiated anonymous request to [Elite SkyBlockers](https://eliteskyblock.com/) for [Bazaar estimates](https://api.eliteskyblock.com/resources/bazaar). Refresh is limited to once a minute. Quotes older than 15 minutes or missing required materials yield an unknown cost. Costs are estimates at the returned buy price, without order-book depth, tax or slippage. Prices are not persisted. Observe the [Elite API terms](https://eliteskyblock.com/apiterms) before any public distribution.

The supported set comprises ten specific shard chains, four armor slots for Pesterminator and the Pesthunter accessory. This is a scoped ranking, not a full inventory or auction optimizer. Compare currently accessible options and verify prerequisites manually. Pest drops and bonus spawn chance are different stats. Max Upgrades Only subtracts the current cumulative shard threshold and spare quantity once, or compares direct books with equal-tier combinations and adds the final guide. Pesthunter's Phillip path shows remaining pest requirements separately. No price is assigned to kills, unlocks or enchanting levels. Owned loose books and guide items are not inferred.

## Data provenance and verification

The former [official Hypixel wiki](https://wiki.hypixel.net/Garden) redirects to the retirement announcement. Data was checked against the Hypixel SkyBlock Minecraft Wiki, without Fandom. The [Visitors table](https://hypixelskyblock.minecraft.wiki/w/Visitors) supplied 149 named rows including variants, despite the overview mentioning 148. The bundled garden.json stores each linked NPC page and its first applicable infobox location, selecting named emissaries individually. 132 rows have coordinates. Blank requirements are left blank. Event-only, renamed and multi-location NPCs need live confirmation.

- [Greenhouse mechanics](https://hypixelskyblock.minecraft.wiki/w/Greenhouse) and [40 mutation entries](https://hypixelskyblock.minecraft.wiki/w/Mutations) including footprint notes.
- [Shard costs and effects](https://hypixelskyblock.minecraft.wiki/w/Attributes), [Pesterminator](https://hypixelskyblock.minecraft.wiki/w/Pesterminator_Enchantment), [endcap](https://hypixelskyblock.minecraft.wiki/w/A_Beginner%27s_Guide_to_Pesthunting), [Pesthunter tiers](https://hypixelskyblock.minecraft.wiki/w/Pesthunter_Relic) and [bonus chance](https://hypixelskyblock.minecraft.wiki/w/Bonus_Pest_Chance).
- Run gradlew.bat gardenTest and gradlew.bat build. The world-free preview uses gradlew.bat runClient -PcritMenuPreview=true. Live SkyBlock menu wording, server messages, island switching, waypoints and actual planting results require separate testing. Unknown lore stays unconfirmed.

## Text HUD and logbook

Enable Garden text HUD under /na → Garden → Garden Assistant. Drag Garden Overview in the Noamm HUD editor. Text size adjusts from 50 to 150 percent in Garden settings. Menus hide the normal panel. Here is the current island. Next favors another island with the most mapped, level-eligible locked visitors. A question mark marks unscanned counts. An unlocked visitor awaiting a first offer needs no unlock trip.

Confirm levels and refresh prices in Next Upgrade. The HUD follows Goal and Max Upgrades Only and shows up to ten cheapest known coin costs. The guide retains non-coin requirements and corrections.

With Garden Assistant enabled, the logbook has its own readout even with the text HUD off. Distinct named visitors are counted once per scan session (resets on world or profile changes). A page number counts as visited when the title gives a fraction and a visitor appears. Unnumbered menus need manual page checks. Catalog completion requires every catalog name seen and a known status for each. Filters, renamed visitors or server changes can leave unresolved rows.

### Independent panels in 1.3.8

Garden text HUD now controls Garden Overview (route only). Enable NPC checklist HUD, Next Upgrade HUD and Greenhouse HUD separately. Each has its own movable / scalable entry in Noamm's HUD editor. Text size sets the shared baseline with automatic fitting. The old route position may be retained by Noamm. Menus suppress all four panels. The contextual logbook strip remains automatic.

Route lists one island per line. Next prioritizes mapped unlocks on another island, then suggests a verification trip. With no eligible locked NPCs locally, mapped unknowns appear as cyan Verify? markers even with Include unscanned NPCs off. That switch mixes unknowns into confirmed routes. Island waypoints and Nearest visitor line still control world rendering. Check the first three nearby NPCs in the checklist and use Visitor guide for full requirements. Verification targets are suggestions only. Never accepted is already unlocked. /profileid is still required after a world change. The planting panel lists planned cells and known discovery state, without assuming planted blocks.
