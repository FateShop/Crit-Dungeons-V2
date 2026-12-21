package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.untitled.etherwarp.core.EtherwarpWorldSnapshot
import com.github.noamm9.untitled.etherwarp.core.EtherwarpWorldSnapshot.Cell
import com.github.noamm9.untitled.etherwarp.core.Geometry.Block
import com.github.noamm9.untitled.etherwarp.core.Geometry.Box
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.*
import net.minecraft.world.level.block.piston.PistonHeadBlock
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.level.chunk.status.ChunkStatus
import net.minecraft.world.phys.shapes.CollisionContext

/** Only constructed/advanced on the client thread. No Minecraft objects cross into the solver. */
class EtherwarpSnapshotCapture(
    private val level: ClientLevel,
    val min: Block,
    val sizeX: Int,
    val sizeY: Int,
    val sizeZ: Int,
    val revision: Long
) {
    private val data = ShortArray(Math.multiplyExact(Math.multiplyExact(sizeX, sizeY), sizeZ))
    private val palette = mutableListOf(Cell.UNKNOWN, Cell.AIR)
    private val paletteIds = hashMapOf(Cell.UNKNOWN to 0, Cell.AIR to 1)
    private val chunks = mutableMapOf<Pair<Int, Int>, LevelChunk?>()
    private var cursor = 0
    val fraction get() = cursor.toDouble() / data.size
    val done get() = cursor == data.size
    val blockCount get() = data.size

    init {
        require(data.size <= 8_000_000) { "Snapshot exceeds the 8 million cell memory limit" }
        for (cx in (min.x() shr 4)..((min.x() + sizeX - 1) shr 4))
            for (cz in (min.z() shr 4)..((min.z() + sizeZ - 1) shr 4))
                chunks[cx to cz] = loadedChunk(cx, cz)
    }

    private fun loadedChunk(x: Int, z: Int): LevelChunk? =
        (level.getChunk(x, z, ChunkStatus.FULL, false) as? LevelChunk)
            ?.takeUnless { it.javaClass.name == "de.johni0702.minecraft.bobby.FakeChunk" }

    fun chunksChanged() = chunks.any { (pos, old) -> loadedChunk(pos.first, pos.second) !== old }

    fun contains(pos: BlockPos) = pos.x >= min.x() && pos.x < min.x() + sizeX &&
        pos.y >= min.y() && pos.y < min.y() + sizeY && pos.z >= min.z() && pos.z < min.z() + sizeZ

    /** Fixed time and cell limits ensure snapshot capture yields back to Minecraft every tick. */
    fun advance(budgetNanos: Long = 3_000_000, maxCells: Int = 24_000) {
        val deadline = System.nanoTime() + budgetNanos
        var work = 0
        val pos = BlockPos.MutableBlockPos()
        while (!done && work++ < maxCells && System.nanoTime() < deadline) {
            val x = min.x() + cursor % sizeX
            val z = min.z() + (cursor / sizeX) % sizeZ
            val y = min.y() + cursor / (sizeX * sizeZ)
            pos.set(x, y, z)
            val chunk = chunks[x shr 4 to (z shr 4)]
            if (chunk != null) {
                val state = chunk.getBlockState(pos)
                if (state.isAir) data[cursor] = 1
                else {
                    fun boxes(shape: net.minecraft.world.phys.shapes.VoxelShape) = shape.toAabbs().map {
                        Box(it.minX, it.minY, it.minZ, it.maxX, it.maxY, it.maxZ)
                    }
                    val collision = boxes(state.getCollisionShape(level, pos, CollisionContext.empty()))
                    val outline = boxes(state.getShape(level, pos))
                    val block = state.block
                    val specialTarget = block is SignBlock || block is BannerBlock || block is WallBannerBlock ||
                        block is TripWireHookBlock || block is PressurePlateBlock || block is WeightedPressurePlateBlock
                    val specialIgnored = block is ButtonBlock || block is SkullBlock || block is WallSkullBlock ||
                        block is LadderBlock || block is BubbleColumnBlock || block is FlowerPotBlock ||
                        block is PistonHeadBlock || block is LeverBlock || block is NetherWartBlock ||
                        block is ComparatorBlock || block is RedstoneTorchBlock || block is RepeaterBlock
                    val passable = !specialTarget && (specialIgnored || collision.isEmpty())
                    val blocksFeet = block is SkullBlock || block is WallSkullBlock || block is ComparatorBlock ||
                        block is RepeaterBlock || block is FlowerPotBlock || block is LadderBlock
                    val cell = Cell(true, passable, blocksFeet || (!specialTarget && !passable), collision, outline,
                        block is CarpetBlock || block is MossyCarpetBlock, block==Blocks.SLIME_BLOCK)
                    val id = paletteIds.getOrPut(cell) {
                        check(palette.size < 65536) { "Snapshot shape palette exhausted" }
                        palette.add(cell)
                        palette.lastIndex
                    }
                    data[cursor] = id.toShort()
                }
            }
            cursor++
        }
    }

    /** Keep only bounds and weak chunk identities after scoring, not the multi-megabyte capture array. */
    fun guard() = Guard(level,min,sizeX,sizeY,sizeZ,chunks.mapValues { (_,chunk) ->
        chunk?.let { java.lang.ref.WeakReference(it) }
    })
    class Guard internal constructor(
        private val level:ClientLevel, private val min:Block,
        private val sizeX:Int,private val sizeY:Int,private val sizeZ:Int,
        chunks:Map<Pair<Int,Int>,java.lang.ref.WeakReference<LevelChunk>?>
    ) {
        private val chunks=chunks.toMutableMap()
        fun contains(pos:BlockPos)=pos.x>=min.x() && pos.x<min.x()+sizeX &&
            pos.y>=min.y() && pos.y<min.y()+sizeY && pos.z>=min.z() && pos.z<min.z()+sizeZ
        fun pollChangedChunks():List<Pair<Int,Int>> {
            val changed=mutableListOf<Pair<Int,Int>>()
            chunks.toMap().forEach { (pos,ref) ->
                val old=ref?.get()
                val current=(level.getChunk(pos.first,pos.second,ChunkStatus.FULL,false) as? LevelChunk)
                    ?.takeUnless { it.javaClass.name=="de.johni0702.minecraft.bobby.FakeChunk" }
                if((ref!=null && old==null) || current!==old) {
                    changed.add(pos);chunks[pos]=current?.let { java.lang.ref.WeakReference(it) }
                }
            }
            return changed
        }
        fun chunksChanged()=chunks.any { (pos,ref) ->
            val old=ref?.get()
            val current=(level.getChunk(pos.first,pos.second,ChunkStatus.FULL,false) as? LevelChunk)
                ?.takeUnless { it.javaClass.name=="de.johni0702.minecraft.bobby.FakeChunk" }
            (ref!=null && old==null) || current!==old
        }
    }

    fun freeze(): EtherwarpWorldSnapshot {
        check(done)
        return EtherwarpWorldSnapshot(min, sizeX, sizeY, sizeZ, data, palette, revision)
    }
}
