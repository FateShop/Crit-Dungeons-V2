package com.github.noamm9.untitled.garden

// The wiki counts touching blocks, not the number of multi-cell parent plants.
internal fun largeParents(recipe:Recipe,cells:MutableList<String>,parts:List<String>):Layout {
    val sizes=catalog.mutations.associate { it.name to it.size }
    val large=parts.filter { (sizes[it]?:1)>1 }.groupingBy { it }.eachCount()
    val singles=parts.filter { (sizes[it]?:1)==1 }
    val taken=mutableSetOf<Int>()
    var sites=0
    fun square(x:Int,y:Int,n:Int)=List(n*n){ (y+it/n)*10+x+it%n }
    val size=recipe.size
    for(y in 1 until 10-size) for(x in 1 until 10-size) {
        val center=square(x,y,size)
        val ring=square(x-1,y-1,size+2)-center.toSet()
        if((center+ring).any { it in taken || cells[it]!=FREE }) continue
        val planned=mutableMapOf<Int,String>()
        fun place(left:Map<String,Int>):Boolean {
            val item=left.entries.firstOrNull { it.value>0 } ?: return true
            val n=sizes.getValue(item.key)
            for(b in maxOf(0,y-n)..minOf(10-n,y+size)) for(a in maxOf(0,x-n)..minOf(10-n,x+size)) {
                val parent=square(a,b,n)
                val touching=parent.count { it in ring }
                if(touching !in 1..item.value || parent.any { it in center || it in planned || it in taken || cells[it]!=FREE }) continue
                parent.forEach { planned[it]=item.key }
                if(place(left+(item.key to item.value-touching))) return true
                parent.forEach { planned.remove(it) }
            }
            return false
        }
        if(!place(large)) continue
        center.forEach { cells[it]=TARGET }
        planned.forEach { (i,name)->cells[i]=name }
        ring.filterNot { it in planned }.zip(singles).forEach { (i,name)->cells[i]=name }
        taken.addAll(ring)
        sites++
    }
    return Layout(cells,"$sites sites · "+recipe.surface+" · "+recipe.rule)
}
