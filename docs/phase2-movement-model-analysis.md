# Phase 2 completeness analysis and exact-method handoff

Research owner: `/root/movement_research`, 2026-11-13 America/New_York.
Scope: research only; distinct movement implementation ownership is required.
Status: **No five-method completeness certificate.** The decomposition below
removes an ambiguity in the design, but its unimplemented obligations remain
blocking. All approved requirements and D-01–D-20 remain binding.

## Confirmed cause

The missing item is a complete transition and cost model, not merely a denser
list of landing coordinates. Current production movement code contains request
inspection/contracts, not a walking/jumping/teleport dynamics implementation or
a calibrated five-method timing model. Existing `ModeledCost` is a data contract;
it does not supply those semantics.

A fixed-origin visibility partition solves a smaller problem than the required
mixed-method planner. Walking, jumps and ability sequences can produce
different departure position, velocity, pose, resources and cooldowns. Two
positions with identical outgoing Etherwarp target blocks can have different
future completion costs. Their substitution requires a proof about transitions
**and** cost, not just identical target-block sets.

Concrete falsification: take a clear straight corridor, speed `v > 0`, a walking
goal at coordinate `2`, and departure `x` in `(0,1)`. Direct walking takes
`(2-x)/v`. This value is different for every different `x`. A finite partition
that assigns one fixed edge cost to each position class cannot preserve all
these costs. This refutes that particular fixed-cost position quotient; it is
**not** a proof that every finite representation or exact planner is impossible.
Parameterized edge costs or a symbolic continuous-state relation can retain it.

The earlier off-center ray counterexample remains valid. Corners, block centers
and an arbitrarily fine fixed grid supply no completeness theorem.

The movement implementation owner's independent exact-artifact inspection found
that `InstantTransmissionHelper.predictTeleport` canonicalizes predicted AOTV/
Wither Impact output to block-centered x/z and integer y. This is useful finite
prediction structure; do not describe those camera outputs as arbitrary
continuous points. It does not establish server landing/settling equivalence or
remove noncanonical walking/jumping and actual observed departure states. See
the movement owner's updated `phase2-movement-model.md` for bytecode evidence.

## Separate two proof obligations

1. **Whole-room direct connectivity:** characterize every admissible departure
   and ray yielding each valid destination. A relation may represent infinitely
   many departures without sampling them. Its projected block adjacency and
   degree are summaries; retaining only that summary loses timing information.
2. **Time-optimal mixed-method routes:** compose complete transitions with
   exact modeled costs and resource/interaction state. Visibility alone cannot
   satisfy this obligation. A geometric relation being complete also cannot
   certify room coverage or physical acceptance.

This separation does not permit travel before D-03. It prevents a successful
ray-enumeration test from being mistaken for a five-method model certificate.

## Constructive geometric subproblem

For a **fixed departure origin**, finite known voxel bounds and a straight ray,
the combinatorial voxel traversal has finitely many cases. Split by direction
sign and zero components. The next grid-boundary crossing parameters have the
form `(boundary - originComponent) / directionComponent`. Within a sign case,
their order is determined by cross-multiplied comparisons. Include equality
cases explicitly; face/edge/corner rays cannot be discarded as measure zero.
Clip at the declared range and preserve Noamm's exact endpoint rule. Each ray
crosses each coordinate plane at most once, giving a finite branch-depth bound
derived from room/range bounds. Leaves retain the actual ordered voxel sequence,
surface validity and a witness ray or an exact empty-region result.

This explains why an exact ray-class representation is possible without fixed
point samples. It is not an implementation certificate: real Noamm traversal
uses floating arithmetic, branch/tie rules and its private passability helpers.
A rational idealization must not silently replace that behavior. A production
bridge still invokes Noamm's original traversal on the guarded client thread.
An exact symbolic characterization must account for the actual operations and
ties, or supply a checked refinement argument connecting its predicates to the
original. Testing representative rays cannot prove that correspondence alone.

For variable departures, the same inequalities depend on departure coordinates.
Retain those variables in the relation. Do not choose one position per leaf and
discard its domain; future walking cost varies inside a visibility region.
Slab/support heights, crouched origin, occupancy and all range-boundary cases
belong in that relation. Unloaded geometry is an explicit unknown predicate.

## Conditional exact planning theorem

The following is a sufficient mathematical contract for an alternative to a
finite fixed-point graph. **Its assumptions have not been established here.**

Let `s` include position, velocity, pose/ground state, item selection, mana,
cooldowns, required-key/door/encounter state and model/context identity. Suppose:

- Each of the five movement methods and each necessary interaction has a
  complete, decidable transition relation `R(s, action, s', cost)` over the
  entire permitted state/action domain. Unknown geometry/mechanics is excluded
  from certification, rather than treated as an absent edge.
- Exact composition, existential projection and strict cost comparison of
  these relations are decidable in the chosen representation. Calling them
  “symbolic” does not establish this assumption.
- Every positive-time cycle/action advances modeled time by at least a known
  `delta > 0`, after zero-time bookkeeping has been eliminated or folded into
  a terminating action closure. The closure preserves resource/input ordering.
  This bound comes from the declared execution/timing model; it is not an
  assumed server packet-frequency allowance.
- A feasible modeled route of cost `U` is available, and a minimum is attained
  in the admitted goal/action domain. Strict/open safe regions may otherwise
  have an infimum with no executable minimizer; represent that case explicitly.

Then an improving route has fewer than `U/delta` positive-time actions. A safe
integer depth bound is `ceil(U/delta)` (which may include non-improving cases).
Unroll
the finite action-kind choices to that **data-derived** depth while keeping all
continuous action/state variables symbolic. A sound complete decision procedure
can decide whether any route costs less than an incumbent; a sound exact
optimizer can obtain the attained minimum. This bounds the relevant search
without an arbitrary time/search cutoff or point sampling.

Proof: a route with `n` positive-time actions costs at least `n*delta`. If that
is at least `U`, it cannot improve the incumbent. Every remaining route appears
in one of the finitely many action-kind sequences up to the bound, and the
complete transition relations retain every state/action choice for that
sequence. Exhaustive exact minimization over those relations therefore excludes
every strictly better modeled route. Zero-cost behavior and attainment are
necessary assumptions; omitting them invalidates the conclusion.

Limitations: without an incumbent or a reachability certificate, this argument
does not decide unreachability. A fixed deadline would not repair that. It also
does not close D-03: whole-room connectivity must first be represented completely
independently of the current route's improving-prefix search. Exact floating
operations, nonalgebraic costs, arbitrary dynamics or unbounded resource state
can invalidate the decision-procedure assumptions. No solver dependency,
performance feasibility or exact optimizer is selected/validated by this note.

## Required movement-owner implementation order

1. Specify all five predictive transitions and timing terms explicitly using
   verified intended Noamm functionality. Record which values are measured,
   modeled assumptions, or missing. Include arbitrary observed starting pose
   and velocity after manual input/revival; no forced center departure.
2. Choose an exact representation and demonstrate decidability for those actual
   transitions/costs. Either prove a finite cost-preserving reduction or implement
   the equivalent complete symbolic relation. A restricted macro/action language
   needs proof that omitted actions cannot improve a route; naming all five
   method categories alone does not prove that.
3. Establish complete room bounds/support/clearance/ray relations, including
   off-center, zero direction, tie, slab, rotation and 61-block cases. Check
   independently generated small domains and preserve all unknown regions.
4. Establish predictive ability landing/settling and timing assumptions against
   attributable target-runtime evidence. Camera prediction is not server
   evidence. Validate the original Noamm hypothetical traversal separately.
5. Only issue a domain certificate after the actual rules, implementation,
   independent checks and all required premises agree. Capture progress/cancel
   in bounded batches; preserve no fixed total search deadline. Keep physical
   verification and cache admission separate.

Until steps 1–3 have concrete passing artifacts, Plan 02-02 task 1 remains
incomplete; dependent actuation remains blocked. This is a research decomposition
with unresolved premises, not a completed algorithm or a product decision
to narrow the approved domain.

## Evidence and scope limits

Read the current state/project/requirements, Phase 2 context/research and both
existing movement/targeting evidence documents. Searched the current production
movement package for dynamics/timing implementations; only the existing
`ModeledCost` contract was found. Independently hashed the intended installed
Noamm 1.3.5 26.2 cheat artifact:
`6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.
Read-only JDK 25 `javap -p` confirmed existing `TeleportUtils` and
`EtherwarpHelper` ABI. This inspection did not execute the dependency.

No production code, build configuration, test suite, cache, Mixin or actuator was
changed by this researcher. No target launch, install, server test, physical
verification or completed-feature release is claimed. Historical custom
projects were not inspected. The coordinator owns the debug session/tracking;
other agents' files were preserved.
