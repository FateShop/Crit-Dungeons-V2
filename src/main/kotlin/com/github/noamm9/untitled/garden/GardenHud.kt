package com.github.noamm9.untitled.garden

class BookScan {
    val names=mutableSetOf<String>()
    private val pages=mutableSetOf<Int>()
    private var total=0
    private val pagePattern=Regex("""(\d+)\s*(?:/|of)\s*(\d+)""",RegexOption.IGNORE_CASE)
    fun record(title:String,visible:Set<String>) {
        if(visible.isEmpty()) return
        names.addAll(visible)
        val match=pagePattern.find(title) ?: return
        val page=match.groupValues[1].toIntOrNull() ?: return
        val count=match.groupValues[2].toIntOrNull() ?: return
        if(count !in 1..150 || page !in 1..count) return
        if(total!=count) pages.clear()
        total=count
        pages.add(page)
    }
    fun summary(p:Progress):String {
        val missing=catalog.visitors.filter { it.name !in names || (p.visitors[it.name]?:Status.UNKNOWN)==Status.UNKNOWN }
        val left=(1..total).filterNot(pages::contains)
        val action=when {
            left.isNotEmpty()->"Open p. "+left.take(8).joinToString(",")+if(left.size>8)"…" else ""
            missing.isEmpty()->"Catalog complete"
            total==0 -> "Check all pages · "+missing.first().name
            else -> "Recheck "+missing.first().name
        }
        return "Logbook "+names.size+"/"+catalog.visitors.size+" seen · "+missing.size+" unresolved · "+action
    }
}

fun cheapest(items:List<Upgrade>)=items.filter { it.level!=null && it.cost!=null && it.target!=null }
    .sortedBy { it.cost }.take(10)

fun gardenLines(p:Progress,current:String,eligible:(Visitor)->Boolean)=buildList {
    val remaining=catalog.visitors.groupBy { it.island }.map { (key,rows) ->
        val locked=rows.filter { p.visitors[it.name]==Status.LOCKED }
        val unknown=rows.count { (p.visitors[it.name]?:Status.UNKNOWN)==Status.UNKNOWN }
        Triple(key,locked.count { it.pos!=null && eligible(it) },listOfNotNull(
            locked.size.takeIf { it>0 }?.let { "$it locked" }, unknown.takeIf { it>0 }?.let { "$it unknown" }
        ).joinToString(", "))
    }.filter { it.third.isNotEmpty() }.sortedByDescending { it.second }
    val next=remaining.firstOrNull { it.first!=current && it.second>0 }?.first
    val verify=remaining.firstOrNull { row -> row.first!=current && targets(p,row.first,false).isNotEmpty() }?.first
    add("Here: $current")
    add("Next: "+(next ?: verify?.let { "Check $it" } ?: if(remaining.isEmpty()) "Done" else "Check guide"))
    if(remaining.isNotEmpty()) {
        remaining.forEach { add(it.first+" · "+it.third) }
    }
}

fun upgradeLines(p:Progress,goal:Int,max:Boolean)=buildList {
    add(goals[goal]+if(max)" · Max" else " · Next level")
    val items=upgrades(p,goal,max,Market.prices)
    cheapest(items).forEach { add(it.chain.name+" → "+it.target+" · "+ "%,d".format(it.cost)+"c") }
    if(items.isEmpty()) add("All supported upgrades maxed")
    else if(items.any { it.cost==null }) add("Unpriced / unconfirmed in guide")
}

private val gate=Regex("""Garden [IVX]+ \((\d+)\)""")
fun eligibleVisitor(v:Visitor,p:Progress):Boolean {
    val level=gate.find(v.requirement)?.groupValues?.get(1)?.toIntOrNull()
    return v.pos!=null && v.requirement.isNotBlank() && (p.gardenLevel==0 || level==null || p.gardenLevel>=level)
}
fun targets(p:Progress,island:String,includeUnknown:Boolean):List<Visitor> {
    val candidates=catalog.visitors.filter { it.island==island && eligibleVisitor(it,p) }
    val locked=candidates.filter { p.visitors[it.name]==Status.LOCKED }
    if(locked.isNotEmpty() && !includeUnknown) return locked
    return locked+candidates.filter { (p.visitors[it.name]?:Status.UNKNOWN)==Status.UNKNOWN }
}
fun hudFactor(percent:Float,height:Int,count:Int)=minOf(percent/100f,(height-40).coerceAtLeast(1)/(11f*count.coerceAtLeast(1)))

fun checklist(p:Progress,here:String,targets:List<Visitor>)=buildList {
    add("$here · NPCs")
    if(targets.isEmpty()) {
        val local=catalog.visitors.filter { it.island==here }
        add(when {
            local.isEmpty() -> "No catalog entries"
            local.all { (p.visitors[it.name]?:Status.UNKNOWN)>=Status.UNLOCKED } -> "Unlocks confirmed"
            else -> "Check level / location in guide"
        })
    }
    targets.take(3).forEach { v ->
        add((if(p.visitors[v.name]==Status.LOCKED) "Unlock: " else "Verify: ")+v.name)
        addAll(v.requirement.chunked(32).take(3))
    }
    if(targets.size>3) add("+${targets.size-3} more · Visitor guide")
}

fun plantingLines(p:Progress,layout:Layout)=buildList {
    add("Plot ${p.plot} · "+if(p.best) "PB "+p.crop else p.selected)
    if(!p.best) add(when(p.discoveries[p.selected]) {
        true -> "Discovered"
        false -> "Undiscovered"
        null -> "Discovery unknown"
    })
    if(!p.blueprint) add("Check Carpenter blueprint")
    if(p.anchors[p.plot]==null) add("Set NW soil anchor")
    layout.cells.filter { it!=FREE }.groupingBy { it }.eachCount().forEach { (key,n)->add("$key ×$n") }
    addAll(layout.note.chunked(32))
}

