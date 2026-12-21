# Automation server warning guard

Etherwarp uses now share a client-wide pacer: at least 300 ms between uses and at most eight uses in a rolling five-second window. Starting or finishing a route does not reset it. It resets for a new network connection. Predictive execution allows only one unconfirmed hop at a time. This supersedes earlier same-tick chaining behavior.

These values are conservative local heuristics, not published Hypixel limits or a guarantee of acceptance. Existing packet budgets and landing validation remain active.

A server modification warning, packet-rate warning, or connection kick message immediately latches new addon actions off and cancels Crits automation. World changes do not clear the stop. Required protocol replies remain unaffected. Diagnostics distinguish modification warnings, explicit rate warnings, and generic kicks.

- `/crit safety`: show the warning stop status.
- `/crit safety reset`: explicitly clear the stop; no task restarts automatically.

Verification: executable regression checks cover spacing, rolling-window boundaries, route-shared history, pending-hop admission, warning matching and reset behavior. Local checks cannot prove server acceptance; live gameplay has not been tested for this change.
