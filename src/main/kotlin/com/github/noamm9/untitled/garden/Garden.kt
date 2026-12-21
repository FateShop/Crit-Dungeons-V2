package com.github.noamm9.untitled.garden

import com.google.gson.Gson
import kotlin.math.abs

data class Visitor(val name:String,val requirement:String,val island:String,val location:String,val pos:DoubleArray?,val source:String)
data class Recipe(val name:String,val size:Int,val surface:String,val rule:String)
data class Catalog(val visitors:List<Visitor>,val mutations:List<Recipe>)
val catalog by lazy {
    Recipe::class.java.getResourceAsStream("/garden.json")!!.bufferedReader().use { Gson().fromJson(it,Catalog::class.java) }
}

fun slotLabel(name:String)=name.trim().removePrefix("[LOCKED] ").trimStart { !it.isLetterOrDigit() }.removePrefix("Locked: ").removePrefix("[LOCKED] ").substringBefore(" [").trimEnd()
fun bookVisitor(label:String)=catalog.visitors.firstOrNull { label.equals(it.name,true) }
    ?: catalog.visitors.filter { label.startsWith(it.name+" (",true) }.maxByOrNull { it.name.length }

enum class Status { UNKNOWN, LOCKED, UNLOCKED, NEVER_ACCEPTED, ACCEPTED }
class Progress {
    val visitors=mutableMapOf<String,Status>()
    val discoveries=mutableMapOf<String,Boolean>()
    val levels=mutableMapOf<String,Int>()
    val invested=mutableMapOf<String,Int>()
    val anchors=mutableMapOf<Int,List<Int>>()
    val blocked=mutableMapOf<Int,MutableSet<Int>>()
    var gardenLevel=0
    var blueprint=false
    val openPlots=mutableSetOf<Int>()
    var otherCrops=0
    var selected="Dustgrain"
    var crop="Wheat"
    var plot=1
    var best=false

    fun scanArmor(piece:String,lines:List<String>):Boolean {
        val match=Regex("""\bPesterminator (VI|IV|V|III|II|I|[1-6])\b""").find(lines.joinToString(" ")) ?: return false
        val value=match.groupValues[1]
        val n=value.toIntOrNull() ?: listOf("","I","II","III","IV","V","VI").indexOf(value)
        if(levels[piece]==n) return false
        levels[piece]=n
        return true
    }

    fun scan(title:String,name:String,lines:List<String>):Boolean {
        val lore=lines.joinToString(" ").lowercase().replace("’","\u0027")
        val menu=title.lowercase().replace("’","'").replace("'","")
        val label=slotLabel(name)
        if("greenhouse" in menu || "desk" in menu) {
            val number=Regex("""Greenhouse\s*#?([123])""",RegexOption.IGNORE_CASE).find(label)?.groupValues?.get(1)?.toInt()
            if(number!=null && ("click to visit" in lore || "click to teleport" in lore || "click to manage" in lore)) {
                blueprint=true
                return openPlots.add(number)
            }
        }
        when {
            "visitor" in menu && "logbook" in menu -> {
                val v=bookVisitor(label) ?: return false
                val count=Regex("""(?:offers? accepted|accepted offers?|times accepted|accepted)\s*:?\s*([\d,]+)""").find(lore)?.groupValues?.get(1)?.replace(",","")?.toIntOrNull()
                val state=when {
                    count!=null && count>0 -> Status.ACCEPTED
                    Regex("""\blocked\b|not unlocked|haven't unlocked|not yet unlocked|to unlock|unlock requirements""").containsMatchIn(lore) || "🔒" in name || Regex("""(?i)\blocked\b""").containsMatchIn(name) || "not yet met" in lore || "haven't met" in lore -> Status.LOCKED
                    count==0 || "never accepted" in lore || "haven't accepted" in lore -> Status.NEVER_ACCEPTED
                    "unlocked" in lore || "has visited" in lore -> Status.UNLOCKED
                    else -> return false
                }
                if(state.ordinal <= (visitors[v.name]?:Status.UNKNOWN).ordinal) return false
                visitors[v.name]=state
            }
            "mutat" in menu || "greenhouse" in menu || "analy" in menu -> {
                val m=catalog.mutations.firstOrNull { label.equals(it.name,true) || label.startsWith(it.name+" (",true) } ?: return false
                val found=when {
                    "discovered: no" in lore || "discovered: ✖" in lore -> false
                    "not analyzed" in lore && "discovered" !in lore -> return false
                    Regex("undiscovered|not discovered|haven't discovered|not yet discovered|never discovered|not unlocked|\\blocked\\b").containsMatchIn(lore) -> false
                    Regex("discovered: (yes|✔)|already discovered|you have discovered|analyzed: yes|unlocked|times harvested: [1-9]|^discovered$").containsMatchIn(lore) -> true
                    else -> return false
                }
                if(discoveries[m.name]==true || discoveries[m.name]==found) return false
                discoveries[m.name]=found
            }
            "attribute" in menu || "shard" in menu -> {
                val chain=chains.firstOrNull { label.equals(it.attribute,true) || label.startsWith(it.attribute+" ",true) || label.equals(it.name+" Shard",true) } ?: return false
                val level=Regex("""\b(?:current )?level\s*:?\s*(10|[0-9])\b""").find(lore)?.groupValues?.get(1)?.toIntOrNull() ?: return false
                if(levels[chain.name]==level) return false
                levels[chain.name]=level
            }
            else -> return false
        }
        return true
    }
}

val crops=listOf("Wheat","Carrot","Potato","Pumpkin","Sugar Cane","Melon","Cactus","Cocoa Beans","Red Mushroom","Brown Mushroom","Nether Wart","Sunflower","Moonflower","Wild Rose")
const val TARGET="Leave empty"
const val BLOCKED="Locked"
const val FREE="Unused"
data class Layout(val cells:List<String>,val note:String)
private fun neighbors(i:Int)=listOf(i-1,i+1,i-10,i+10).filter { it in 0..99 && abs(it%10-i%10)<=1 }

// Pack required support rings, sharing matching ingredients. Never overwrite an earlier target.
fun mutationPlan(m:Recipe,blocked:Set<Int>):Layout {
    val cells=MutableList(100){if(it in blocked) BLOCKED else FREE}
    if(m.name=="Lonelily") return Layout(cells.map { if(it==FREE) TARGET else it },"No adjacent crops · "+m.surface)
    val ingredients=m.rule.split(" / ").flatMap { item ->
        val parts=Regex("""(\d+)x? (.+)""").matchEntire(item) ?: return Layout(cells,m.rule)
        List(parts.groupValues[1].toInt()){parts.groupValues[2]}
    }
    if(ingredients.any { "[" in it }) return largeParents(m,cells,ingredients.map { it.substringBefore("[") })
    if(m.size==1 && ingredients.size in 1..4 && "Fire" !in ingredients) return densePlan(m,blocked,ingredients)
    var count=0
    val reserved=mutableSetOf<Int>()
    for(y in 0..10-m.size) for(x in 0..10-m.size) {
        val inside=mutableListOf<Int>()
        val ring=mutableListOf<Int>()
        for(b in y-1..y+m.size) for(a in x-1..x+m.size) {
            if(a !in 0..9 || b !in 0..9) continue
            val index=b*10+a
            if(a in x until x+m.size && b in y until y+m.size) inside+=index else ring+=index
        }
        if(inside.any { cells[it]!=FREE || it in reserved }) continue
        val needed=ingredients.toMutableList()
        val open=ring.filter { cells[it]==FREE && it !in reserved }
        ring.forEach { needed.remove(cells[it]) }
        if(needed.size>open.size) continue
        inside.forEach { cells[it]=TARGET }
        open.zip(needed).forEach { (index,plant)->cells[index]=plant }
        reserved.addAll(ring.filter { cells[it]==FREE })
        count++
    }
    return Layout(cells,"$count sites · "+m.surface+" · "+m.rule)
}

// Candidate yield in units of the chosen crop's base drop. Only the strongest boost applies.
fun bestPlan(crop:String,blocked:Set<Int>,outside:Int):Layout {
    val cells=MutableList(100){if(it in blocked) BLOCKED else crop}
    val boosters=setOf("Red Mushroom","Brown Mushroom","Nether Wart")
    val edges=cells.indices.map(::neighbors)
    fun score():Double {
        val diversity=(outside+cells.filter { it!=BLOCKED }.map { if(it.endsWith("Mushroom")) "Mushroom" else it }.distinct().size).coerceAtMost(10)
        var result=0.0
        for(i in cells.indices) if(cells[i]==crop) {
            val near=edges[i].map { cells[it] }
            val gain=when { near.any { it in boosters } -> .30; "Wheat" in near -> .20; else -> 0.0 }
            val loss=if(crop!="Potato" && crop!="Cocoa Beans" && near.any { it=="Cactus" || it=="Sugar Cane" }) .20 else 0.0
            result+=1+gain-loss
        }
        return result*(1+.025*diversity)
    }
    val baseline=score()
    var best=baseline
    val options=listOf(crop,"Nether Wart","Red Mushroom","Wheat","Carrot","Potato","Pumpkin","Melon","Cocoa Beans","Sunflower","Moonflower")
    for(pass in 0 until 6) {
        var improved=false
        for(i in cells.indices) if(i !in blocked) {
            var chosen=cells[i]
            for(option in options) {
                cells[i]=option
                val s=score()
                if(s>best+1e-7) { best=s; chosen=option; improved=true }
            }
            cells[i]=chosen
        }
        if(!improved) break
    }
    return Layout(cells,"$crop · "+cells.count { it==crop }+" plants · model "+("%.1f".format(best))+" vs "+("%.1f".format(baseline))+" base units")
}
