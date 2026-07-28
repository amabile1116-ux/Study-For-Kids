package com.example.studyforkids

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TracingEngineTest {

    @Test
    fun testSuccessfulTrace() {
        val engine = TracingEngine(gridSize = 100, successThreshold = 0.7f, quadrantThreshold = 0.5f)
        val canvasSize = Size(400f, 400f)

        // 簡単なターゲットを作成: 真ん中を通る垂直な線
        // x=50 (grid), y=0..99 (grid)
        val targets = List(4) { mutableSetOf<Int>() }
        for (y in 0 until 100) {
            val idx = y * 100 + 50
            val qIdx = if (y < 50) 0 else 2 // 左側半分 (x=50は境界だが、実装上は quadrant 1 or 3 になるはず)
            // 実装を確認: x < gridSize / 2 (50) なので x=50 は quadrant 1 か 3
            val actualQIdx = if (y < 50) 1 else 3
            targets[actualQIdx].add(idx)
        }
        engine.setTargetCells(targets)

        // 垂直になぞるシミュレーション (点の間隔を大きくして補間を試す)
        engine.processMove(Offset(200f, 0f), Offset(200f, 400f), canvasSize)

        assertTrue("綺麗になぞった場合は成功すべきです", engine.checkSuccess())
    }

    @Test
    fun testIncompleteTrace() {
        val engine = TracingEngine(gridSize = 100, successThreshold = 0.7f, quadrantThreshold = 0.5f)
        val canvasSize = Size(400f, 400f)

        // 垂直な線 (quadrant 1 と 3 にまたがる)
        val targets = List(4) { mutableSetOf<Int>() }
        for (y in 0 until 100) {
            val idx = y * 100 + 50
            val qIdx = if (y < 50) 1 else 3
            targets[qIdx].add(idx)
        }
        engine.setTargetCells(targets)

        // 上半分だけなぞる
        engine.processMove(Offset(200f, 0f), Offset(200f, 100f), canvasSize)

        assertFalse("半分しか完成していない場合は失敗すべきです", engine.checkSuccess())
    }

    @Test
    fun testFastMoveInterpolation() {
        val engine = TracingEngine(gridSize = 100, successThreshold = 0.7f, quadrantThreshold = 0.5f)
        val canvasSize = Size(400f, 400f)

        // 100x100グリッドで x=50 の線をターゲットにする
        val targets = List(4) { mutableSetOf<Int>() }
        for (y in 0 until 100) {
            targets[if (y < 50) 1 else 3].add(y * 100 + 50)
        }
        engine.setTargetCells(targets)

        // 極端に速い動き: 始点と終点のみ (補間がないと中間が抜ける)
        engine.processMove(Offset(200f, 0f), Offset(200f, 400f), canvasSize)

        assertTrue("線分補間により、速い動きでも成功すべきです", engine.checkSuccess())
    }
}
