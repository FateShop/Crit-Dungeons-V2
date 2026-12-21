package com.github.noamm9.untitled.garden

import java.time.Instant

fun main() {
    val partial=Progress()
    val hub=targets(partial,"Hub",false)
    check(hub.size>1 && partial.visitors.isEmpty())
    check(partial.scan("Visitors’ Logbook","[LOCKED] "+hub.first().name,listOf("Offers Accepted: 0")))
    check(targets(partial,"Hub",false)==hub.take(1))
    check(targets(partial,"Hub",true).size==hub.size)
    partial.visitors[hub.first().name]=Status.NEVER_ACCEPTED
    check(hub.first() !in targets(partial,"Hub",false))
    val lines=gardenLines(partial,"Hub") { true }
    check(lines.first()=="Here: Hub" && lines[1].startsWith("Next: Check"))
    val islands=catalog.visitors.map { it.island }.distinct()
    check(islands.all { island -> lines.count { it.startsWith("$island · ") }==1 })
    check(hudFactor(150f,240,30)*330<=201)
    check(checklist(partial,"Hub",targets(partial,"Hub",false))[1].startsWith("Verify:"))
    check(plantingLines(partial,Layout(listOf("Wheat","Wheat"),"")).contains("Wheat ×2"))
    check(upgradeLines(partial,0,true).first()=="Pest Farming · Max")
    val book=BookScan()
    val sample=catalog.visitors.first()
    repeat(3) { book.record("Visitors (1/3)",setOf(sample.name)) }
    check(book.names.size==1 && "Open p. 2,3" in book.summary(Progress()))
    book.record("Visitors (2/3)",setOf(sample.name))
    book.record("Visitors (3/3)",setOf(sample.name))
    check("Recheck" in book.summary(Progress()))
    val offers=(15L downTo 1L).map { Upgrade(chains.first(),1,2,1,it,1.0) }
    check(cheapest(offers+offers.first().copy(cost=null)).map { it.cost }==(1L..10L).toList())
    check(catalog.visitors.size==149 && catalog.visitors.distinctBy { it.name }.size==149)
    check(catalog.visitors.all { it.pos==null || it.pos.size==3 })
    val p=Progress()
    check(p.scan("Visitor's Logbook (1/5)","Anita",listOf("Locked","Offers Accepted: 0")))
    check(p.visitors["Anita"]==Status.LOCKED)
    check(p.scan("Visitors' Logbook (3/5)","An",listOf("Offers Accepted: 0")))
    check(p.visitors["An"]==Status.NEVER_ACCEPTED && p.visitors.size==2)
    check(p.scan("Visitor’s Logbook","Anita",listOf("Offers Accepted: 2")))
    check(!p.scan("Visitor's Logbook","Anita",listOf("Locked")))
    check(p.visitors["Anita"]==Status.ACCEPTED && Progress().visitors.isEmpty())
    check(p.scan("Mutations","Dustgrain",listOf("Not discovered")))
    check(p.discoveries["Dustgrain"]==false && p.discoveries["Choconut"]==null)
    val layout=mutationPlan(catalog.mutations.first { it.name=="Dustgrain" },setOf(0,1))
    check(layout.cells.size==100 && layout.cells[0]==BLOCKED && TARGET in layout.cells)
    layout.cells.forEachIndexed { i,kind ->
        if(kind==TARGET) check(layout.cells.indices.count { j ->
            kotlin.math.abs(j/10-i/10)<=1 && kotlin.math.abs(j%10-i%10)<=1 && layout.cells[j]=="Wheat"
        }>=2)
    }
    val best=bestPlan("Wheat",setOf(5),0)
    check(best.cells[5]==BLOCKED && best.cells.count { it=="Wheat" }>70)
    p.levels["Fly"]=4
    p.invested["Fly"]=2
    val now=Instant.now()
    val price=mapOf("SHARD_FLY" to Quote(100.0,now))
    val max=upgrades(p,1,true,price,now).first()
    check(max.target==10 && max.need==79 && max.cost==7900L && max.gain==15.0)
    check(upgrades(p,1,false,price,now).first().cost==500L)
    check(upgrades(p,1,true,price,now.plusSeconds(901)).all { it.cost==null })
    p.levels["Fly"]=10
    check(upgrades(p,1,true,price).none { it.chain.name=="Fly" })
    val gear=Progress()
    check(gear.scanArmor("Helmet",listOf("Pesterminator IV")))
    val bookPrices=mapOf("ENCHANTMENT_PESTERMINATOR_4" to Quote(70.0,now),"ENCHANTMENT_PESTERMINATOR_5" to Quote(120.0,now),"PESTHUNTING_GUIDE" to Quote(55.0,now))
    check(upgrades(gear,2,true,bookPrices,now).first().cost==125L)
    check(upgrades(gear,2,false,bookPrices,now).first().cost==70L)
    gear.levels["Pesthunter"]=2
    check(upgrades(gear,2,true,bookPrices,now).first { it.chain.name=="Pesthunter" }.need==300)
    val plans=catalog.mutations.associate { it.name to mutationPlan(it,emptySet()) }
    println("Special-only recipes: "+plans.filter { TARGET !in it.value.cells }.keys)
    println("Dustgrain sites: "+layout.cells.count { it==TARGET })
    println("Garden verified: visitor progression, partial scans, planting, shard totals, stale prices and caps")
}
