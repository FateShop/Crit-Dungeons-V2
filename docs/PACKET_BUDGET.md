# Current packet budget

User-selected policy, November 10, 2026:

| Rolling window | Normal | Urgent | Counted traffic |
| --- | ---: | ---: | --- |
| 1 second | 50 | 50 | Addon action packets; shared allowance |
| 100 ms | 5 | 8 | All observed packets plus queued packets and action reservations |

The second counts packets explicitly sent by Crits Addons: combat, Etherwarp, hotbar switches, interactions, addon commands and container actions. An addon calling a Noamm helper retains addon attribution. Tick-end messages, server ping replies, teleport acknowledgements, native movement and unrelated upstream traffic are excluded from the addon second. They remain visible in diagnostics and contribute to short burst admission.

A logical action can consume multiple packets. A two-packet beam costs two, not one. Urgent actions share the same 50-packet addon second; they only have extra 100 ms burst allowance. There is no 5- or 10-second admission window. Hotbar-to-click tick separation and Etherwarp's existing per-tick exemption remain independent of the rate budget.

Addon actions while the live player is below half health retain urgent burst eligibility even after health recovery hands control back to door travel or another controller. This allows wounded escape packets to use the existing eight-packet burst allowance; it does not bypass the addon second or confirmation checks. Dead/invalid health does not grant urgency.

Nothing in this observer filters protocol replies. It defers an addon action before sending it. It therefore cannot impose a hard ceiling on all actual network traffic or guarantee server acceptance.

Diagnostics distinguish `total_writes_1s`, `addon_writes_1s`, `total_writes_100ms`, `queued`, `queued_addon`, and `reserved`. Queued packet identity retains ownership until the actual channel write; reservations transfer to real addon packets to avoid double counting. Queue entries of equal-looking but different objects remain independent.

Verified locally: 86 traffic-budget checks and 17 source-attribution checks, including a 40 protocol-packets/second simulation with 100 addon packets admitted over ten seconds while retaining burst limits. See `LIVE_M3_TEST_2026-11-10.md` for live outcomes; simulations are not a measured Hypixel threshold.
