package com.github.noamm9.untitled.garden

import com.google.gson.JsonParser
import java.net.URI
import java.net.http.*
import java.time.*
import kotlin.math.ceil

private val common=listOf(0,1,4,9,15,22,30,40,54,72,96)
private val uncommon=listOf(0,1,3,6,10,15,21,28,36,48,64)
private val epic=listOf(0,1,2,4,6,9,12,16,20,25,32)
private val legendary=listOf(0,1,2,3,5,7,9,12,15,19,24)
val goals=listOf("Pest Farming","Farming Fortune","Pest Chance")
data class Chain(val goal:Int,val name:String,val attribute:String,val thresholds:List<Int>,val gain:Double,val unit:String) {
    val id=when(name) {
        "Earthworm"->"SHARD_TERMITE"
        "Field Mouse"->"SHARD_PEST"
        else->"SHARD_"+name.uppercase().replace(' ','_')
    }
}
val chains=listOf(
    Chain(0,"Cricket","Pest Fortune",uncommon,5.0,"FF on pests"),
    Chain(0,"Praying Mantis","Pest Ruler",uncommon,3.0,"% pest damage"),
    Chain(0,"Moth","Pest Cooldown",uncommon,.5,"s less cooldown"),
    Chain(0,"Field Mouse","Pest Luck",uncommon,.5,"Overbloom on pests"),
    Chain(1,"Fly","Fortunate Farmer",common,2.5,"FF"),
    Chain(1,"Galaxy Fish","Ultimate DNA",legendary,1.0,"FF"),
    Chain(1,"Lunar Moth","Lunar Power",epic,5.0,"night FF"),
    Chain(1,"Firefly","Solar Power",epic,5.0,"day FF"),
    Chain(1,"Earthworm","Infiltration",uncommon,3.0,"FF with pest on plot"),
    Chain(2,"Keeled Slug","Bonus Pest Chance",uncommon,1.0,"bonus pest chance")
)
data class Quote(val price:Double,val time:Instant)
data class Upgrade(val chain:Chain,val level:Int?,val target:Int?,val need:Int?,val cost:Long?,val gain:Double?,val action:String?=null)
fun upgrades(p:Progress,goal:Int,max:Boolean,prices:Map<String,Quote>,now:Instant=Instant.now()):List<Upgrade> =
    chains.filter { it.goal==goal }.mapNotNull { c ->
        val level=p.levels[c.name] ?: return@mapNotNull Upgrade(c,null,null,null,null,null)
        if(level !in 0 until c.thresholds.lastIndex) return@mapNotNull null
        val target=if(max) c.thresholds.lastIndex else level+1
        val need=(c.thresholds[target]-c.thresholds[level]-(p.invested[c.name]?:0)).coerceAtLeast(0)
        val price=prices[c.id]?.takeIf { it.price.isFinite() && it.price>0 && Duration.between(it.time,now).seconds in 0..900 }?.price
        Upgrade(c,level,target,need,if(need==0) 0L else price?.let { ceil(it*need).toLong() },(target-level)*c.gain)
    }.plus(equipment(p,goal,max,prices,now)).sortedWith(compareBy({it.cost?:Long.MAX_VALUE},{it.chain.name}))

// User-requested anonymous market lookup only. Never send player or profile data.
object Market {
    @Volatile var prices:Map<String,Quote> = emptyMap()
    @Volatile var status="Refresh prices for estimates"
    private var retryAt=0L
    fun refresh() {
        if(System.currentTimeMillis()<retryAt) return
        retryAt=System.currentTimeMillis()+60000
        status="Updating prices..."
        java.util.concurrent.CompletableFuture.runAsync {
            runCatching {
                val request=HttpRequest.newBuilder(URI.create("https://api.eliteskyblock.com/resources/bazaar"))
                    .header("User-Agent","CritAddons/1.0.0 (+https://github.com/FateShop/CritsAddonsV2)")
                    .timeout(Duration.ofSeconds(15)).build()
                val response=HttpClient.newHttpClient().use { it.send(request,HttpResponse.BodyHandlers.ofString()) }
                check(response.statusCode()==200)
                val products=JsonParser.parseString(response.body()).asJsonObject.getAsJsonObject("products")
                prices=(chains.map { it.id }+books).mapNotNull { id ->
                    val item=products.getAsJsonObject(id) ?: return@mapNotNull null
                    runCatching { id to Quote(item["buy"].asDouble,Instant.parse(item["updatedAt"].asString)) }.getOrNull()
                }.toMap()
                status="Buy estimates · 15 min expiry"
            }.onFailure { status="Refresh failed · check connection" }
        }
    }
}
