package com.blockpuzzle.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.blockpuzzle.app.audio.AsmrSoundEngine
import com.blockpuzzle.app.data.GamePreferences
import com.blockpuzzle.app.data.SavedGame
import com.blockpuzzle.app.data.ScaleRecord
import com.blockpuzzle.app.game.BoardScale
import com.blockpuzzle.app.game.PuzzleEngine
import com.blockpuzzle.app.ui.components.ConfettiOverlay
import com.blockpuzzle.app.ui.theme.BlockPuzzleTheme
import com.blockpuzzle.app.ui.theme.LocalBlockPuzzlePalette
import com.blockpuzzle.app.ui.theme.PastelTiles
import com.blockpuzzle.app.update.GitHubUpdater
import com.blockpuzzle.app.update.UpdateCheckResult
import com.blockpuzzle.app.update.UpdateInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BlockPuzzleApp()
        }
    }
}

private enum class Screen { MENU, GAME }

@Composable
fun BlockPuzzleApp() {
    val context = LocalContext.current
    val prefs = remember { GamePreferences(context) }
    val soundEngine = remember { AsmrSoundEngine() }
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        onDispose { soundEngine.release() }
    }

    var darkMode by remember { mutableStateOf(prefs.isDarkMode) }
    var soundEnabled by remember { mutableStateOf(prefs.isSoundEnabled) }
    var hapticsEnabled by remember { mutableStateOf(prefs.isHapticsEnabled) }

    var currentScreen by remember { mutableStateOf(Screen.MENU) }
    var selectedScale by remember { mutableStateOf(BoardScale.FOUR) }

    // Estado de la partida activa
    var board by remember { mutableStateOf(PuzzleEngine.generateSolvableBoard(4)) }
    var moves by remember { mutableIntStateOf(0) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var isWon by remember { mutableStateOf(false) }
    var wonNewRecord by remember { mutableStateOf(false) }

    // Récords y partida en curso guardada
    var recordsVersion by remember { mutableIntStateOf(0) }
    var savedGame by remember { mutableStateOf(prefs.loadInProgressGame()) }

    // Estado de actualizaciones desde GitHub Releases
    var checkingUpdate by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }

    // Verificación silenciosa de actualizaciones al abrir la app
    LaunchedEffect(Unit) {
        val result = GitHubUpdater.checkForUpdate()
        if (result is UpdateCheckResult.Available) {
            availableUpdate = result.info
        }
    }

    // Cronómetro activo únicamente durante el juego (antes de ganar)
    LaunchedEffect(currentScreen, isWon, selectedScale) {
        if (currentScreen == Screen.GAME && !isWon) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
                if (moves > 0) {
                    prefs.saveInProgressGame(selectedScale, board, moves, elapsedSeconds)
                }
            }
        }
    }

    fun triggerHaptic(strong: Boolean = false) {
        if (!hapticsEnabled) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val duration = if (strong) 30L else 12L
                val amplitude = if (strong) 140 else 75
                vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(if (strong) 30L else 12L)
            }
        } catch (_: Exception) {
        }
    }

    fun startNewGame(scale: BoardScale) {
        selectedScale = scale
        board = PuzzleEngine.generateSolvableBoard(scale.size)
        moves = 0
        elapsedSeconds = 0
        isWon = false
        wonNewRecord = false
        prefs.clearInProgressGame()
        savedGame = null
        currentScreen = Screen.GAME
        if (soundEnabled) soundEngine.playShuffle()
        triggerHaptic()
    }

    fun resumeSavedGame(game: SavedGame) {
        selectedScale = game.scale
        board = game.board
        moves = game.moves
        elapsedSeconds = game.elapsedSeconds
        isWon = false
        wonNewRecord = false
        currentScreen = Screen.GAME
    }

    fun applyMove(newBoard: List<Int>, movedCount: Int) {
        board = newBoard
        moves++
        if (soundEnabled) soundEngine.playTileSlide(movedCount)
        triggerHaptic()

        if (PuzzleEngine.isSolved(newBoard)) {
            isWon = true
            prefs.clearInProgressGame()
            savedGame = null
            wonNewRecord = prefs.updateRecordIfBetter(selectedScale, elapsedSeconds, moves)
            recordsVersion++
            if (soundEnabled) soundEngine.playVictory()
            triggerHaptic(strong = true)
        } else {
            prefs.saveInProgressGame(selectedScale, newBoard, moves, elapsedSeconds)
        }
    }

    fun returnToMenu() {
        if (!isWon && moves > 0) {
            prefs.saveInProgressGame(selectedScale, board, moves, elapsedSeconds)
            savedGame = prefs.loadInProgressGame()
        }
        currentScreen = Screen.MENU
    }

    fun shareText(message: String, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun shareApp() {
        val directApkUrl = "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/latest/download/BlockPuzzle.apk"
        val msg = "¡Prueba Block Puzzle para Android! Rompecabezas deslizante con escalas 3×3 a 6×6, sonidos ASMR y Modo Oscuro.\nDescarga directa del APK:\n$directApkUrl"
        shareText(msg, "Compartir Block Puzzle")
    }

    fun shareVictoryResult() {
        val directApkUrl = "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/latest/download/BlockPuzzle.apk"
        val recordTag = if (wonNewRecord) " (¡Nuevo récord!)" else ""
        val msg = "¡Completé Block Puzzle ${selectedScale.label} (${selectedScale.difficulty}) en ${formatTime(elapsedSeconds)} y $moves movimientos!$recordTag\n¿Puedes superarme? Descarga directa:\n$directApkUrl"
        shareText(msg, "Compartir resultado")
    }

    fun checkUpdatesManually() {
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            val res = GitHubUpdater.checkForUpdate()
            checkingUpdate = false
            when (res) {
                is UpdateCheckResult.Available -> availableUpdate = res.info
                UpdateCheckResult.UpToDate -> Toast.makeText(
                    context,
                    "Ya tienes la última versión (v${BuildConfig.VERSION_NAME})",
                    Toast.LENGTH_SHORT
                ).show()
                is UpdateCheckResult.Error -> Toast.makeText(
                    context,
                    res.message,
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    BlockPuzzleTheme(darkMode = darkMode) {
        val palette = LocalBlockPuzzlePalette.current

        // Sincronizar color de íconos de la barra de estado con Modo Claro / Oscuro
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as? Activity)?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !darkMode
                    controller.isAppearanceLightNavigationBars = !darkMode
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            AnimatedContent(
                targetState = currentScreen,
                label = "screen_transition"
            ) { screen ->
                when (screen) {
                    Screen.MENU -> {
                        val records = remember(recordsVersion) {
                            BoardScale.entries.associateWith { prefs.getRecord(it) }
                        }
                        MainMenuScreen(
                            selectedScale = selectedScale,
                            records = records,
                            savedGame = savedGame,
                            darkMode = darkMode,
                            soundEnabled = soundEnabled,
                            hapticsEnabled = hapticsEnabled,
                            checkingUpdate = checkingUpdate,
                            onToggleDarkMode = {
                                darkMode = !darkMode
                                prefs.isDarkMode = darkMode
                            },
                            onShareApp = { shareApp() },
                            onSelectScale = { selectedScale = it },
                            onStartGame = { startNewGame(selectedScale) },
                            onResumeGame = { savedGame?.let { resumeSavedGame(it) } },
                            onToggleSound = {
                                soundEnabled = !soundEnabled
                                prefs.isSoundEnabled = soundEnabled
                                if (soundEnabled) soundEngine.playTileSlide(1)
                            },
                            onToggleHaptics = {
                                hapticsEnabled = !hapticsEnabled
                                prefs.isHapticsEnabled = hapticsEnabled
                                if (hapticsEnabled) triggerHaptic()
                            },
                            onCheckUpdate = { checkUpdatesManually() }
                        )
                    }

                    Screen.GAME -> {
                        val currentRecord = remember(recordsVersion, selectedScale) {
                            prefs.getRecord(selectedScale)
                        }
                        GameScreen(
                            scale = selectedScale,
                            board = board,
                            moves = moves,
                            elapsedSeconds = elapsedSeconds,
                            bestTimeSeconds = currentRecord.bestTimeSeconds,
                            onBackToMenu = { returnToMenu() },
                            onShuffle = { startNewGame(selectedScale) },
                            onTileTap = { index ->
                                if (!isWon) {
                                    PuzzleEngine.moveTile(board, selectedScale.size, index)?.let {
                                        applyMove(it.newBoard, it.movedTiles)
                                    }
                                }
                            },
                            onTileSwipe = { index, dRow, dCol ->
                                if (!isWon) {
                                    PuzzleEngine.moveInDirection(board, selectedScale.size, index, dRow, dCol)?.let {
                                        applyMove(it.newBoard, it.movedTiles)
                                    }
                                }
                            }
                        )
                    }
                }
            }

            // Celebración de confeti pastel al ganar
            if (currentScreen == Screen.GAME && isWon) {
                ConfettiOverlay()
                VictoryDialog(
                    scale = selectedScale,
                    moves = moves,
                    elapsedSeconds = elapsedSeconds,
                    isNewRecord = wonNewRecord,
                    onShareResult = { shareVictoryResult() },
                    onPlayAgain = { startNewGame(selectedScale) },
                    onBackToMenu = {
                        isWon = false
                        currentScreen = Screen.MENU
                    }
                )
            }

            // Diálogo de actualización desde GitHub Releases
            availableUpdate?.let { info ->
                UpdateDialog(
                    info = info,
                    isDownloading = isDownloadingUpdate,
                    progress = downloadProgress,
                    onDismiss = {
                        if (!isDownloadingUpdate) availableUpdate = null
                    },
                    onUpdateNow = {
                        if (isDownloadingUpdate) return@UpdateDialog
                        isDownloadingUpdate = true
                        downloadProgress = 0f
                        scope.launch {
                            val result = GitHubUpdater.downloadApk(context, info.apkDownloadUrl) { p ->
                                downloadProgress = p
                            }
                            isDownloadingUpdate = false
                            result.onSuccess { file ->
                                val launched = GitHubUpdater.launchApkInstaller(context, file)
                                if (!launched) {
                                    Toast.makeText(
                                        context,
                                        "Activa 'Instalar aplicaciones desconocidas' y vuelve a tocar Actualizar.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    availableUpdate = null
                                }
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    "Error al descargar la actualización. Intenta de nuevo.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun MainMenuScreen(
    selectedScale: BoardScale,
    records: Map<BoardScale, ScaleRecord>,
    savedGame: SavedGame?,
    darkMode: Boolean,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    checkingUpdate: Boolean,
    onToggleDarkMode: () -> Unit,
    onShareApp: () -> Unit,
    onSelectScale: (BoardScale) -> Unit,
    onStartGame: () -> Unit,
    onResumeGame: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onCheckUpdate: () -> Unit
) {
    val palette = LocalBlockPuzzlePalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Barra superior del menú: Compartir (izquierda) y Modo Claro / Oscuro (derecha)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onShareApp,
                shape = RoundedCornerShape(16.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                shadowElevation = 2.dp,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Compartir Block Puzzle",
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                onClick = onToggleDarkMode,
                shape = RoundedCornerShape(16.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                shadowElevation = 2.dp,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (darkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (darkMode) "Cambiar a modo claro" else "Cambiar a modo oscuro",
                        tint = if (darkMode) Color(0xFFFBBF24) else palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Logo 2×2 pastel y título
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        MiniLogoTile("1", PastelTiles[0])
                        MiniLogoTile("2", PastelTiles[1])
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        MiniLogoTile("3", PastelTiles[2])
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.emptySlot)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "Block Puzzle",
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                color = palette.textPrimary
            )
            Text(
                text = "Rompecabezas deslizante clásico",
                fontSize = 13.sp,
                color = palette.textMuted
            )
        }

        // Selector de escalas (3×3, 4×4, 5×5, 6×6)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ELIGE LA ESCALA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = palette.textMuted
                )
                Text(
                    text = "${selectedScale.label} · ${selectedScale.difficulty}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ScaleOptionCard(
                    scale = BoardScale.THREE,
                    record = records[BoardScale.THREE],
                    selected = selectedScale == BoardScale.THREE,
                    badgeColor = Color(0xFF10B981),
                    onClick = { onSelectScale(BoardScale.THREE) },
                    modifier = Modifier.weight(1f)
                )
                ScaleOptionCard(
                    scale = BoardScale.FOUR,
                    record = records[BoardScale.FOUR],
                    selected = selectedScale == BoardScale.FOUR,
                    badgeColor = palette.accent,
                    onClick = { onSelectScale(BoardScale.FOUR) },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ScaleOptionCard(
                    scale = BoardScale.FIVE,
                    record = records[BoardScale.FIVE],
                    selected = selectedScale == BoardScale.FIVE,
                    badgeColor = Color(0xFFF59E0B),
                    onClick = { onSelectScale(BoardScale.FIVE) },
                    modifier = Modifier.weight(1f)
                )
                ScaleOptionCard(
                    scale = BoardScale.SIX,
                    record = records[BoardScale.SIX],
                    selected = selectedScale == BoardScale.SIX,
                    badgeColor = Color(0xFFF43F5E),
                    onClick = { onSelectScale(BoardScale.SIX) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Botones de acción + ajustes rápidos + actualización GitHub
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (savedGame != null) {
                OutlinedButton(
                    onClick = onResumeGame,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, palette.accent),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Continuar ${savedGame.scale.label} (${formatTime(savedGame.elapsedSeconds)})",
                        fontWeight = FontWeight.Bold,
                        color = palette.accent
                    )
                }
            }

            Button(
                onClick = onStartGame,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 15.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Jugar ahora",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickToggleButton(
                    icon = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    label = if (soundEnabled) "ASMR: Sí" else "ASMR: No",
                    active = soundEnabled,
                    onClick = onToggleSound,
                    modifier = Modifier.weight(1f)
                )
                QuickToggleButton(
                    icon = Icons.Rounded.Vibration,
                    label = if (hapticsEnabled) "Vibrar: Sí" else "Vibrar: No",
                    active = hapticsEnabled,
                    onClick = onToggleHaptics,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = palette.cardBorder, modifier = Modifier.padding(top = 4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    fontSize = 12.sp,
                    color = palette.textMuted,
                    fontWeight = FontWeight.Medium
                )

                TextButton(
                    onClick = onCheckUpdate,
                    enabled = !checkingUpdate,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    if (checkingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (checkingUpdate) "Buscando..." else "Buscar actualización",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniLogoTile(number: String, style: com.blockpuzzle.app.ui.theme.PastelTileStyle) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.linearGradient(listOf(style.topColor, style.bottomColor)))
    ) {
        Text(
            text = number,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = style.textColor
        )
    }
}

@Composable
private fun ScaleOptionCard(
    scale: BoardScale,
    record: ScaleRecord?,
    selected: Boolean,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBlockPuzzlePalette.current
    val bestText = record?.bestTimeSeconds?.let { formatTime(it) } ?: "--:--"

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = palette.surfaceCard,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) palette.accent else palette.cardBorder
        ),
        shadowElevation = if (selected) 5.dp else 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = scale.label,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    color = palette.textPrimary
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = scale.difficulty,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${scale.tileCount} fichas · $bestText",
                fontSize = 11.sp,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickToggleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBlockPuzzlePalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.cardBorder),
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) palette.accent else palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GameScreen(
    scale: BoardScale,
    board: List<Int>,
    moves: Int,
    elapsedSeconds: Int,
    bestTimeSeconds: Int?,
    onBackToMenu: () -> Unit,
    onShuffle: () -> Unit,
    onTileTap: (Int) -> Unit,
    onTileSwipe: (index: Int, deltaRow: Int, deltaCol: Int) -> Unit
) {
    val palette = LocalBlockPuzzlePalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Barra superior limpia con íconos vectoriales nítidos y título centrado sin encimar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBackToMenu,
                shape = RoundedCornerShape(16.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                shadowElevation = 2.dp,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver al menú",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            ) {
                Text(
                    text = "Block Puzzle",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = palette.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = "${scale.label} · ${scale.difficulty}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent,
                    maxLines = 1
                )
            }

            Surface(
                onClick = onShuffle,
                shape = RoundedCornerShape(16.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                shadowElevation = 2.dp,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Mezclar tablero",
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Tarjetas de estadísticas
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCard(
                label = "MOVIMIENTOS",
                value = moves.toString(),
                highlight = false,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "TIEMPO",
                value = formatTime(elapsedSeconds),
                highlight = false,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "RÉCORD",
                value = bestTimeSeconds?.let { formatTime(it) } ?: "--:--",
                highlight = true,
                modifier = Modifier.weight(1f)
            )
        }

        // Marco físico del tablero (protagonista, sin píldoras inferiores)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = palette.boardTray,
                shadowElevation = if (palette.isDark) 12.dp else 10.dp,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Block Puzzle",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.badgeBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "PUZZLE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp,
                                color = palette.badgeText
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Cavidad física con fichas animadas con física de resorte suave
                    PhysicalPuzzleBoard(
                        size = scale.size,
                        board = board,
                        onTileTap = onTileTap,
                        onTileSwipe = onTileSwipe
                    )
                }
            }
        }

        // Espacio inferior limpio (sin píldoras de escala)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalBlockPuzzlePalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.cardBorder),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = palette.textMuted,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                color = if (highlight) palette.accent else palette.textPrimary,
                maxLines = 1
            )
        }
    }
}

/**
 * Tablero físico interactivo:
 * - Cada ficha se anima suavemente por su posición (offset X/Y) al deslizarse como en un juguete real.
 * - Soporta tanto toque rápido como gesto de empujar/deslizar con el dedo (swipe).
 * - Fichas solo con números + puntito sutil cuando ya está en su lugar correcto.
 */
@Composable
private fun PhysicalPuzzleBoard(
    size: Int,
    board: List<Int>,
    onTileTap: (Int) -> Unit,
    onTileSwipe: (index: Int, deltaRow: Int, deltaCol: Int) -> Unit
) {
    val palette = LocalBlockPuzzlePalette.current
    val spacing: Dp = if (size >= 6) 5.dp else if (size == 5) 6.dp else 8.dp
    val tileRadius: Dp = if (size >= 6) 9.dp else if (size == 5) 11.dp else 14.dp
    val numberFontSize = when (size) {
        3 -> 34.sp
        4 -> 26.sp
        5 -> 20.sp
        else -> 16.sp
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.boardWell)
            .padding(spacing)
    ) {
        val tileSize = (maxWidth - spacing * (size - 1)) / size
        val cellStep = tileSize + spacing

        // Fondo de ranuras vacías (para ver el hueco físico al mover las fichas)
        for (r in 0 until size) {
            for (c in 0 until size) {
                Box(
                    modifier = Modifier
                        .offset(x = cellStep * c, y = cellStep * r)
                        .size(tileSize)
                        .clip(RoundedCornerShape(tileRadius))
                        .background(palette.emptySlot)
                )
            }
        }

        // Fichas físicas numeradas (con key = número de ficha para que Compose anime su desplazamiento)
        for (tileNumber in 1 until size * size) {
            val currentIndex = board.indexOf(tileNumber)
            if (currentIndex < 0) continue

            key(size, tileNumber) {
                val row = currentIndex / size
                val col = currentIndex % size

                val animX by animateDpAsState(
                    targetValue = cellStep * col,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "tile_x_$tileNumber"
                )
                val animY by animateDpAsState(
                    targetValue = cellStep * row,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "tile_y_$tileNumber"
                )

                val origIdx = tileNumber - 1
                val colorIdx = ((origIdx / size) + (origIdx % size)) % PastelTiles.size
                val style = PastelTiles[colorIdx]
                val inCorrectPlace = PuzzleEngine.isTileInCorrectPlace(board, currentIndex)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset(x = animX, y = animY)
                        .size(tileSize)
                        .shadow(elevation = 3.dp, shape = RoundedCornerShape(tileRadius))
                        .clip(RoundedCornerShape(tileRadius))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(style.topColor, style.bottomColor)
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(tileRadius)
                        )
                        .clickable { onTileTap(currentIndex) }
                        .pointerInput(currentIndex, board) {
                            var accX = 0f
                            var accY = 0f
                            var swiped = false
                            val thresholdPx = 28f
                            detectDragGestures(
                                onDragStart = {
                                    accX = 0f
                                    accY = 0f
                                    swiped = false
                                },
                                onDrag = { change, dragAmount ->
                                    if (swiped) return@detectDragGestures
                                    accX += dragAmount.x
                                    accY += dragAmount.y
                                    if (abs(accX) > thresholdPx || abs(accY) > thresholdPx) {
                                        change.consume()
                                        swiped = true
                                        if (abs(accX) > abs(accY)) {
                                            onTileSwipe(currentIndex, 0, if (accX > 0f) 1 else -1)
                                        } else {
                                            onTileSwipe(currentIndex, if (accY > 0f) 1 else -1, 0)
                                        }
                                    }
                                }
                            )
                        }
                ) {
                    // Número limpio (solo números)
                    Text(
                        text = tileNumber.toString(),
                        fontSize = numberFontSize,
                        fontWeight = FontWeight.ExtraBold,
                        color = style.textColor,
                        textAlign = TextAlign.Center
                    )

                    // Puntito discreto en esquina cuando la ficha ya está en su lugar correcto
                    if (inCorrectPlace) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(if (size >= 6) 4.dp else 6.dp)
                                .size(if (size >= 6) 5.dp else 6.dp)
                                .clip(CircleShape)
                                .background(style.textColor.copy(alpha = 0.35f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VictoryDialog(
    scale: BoardScale,
    moves: Int,
    elapsedSeconds: Int,
    isNewRecord: Boolean,
    onShareResult: () -> Unit,
    onPlayAgain: () -> Unit,
    onBackToMenu: () -> Unit
) {
    val palette = LocalBlockPuzzlePalette.current

    AlertDialog(
        onDismissRequest = {},
        containerColor = palette.surfaceCard,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textMuted,
        icon = {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = Color(0xFFF59E0B),
                modifier = Modifier.size(38.dp)
            )
        },
        title = {
            Text(
                text = if (isNewRecord) "¡Nuevo récord!" else "¡Tablero completado!",
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Completaste la escala ${scale.label} (${scale.difficulty})",
                    textAlign = TextAlign.Center,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Tiempo: ${formatTime(elapsedSeconds)}  ·  Movimientos: $moves",
                    textAlign = TextAlign.Center,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onShareResult,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Compartir resultado",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onPlayAgain,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
            ) {
                Text("Jugar otra vez", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onBackToMenu) {
                Text("Menú", color = palette.textMuted, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun UpdateDialog(
    info: UpdateInfo,
    isDownloading: Boolean,
    progress: Float,
    onDismiss: () -> Unit,
    onUpdateNow: () -> Unit
) {
    val palette = LocalBlockPuzzlePalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceCard,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textMuted,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "Nueva versión v${info.versionName}",
                fontWeight = FontWeight.Black
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Qué hay de nuevo:",
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    fontSize = 13.sp
                )
                Text(
                    text = info.releaseNotes,
                    fontSize = 13.sp
                )
                if (isDownloading) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp)),
                        color = palette.accent
                    )
                    Text(
                        text = "Descargando actualización... ${(progress * 100).toInt()}%",
                        fontSize = 12.sp,
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                enabled = !isDownloading,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
            ) {
                Text(
                    text = if (isDownloading) "Descargando..." else "Actualizar",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(onClick = onDismiss) {
                    Text("Más tarde", color = palette.textMuted)
                }
            }
        }
    )
}

private fun formatTime(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return "%02d:%02d".format(mins, secs)
}

