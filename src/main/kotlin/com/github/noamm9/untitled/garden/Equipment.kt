package com.github.noamm9.untitled.garden

import java.time.Duration
import java.time.Instant
import kotlin.math.ceil

internal val books=(1..5).map { "ENCHANTMENT_PESTERMINATOR_$it" }+"PESTHUNTING_GUIDE"
internal val pieces=listOf("Helmet","Chestplate","Leggings","Boots")
private val tiers=listOf("None","Badge","Ring","Artifact","Relic")

internal fun equipment(p:Progress,goal:Int,max:Boolean,prices:Map<String,Quote>,now:Instant):List<Upgrade> {
    val result=mutableListOf<Upgrade>()
    if(goal==2) {
        val accessory=Chain(2,"Pesthunter","Accessory",listOf(0,25,75,175,375),20.0,"chance")
        val owned=p.levels[accessory.name]
        if(owned==null) result+=Upgrade(accessory,null,null,null,null,null,"Confirm tier 0–4: none, Badge, Ring, Artifact, Relic")
        else if(owned in 0..3) {
            val target=if(max)4 else owned+1
            val pests=accessory.thresholds[target]-accessory.thresholds[owned]
            result+=Upgrade(accessory,owned,target,pests,null,20.0*(target-owned),
                "Phillip → "+tiers[target]+" · $pests pests · +"+20*(target-owned)+" chance")
        }
    }
    if(goal==0) return result
    fun price(index:Int)=prices[books[index]]?.takeIf {
        Duration.between(it.time,now).seconds in 0..900 && it.price.isFinite() && it.price>0
    }?.price
    for(piece in pieces) {
        val chain=Chain(goal,piece,"Pesterminator",(0..6).toList(),if(goal==1)2.0 else 1.0,if(goal==1)"FF" else "chance")
        val level=p.levels[piece]
        if(level==null) {
            result+=Upgrade(chain,null,null,null,null,null,"Confirm equipped Pesterminator level · Enchanting X")
            continue
        }
        if(level !in 0..5) continue
        val target=if(max)6 else level+1
        // Existing enchants cannot be split. Buy a higher book directly or combine equal ranks.
        var total:Double?=0.0
        var steps=""
        var book:Double?=null
        var recipe=""
        for(rank in 1..minOf(5,target)) {
            val previous=book
            val previousRecipe=recipe
            val direct=price(rank-1)
            val combine=book?.times(2)
            if(direct!=null && (combine==null || direct<=combine)) {
                book=direct
                recipe="1×Lv$rank"
            } else {
                book=combine
                if(recipe.isNotEmpty()) recipe=(recipe.substringBefore('×').toInt()*2).toString()+"×"+recipe.substringAfter('×')
            }
            if(rank<=level) continue
            val upgrade=if(total!=null && previous!=null) total+previous else null
            if(upgrade!=null && (book==null || upgrade<book)) {
                total=upgrade
                steps+=(if(steps.isBlank()) "" else " + ")+previousRecipe
            } else {
                total=book
                steps=recipe
            }
        }
        if(target==6) {
            val guide=price(5)
            total=if(guide==null || total==null)null else total+guide
            steps+=if(steps.isBlank()) "Guide" else " + Guide"
        }
        val gain=(target-level)*chain.gain
        result+=Upgrade(chain,level,target,null,total?.let { ceil(it).toLong() },gain,
            "Pesterminator $target · $steps · +$gain "+chain.unit+" · Ench X")
    }
    return result
}
