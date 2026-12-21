package com.github.noamm9.untitled.garden

// Grow a shared neighborhood around as many empty cells as possible.
// Each target needs at least the listed number of each ingredient in its eight neighbors.
internal fun densePlan(m:Recipe,blocked:Set<Int>,ingredients:List<String>):Layout {
    val needs=ingredients.groupingBy { it }.eachCount()
    val keys=needs.keys.toList()
    val quota=needs.values.toIntArray()
    val cells=IntArray(100) { if(it in blocked) -1 else 0 }
    val ring=Array(100) { i->cells.indices.filter { j->
        j!=i && kotlin.math.abs(i%10-j%10)<=1 && kotlin.math.abs(i/10-j/10)<=1
    }.toIntArray() }
    val counts=Array(100){IntArray(keys.size)}
    fun valid(i:Int)=cells[i]==0 && quota.indices.all { counts[i][it]>=quota[it] }
    fun assign(i:Int,value:Int) {
        for(j in ring[i]) {
            if(cells[i]>0) counts[j][cells[i]-1]--
            if(value>0) counts[j][value-1]++
        }
        cells[i]=value
    }
    // Reward incomplete sites proportionally while prioritizing complete sites.
    fun merit(i:Int):Int {
        if(cells[i]!=0) return 0
        var missing=0
        for(k in quota.indices) missing+=(quota[k]-counts[i][k]).coerceAtLeast(0)
        return if(missing==0) 100 else (ingredients.size-missing)*12
    }
    fun local(i:Int):Int {
        var total=merit(i)
        for(j in ring[i]) total+=merit(j)
        return total
    }
    var best=0
    var result=cells.copyOf()
    val random=kotlin.random.Random(421)
    repeat(12) {
        for(i in cells.indices) if(cells[i]>=0) assign(i,0)
        val order=cells.indices.filter { cells[it]>=0 }.toMutableList()
        repeat(7) {
            order.shuffle(random)
            for(i in order) {
                var winner=cells[i]
                var high=local(i)
                for(option in 0..keys.size) {
                    assign(i,option)
                    val score=local(i)
                    if(score>high) { winner=option;high=score }
                }
                assign(i,winner)
            }
        }
        val n=cells.indices.count(::valid)
        if(n>best) {
            best=n
            result=IntArray(100){ if(valid(it)) -2 else cells[it] }
        }
    }
    return Layout(result.map { when(it) { -2->TARGET; -1->BLOCKED; 0->FREE;else->keys[it-1] } },
        "$best sites · "+m.surface+" · "+m.rule)
}
