package com.example.studyforkids

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import android.util.Log
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

class TracingEngine(
    val gridSize: Int,
    val successThreshold: Float,
    val areaThreshold: Float,
    val minSuccessfulAreasRatio: Float
) {
    companion object {
        private const val DIVISIONS = 3
        private const val TOTAL_CELLS = DIVISIONS * DIVISIONS
        const val MIN_TARGET_PIXELS = 100 // 有効エリアとみなす最小ピクセル数
    }

    // ターゲットセル (グリッド別)
    var targetCells: List<Set<Int>> = List(TOTAL_CELLS) { emptySet() }
        private set

    // ヒットしたセル (グリッド別) - Compose が検知できるように StateList 化
    private val _hitCells = List(TOTAL_CELLS) { mutableStateListOf<Int>() }
    val hitCells: List<SnapshotStateList<Int>> get() = _hitCells

    // 指が通過した全セル (デバッグ用)
    private val _touchedCells = mutableStateListOf<Int>()
    val touchedCells: SnapshotStateList<Int> get() = _touchedCells

    fun setTargetCells(cells: List<Set<Int>>) {
        targetCells = cells
        resetHits()
        
        // デバッグ用：エリアごとのターゲット数をログ出力
        val counts = cells.map { it.size }
        Log.d("TracingEngine", "Target cells distribution: $counts")
    }

    fun resetHits() {
        _hitCells.forEach { it.clear() }
        _touchedCells.clear()
    }

    /**
     * 前回の点から今回の点までの線分を補間してヒット判定を行う
     */
    fun processMove(from: Offset, to: Offset, canvasSize: Size) {
        if (targetCells.all { it.isEmpty() }) return

        val fromX = (from.x * gridSize / canvasSize.width)
        val fromY = (from.y * gridSize / canvasSize.height)
        val toX = (to.x * gridSize / canvasSize.width)
        val toY = (to.y * gridSize / canvasSize.height)

        // 線分上の点を補間
        val dx = toX - fromX
        val dy = toY - fromY
        val steps = max(abs(dx), abs(dy)).roundToInt()

        if (steps == 0) {
            markHit(toX.toInt(), toY.toInt())
            return
        }

        val xInc = dx / steps
        val yInc = dy / steps

        var currentX = fromX
        var currentY = fromY

        repeat(steps + 1) {
            markHit(currentX.toInt(), currentY.toInt())
            currentX += xInc
            currentY += yInc
        }
    }

    private fun markHit(gridX: Int, gridY: Int) {
        // 通過点を記録
        if (gridX in 0 until gridSize && gridY in 0 until gridSize) {
            val idx = gridY * gridSize + gridX
            if (!_touchedCells.contains(idx)) {
                _touchedCells.add(idx)
            }
        }

        // ヒット座標をログ出力 (デバッグ用)
        Log.d("TracingEngine", "Hit attempt at: ($gridX, $gridY)")

        for (dx in -2..2) {
            for (dy in -2..2) {
                val cx = gridX + dx
                val cy = gridY + dy
                if (cx in 0 until gridSize && cy in 0 until gridSize) {
                    val index = cy * gridSize + cx
                    val gIdx = getGridIndex(cx, cy)
                    if (targetCells[gIdx].contains(index)) {
                        if (!_hitCells[gIdx].contains(index)) {
                            _hitCells[gIdx].add(index)
                        }
                    }
                }
            }
        }
    }

    private fun getGridIndex(x: Int, y: Int): Int {
        val col = (x * DIVISIONS / gridSize).coerceIn(0, DIVISIONS - 1)
        val row = (y * DIVISIONS / gridSize).coerceIn(0, DIVISIONS - 1)
        return row * DIVISIONS + col
    }

    fun getDebugInfo(): String {
        val totalTarget = targetCells.sumOf { it.size }
        val totalHit = _hitCells.sumOf { it.size }
        val progress = if (totalTarget > 0) (totalHit.toFloat() / totalTarget * 100).toInt() else 0
        
        val validQuadrants = targetCells.indices.filter { targetCells[it].size >= MIN_TARGET_PIXELS }
        val successAreas = validQuadrants.count { i ->
            _hitCells[i].size.toFloat() / targetCells[i].size >= areaThreshold
        }
        val areasRatio = if (validQuadrants.isNotEmpty()) successAreas.toFloat() / validQuadrants.size else 0f
        
        val rows = (0 until DIVISIONS).map { r ->
            (0 until DIVISIONS).joinToString(" ") { c ->
                val i = r * DIVISIONS + c
                val qHit = _hitCells[i].size
                val qTarget = targetCells[i].size
                val rate = if (qTarget > 0) (qHit.toFloat() / qTarget) else 0f
                val displayValue = (rate * 10).toInt().toString() // 10段階に変更

                when {
                    qTarget < MIN_TARGET_PIXELS -> " . " 
                    rate >= areaThreshold -> "[$displayValue]" 
                    else -> " $displayValue " 
                }
            }
        }
        
        return "T:$totalTarget H:$totalHit P:$progress%\nAreas: $successAreas/${validQuadrants.size} (${(areasRatio*100).toInt()}% Goal:${(minSuccessfulAreasRatio*100).toInt()}%)\nGrid (AreaGoal:${(areaThreshold*100).toInt()}%):\n${rows.joinToString("\n")}"
    }

    fun checkSuccess(): Boolean {
        val totalTarget = targetCells.sumOf { it.size }
        if (totalTarget == 0) return false

        // 有効な（ターゲットが存在する）全エリアをチェック
        val validQuadrants = targetCells.indices.filter { targetCells[it].size >= MIN_TARGET_PIXELS }
        if (validQuadrants.isEmpty()) return false
        
        val successAreasCount = validQuadrants.count { i ->
            _hitCells[i].size.toFloat() / targetCells[i].size >= areaThreshold
        }

        val areasRatio = successAreasCount.toFloat() / validQuadrants.size
        val isRatioOk = areasRatio >= minSuccessfulAreasRatio

        // セーフティとして全体の最低ヒット率も一応見る（極端に低い場合は不可）
        val totalHit = _hitCells.sumOf { it.size }
        val isOverallSafetyOk = totalHit.toFloat() / totalTarget >= 0.15f // 最低15%はなぞっていること

        if (isRatioOk && isOverallSafetyOk) {
            Log.d("TracingEngine", "SUCCESS! Areas ratio $areasRatio >= $minSuccessfulAreasRatio")
            return true
        }

        return false
    }
}
