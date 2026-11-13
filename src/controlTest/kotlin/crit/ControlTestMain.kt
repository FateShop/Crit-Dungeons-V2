package crit

fun main(args: Array<String>) {
    val suite = args.singleOrNull() ?: "all"
    if (suite.startsWith("travel-")) {
        val selected = if (suite == "travel-all") travelSuites.keys else setOf(suite)
        selected.forEach { name ->
            val entry = requireNotNull(travelSuites[name]) { "Unknown travel suite: $name" }
            val type = try { Class.forName("crit.${entry.first}") } catch (e: ClassNotFoundException) {
                error("Required production-backed suite $name is absent: ${entry.first}")
            }
            try { type.getMethod(entry.second).invoke(null) }
            catch (e: java.lang.reflect.InvocationTargetException) { throw e.targetException }
            println("Passed $name")
        }
        return
    }
    require(suite in setOf("all", "session", "leases", "input", "client-adapters", "dev-fixture") || suite.startsWith("map")) { "Unknown test suite: $suite" }
    if (suite == "all" || suite.startsWith("map")) runMapContract(suite)
    if (suite == "all" || suite == "map-layout") runMapLayout()
    if (suite == "all" || suite == "session") runSessionControl()
    if (suite == "all" || suite == "leases") runResourceLeases()
    if (suite == "all" || suite == "input") runInputLifecycle()
    if (suite == "all" || suite == "client-adapters") runClientAdapters()
    if (suite == "all" || suite == "dev-fixture") runDevFixture()
    println("Passed $suite")
}

/** Missing planned suites fail explicitly; 'all' remains the Phase 1 regression set. */
private val travelSuites = linkedMapOf(
    "travel-request" to ("TravelRequestTestKt" to "runTravelRequest"),
    "travel-geometry" to ("RoomConnectivityTestKt" to "runRoomConnectivity"),
    "travel-loadout" to ("LoadoutTestKt" to "runLoadout"),
    "travel-network" to ("MovementNetworkTestKt" to "runMovementNetwork"),
    "travel-executor" to ("MovementExecutorTestKt" to "runMovementExecutor"),
    "travel-timing" to ("TimedRoutePlannerTestKt" to "runTimedRoutePlanner"),
    "travel-learning" to ("RoomLearningTestKt" to "runRoomLearning"),
    "travel-cache" to ("VerifiedSequenceTestKt" to "runVerifiedSequence"),
    "travel-progression" to ("ProgressionTestKt" to "runProgression"),
    "travel-recovery" to ("RecoveryDiagnosticsTestKt" to "runRecoveryDiagnostics"),
    "travel-ui" to ("TravelPresentationTestKt" to "runTravelPresentation"),
    "travel-integration" to ("TravelIntegrationTestKt" to "runTravelIntegration")
)
