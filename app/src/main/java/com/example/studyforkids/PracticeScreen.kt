package com.example.studyforkids

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlin.random.Random

private const val GRID_SIZE = 100
private const val SUCCESS_THRESHOLD = 0.2f // セーフティ用の全体ヒット率（大幅に緩和）
private const val AREA_THRESHOLD = 0.3f    // 各エリアの合格ライン
private const val AREA_PASS_RATIO = 0.9f   // 全エリアのうち何割合格すれば良いか

@Composable
fun PracticeScreen(
    word: Word,
    onComplete: () -> Unit
) {
    var currentIndex by remember { mutableIntStateOf(0) }
    var isSuccess by remember { mutableStateOf(false) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var selectedColor by remember { mutableStateOf(Color.Black) }
    val particles = remember { mutableStateListOf<Particle>() }
    
    val engine = remember(GRID_SIZE, SUCCESS_THRESHOLD, AREA_THRESHOLD, AREA_PASS_RATIO) { 
        TracingEngine(
            gridSize = GRID_SIZE, 
            successThreshold = SUCCESS_THRESHOLD, 
            areaThreshold = AREA_THRESHOLD,
            minSuccessfulAreasRatio = AREA_PASS_RATIO
        ) 
    }
    var lastOffset by remember { mutableStateOf<Offset?>(null) }
    var isDragging by remember { mutableStateOf(false) }

    // ごほうび演出用の状態
    var showRewardImage by remember { mutableStateOf(false) }
    var showDoneText by remember { mutableStateOf(false) }
    var currentRewardResId by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val rewardImages = remember { listOf("princess_1", "princess_2", "princess_3", "castle_1", "castle_2") }

    // インデックス変更時に状態をクリア
    LaunchedEffect(currentIndex) {
        strokes.clear()
        particles.clear()
        isSuccess = false
        lastOffset = null
        engine.resetHits()

        if (currentIndex < word.characters.size) {
            val bitmap = Bitmap.createBitmap(GRID_SIZE, GRID_SIZE, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bitmap)
            val paint = Paint().apply {
                color = AndroidColor.BLACK
                style = Paint.Style.FILL_AND_STROKE
                strokeWidth = GRID_SIZE * 0.02f
                textSize = GRID_SIZE * 0.7f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            val fontMetrics = paint.fontMetrics
            val x = GRID_SIZE / 2f
            val y = (GRID_SIZE / 2f) - (fontMetrics.ascent + fontMetrics.descent) / 2f
            canvas.drawText(word.characters[currentIndex], x, y, paint)

            val quadrants = List(9) { mutableSetOf<Int>() }
            for (i in 0 until GRID_SIZE) {
                for (j in 0 until GRID_SIZE) {
                    if (AndroidColor.alpha(bitmap.getPixel(i, j)) > 0) {
                        val col = (i * 3 / GRID_SIZE).coerceIn(0, 2)
                        val row = (j * 3 / GRID_SIZE).coerceIn(0, 2)
                        val qIdx = row * 3 + col
                        quadrants[qIdx].add(j * GRID_SIZE + i)
                    }
                }
            }
            engine.setTargetCells(quadrants)
        } else {
            engine.setTargetCells(List(9) { emptySet() })
        }
    }

    // 成功時の処理（ごほうび演出 -> 自動遷移）
    LaunchedEffect(isSuccess) {
        if (isSuccess) {
            // 1. まず画像を即座に表示
            val randomImageName = rewardImages.random()
            val resId = context.resources.getIdentifier(randomImageName, "drawable", context.packageName)
            currentRewardResId = resId
            showRewardImage = true

            // 2. 0.5秒待機してから「できた！」を表示
            delay(500.milliseconds)
            showDoneText = true

            // 3. 2.0秒待機（喜びの時間）
            delay(2000.milliseconds)

            showRewardImage = false
            showDoneText = false
            
            if (currentIndex < word.characters.size - 1) {
                currentIndex++
            } else {
                // 全ての文字が終了
                currentIndex = word.characters.size
            }
        }
    }

    // 指を離した後の判定タイマー（1秒待機）
    // 次の画を書き始めた場合（isDraggingがtrueになる）や文字が切り替わった場合にリセットされる
    LaunchedEffect(isDragging, currentIndex, isSuccess) {
        if (!isDragging && !isSuccess && strokes.isNotEmpty()) {
            delay(1000.milliseconds)
            isSuccess = engine.checkSuccess()
        }
    }

    // パーティクルの更新ループ
    LaunchedEffect(isSuccess) {
        if (isSuccess) {
            // 初期パーティクルの生成
            repeat(60) {
                particles.add(
                    Particle(
                        position = Offset(Random.nextFloat() * 1200f - 100f, -50f),
                        velocity = Offset(Random.nextFloat() * 6f - 3f, Random.nextFloat() * 10f + 5f),
                        color = listOf(
                            Color.Red,
                            Color(0xFF2196F3),
                            Color(0xFFFFEB3B),
                            Color(0xFF4CAF50),
                            Color(0xFFFFA500),
                            Color.Magenta
                        ).random(),
                        size = Random.nextFloat() * 15f + 10f
                    )
                )
            }
            val startTime = System.currentTimeMillis()
            while (System.currentTimeMillis() - startTime < 2500) {
                withFrameMillis {
                    for (i in particles.indices) {
                        val p = particles[i]
                        particles[i] = p.copy(position = p.position + p.velocity)
                    }
                }
            }
            particles.clear()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (currentIndex < word.characters.size) {
            Text(
                text = "${word.name} (${currentIndex + 1}/${word.characters.size})",
                style = MaterialTheme.typography.headlineMedium
            )

            Spacer(modifier = Modifier.height(20.dp))

            // 色鉛筆の選択
            ColorPalette(
                selectedColor = selectedColor,
                onColorSelected = { selectedColor = it }
            )

            Spacer(modifier = Modifier.height(20.dp))

            Box(
                modifier = Modifier
                    .size(400.dp)
                    .border(1.dp, Color.LightGray),
                contentAlignment = Alignment.Center
            ) {
                // 描画キャンバス
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(currentIndex) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    if (!isSuccess) {
                                        isDragging = true
                                        strokes.add(listOf(offset))
                                        lastOffset = offset
                                        Log.d("PracticeScreen", "Drag Start at: $offset")
                                    }
                                },
                                onDrag = { change, _ ->
                                    if (!isSuccess && strokes.isNotEmpty() && lastOffset != null) {
                                        val lastStroke = strokes.last()
                                        strokes[strokes.size - 1] = lastStroke + change.position
                                        
                                        engine.processMove(lastOffset!!, change.position, size.toSize())
                                        lastOffset = change.position
                                        // リアルタイム判定は行わず、指を離した時に判定する
                                    }
                                },
                                onDragEnd = {
                                    isDragging = false
                                    lastOffset = null
                                },
                                onDragCancel = {
                                    isDragging = false
                                    lastOffset = null
                                }
                            )
                        }
                ) {
                    // お手本の描画
                    if (currentIndex < word.characters.size) {
                        drawIntoCanvas { canvas ->
                            val paint = Paint().apply {
                                color = AndroidColor.LTGRAY
                                alpha = (0.4f * 255).toInt()
                                style = Paint.Style.FILL
                                textSize = size.height * 0.7f
                                textAlign = Paint.Align.CENTER
                                isAntiAlias = true
                            }
                            val fontMetrics = paint.fontMetrics
                            val x = size.width / 2f
                            val y = (size.height / 2f) - (fontMetrics.ascent + fontMetrics.descent) / 2f
                            
                            canvas.nativeCanvas.drawText(word.characters[currentIndex], x, y, paint)
                        }

                        // デバッグ用：3x3のグリッド線
                        for (i in 1 until 3) {
                            val lx = i * size.width / 3
                            val ly = i * size.height / 3
                            drawLine(Color.LightGray.copy(alpha = 0.3f), Offset(lx, 0f), Offset(lx, size.height), strokeWidth = 1.dp.toPx())
                            drawLine(Color.LightGray.copy(alpha = 0.3f), Offset(0f, ly), Offset(size.width, ly), strokeWidth = 1.dp.toPx())
                        }

                        // デバッグ用：有効Gridのハイライト（半透明塗りつぶし）
                        for (i in 0 until 9) {
                            if (engine.targetCells[i].size >= TracingEngine.MIN_TARGET_PIXELS) {
                                val row = i / 3
                                val col = i % 3
                                drawRect(
                                    color = Color.Yellow.copy(alpha = 0.15f),
                                    topLeft = Offset(col * size.width / 3, row * size.height / 3),
                                    size = androidx.compose.ui.geometry.Size(size.width / 3, size.height / 3)
                                )
                            }
                        }

                        // デバッグ用：判定ドットの可視化
                        engine.targetCells.forEach { cells ->
                            cells.forEach { index ->
                                val gx = index % GRID_SIZE
                                val gy = index / GRID_SIZE
                                val px = gx * size.width / GRID_SIZE
                                val py = gy * size.height / GRID_SIZE
                                drawCircle(
                                    color = Color.Red.copy(alpha = 0.2f),
                                    radius = 2f,
                                    center = Offset(px, py)
                                )
                            }
                        }

                        // デバッグ用：通過セルの可視化
                        engine.touchedCells.forEach { index ->
                            val gx = index % GRID_SIZE
                            val gy = index / GRID_SIZE
                            val px = gx * size.width / GRID_SIZE
                            val py = gy * size.height / GRID_SIZE
                            drawCircle(
                                color = Color.Blue.copy(alpha = 0.3f),
                                radius = 3f,
                                center = Offset(px, py)
                            )
                        }

                        // デバッグ用：ヒット済みドットの可視化
                        engine.hitCells.forEach { cells ->
                            cells.forEach { index ->
                                val gx = index % GRID_SIZE
                                val gy = index / GRID_SIZE
                                val px = gx * size.width / GRID_SIZE
                                val py = gy * size.height / GRID_SIZE
                                drawCircle(
                                    color = Color.Green.copy(alpha = 0.8f),
                                    radius = 4f,
                                    center = Offset(px, py)
                                )
                            }
                        }
                    }

                    // 描画の実行
                    strokes.forEach { stroke ->
                        if (stroke.size > 1) {
                            val path = Path().apply {
                                moveTo(stroke[0].x, stroke[0].y)
                                for (i in 1 until stroke.size) {
                                    lineTo(stroke[i].x, stroke[i].y)
                                }
                            }
                            drawPath(
                                path = path,
                                color = selectedColor,
                                style = Stroke(
                                    width = 30f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    // 花吹雪の描画
                    particles.forEach { particle ->
                        drawRect(
                            color = particle.color,
                            topLeft = particle.position,
                            size = androidx.compose.ui.geometry.Size(particle.size, particle.size)
                        )
                    }
                }

                // ごほうび画像オーバーレイ
                androidx.compose.animation.AnimatedVisibility(
                    visible = showRewardImage,
                    enter = scaleIn(initialScale = 0.5f) + fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = 0.95f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (currentRewardResId != 0) {
                            Image(
                                painter = painterResource(id = currentRewardResId),
                                contentDescription = "ごほうび",
                                modifier = Modifier.size(350.dp)
                            )
                        } else {
                            // プレースホルダ（画像がない場合）
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "✨👸✨",
                                    fontSize = 100.sp
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "プリンセス じゅんびちゅう",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color(0xFFFF4081)
                                )
                            }
                        }
                    }
                }

                // 「できた！」オーバーレイ
                androidx.compose.animation.AnimatedVisibility(
                    visible = showDoneText,
                    enter = scaleIn(initialScale = 0.5f) + fadeIn(),
                    exit = fadeOut()
                ) {
                    Text(
                        text = "できた！",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 80.sp,
                            color = Color(0xFFFF4081) // ピンク
                        ),
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.8f), CircleShape)
                            .padding(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(
                    onClick = { 
                        strokes.clear()
                        engine.resetHits()
                        lastOffset = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Gray)
                ) {
                    Text("やりなおす")
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = "ゆびで なぞってみよう！", style = MaterialTheme.typography.bodyMedium)

            // デバッグ情報表示
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = engine.getDebugInfo(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.Gray,
                fontSize = 10.sp
            )
        } else {
            // 全クリア画面
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "ぜんぶ できたね！ ❤️❤️",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color(0xFFFF4081)
                )
                Spacer(modifier = Modifier.height(40.dp))
                Button(
                    onClick = { onComplete() },
                    modifier = Modifier.size(width = 200.dp, height = 60.dp)
                ) {
                    Text("もういちど", fontSize = 20.sp)
                }
            }
        }
    }
}

@Composable
fun ColorPalette(
    selectedColor: Color,
    onColorSelected: (Color) -> Unit
) {
    val colors = listOf(
        Color.Red,
        Color(0xFF2196F3), // Blue
        Color(0xFFFFEB3B), // Yellow
        Color(0xFF4CAF50), // Green
        Color.Black
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        colors.forEach { color ->
            Box(
                modifier = Modifier
                    .size(if (selectedColor == color) 50.dp else 40.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = 3.dp,
                        color = if (selectedColor == color) Color.DarkGray else Color.Transparent,
                        shape = CircleShape
                    )
                    .clickable { onColorSelected(color) }
            )
        }
    }
}

data class Particle(
    val position: Offset,
    val velocity: Offset,
    val color: Color,
    val size: Float
)
