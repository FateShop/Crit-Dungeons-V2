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

fun gardenLines(p:Progress,current:String,goal:Int,max:Boolean,eligible:(Visitor)->Boolean)=buildList {
    val remaining=catalog.visitors.groupBy { it.island }.map { (key,rows) ->
        val locked=rows.filter { p.visitors[it.name]==Status.LOCKED }
        val unknown=rows.count { (p.visitors[it.name]?:Status.UNKNOWN)==Status.UNKNOWN }
        Triple(key,locked.count { it.pos!=null && eligible(it) },listOfNotNull(
            locked.size.takeIf { it>0 }?.toString(), unknown.takeIf { it>0 }?.let { "$it?" }
        ).joinToString("+"))
    }.filter { it.third.isNotEmpty() }.sortedByDescending { it.second }
    val next=remaining.firstOrNull { it.first!=current && it.second>0 }?.first
    add("Here $current · Next "+(next ?: if(remaining.isEmpty()) "Done" else "Check guide"))
    if(remaining.isNotEmpty()) {
        add("Locked + ? unscanned")
        remaining.chunked(2).forEach { pair -> add(pair.joinToString("  ") { it.first+" "+it.third }) }
    }
    add(goals[goal]+if(max)" · Max" else " · Next level")
    val items=upgrades(p,goal,max,Market.prices)
    cheapest(items).forEach { add(it.chain.name+" → "+it.target+" · "+ "%,d".format(it.cost)+"c") }
    if(items.isEmpty()) add("All supported upgrades maxed")
    else if(items.any { it.cost==null }) add("Unpriced / unconfirmed in guide")
}
