package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UserStats
import com.example.game.*
import kotlinx.coroutines.launch

enum class Screen {
    MENU,
    PLAYING
}

// Fluent neon colors representing the bubbles
val BubbleColors = listOf(
    Color(0xFF22252C), // 0: Blank
    Color(0xFFFF4949), // 1: Red
    Color(0xFFFF923F), // 2: Orange
    Color(0xFFFFE03F), // 3: Yellow
    Color(0xFF4CFF4C), // 4: Green
    Color(0xFF3F8CFF), // 5: Blue
    Color(0xFFB54CFF), // 6: Purple
    Color(0xFF4CFFFF)  // 7: Cyan
)

val ColorblindSymbols = listOf(
    "",
    "❤", // Red
    "◆", // Orange
    "★", // Yellow
    "♣", // Green
    "●", // Blue
    "▲", // Purple
    "✦"  // Cyan
)

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun BubbleGameApp(viewModel: GameViewModel) {
    var currentScreen by remember { mutableStateOf(Screen.MENU) }
    val userStats by viewModel.userStats.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F111A)) // Dark space/arcade background
    ) {
        // Subtle moving space grid in background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridSpacing = 60.dp.toPx()
            val gridColor = Color(0xFF1B1D2E)
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += gridSpacing
            }
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += gridSpacing
            }
        }

        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                slideInVertically { it } + fadeIn() with slideOutVertically { -it } + fadeOut()
            }
        ) { screen ->
            when (screen) {
                Screen.MENU -> MainMenuScreen(
                    viewModel = viewModel,
                    userStats = userStats,
                    onStartGame = { mode, levelId ->
                        viewModel.setGameMode(mode)
                        viewModel.selectLevel(levelId)
                        viewModel.startGame()
                        currentScreen = Screen.PLAYING
                    }
                )
                Screen.PLAYING -> GamePlayScreen(
                    viewModel = viewModel,
                    gameState = gameState,
                    userStats = userStats,
                    onBackToMenu = {
                        viewModel.quitToMenu()
                        currentScreen = Screen.MENU
                    }
                )
            }
        }
    }
}

@Composable
fun MainMenuScreen(
    viewModel: GameViewModel,
    userStats: UserStats,
    onStartGame: (GameMode, Int) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showShop by remember { mutableStateOf(false) }
    var showLevels by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // Retrowave Bubble Shooter Title Logo
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                Text(
                    text = "BUBBLE",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 42.sp,
                        letterSpacing = 6.sp,
                        color = Color(0xFF4CFFFF)
                    ),
                    modifier = Modifier.offset(y = (-20).dp)
                )
                Text(
                    text = "SHOOTER",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 46.sp,
                        letterSpacing = 4.sp,
                        color = Color(0xFFFF4949)
                    ),
                    modifier = Modifier.offset(y = 20.dp)
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            // Coins display header
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF1A1F38))
                    .border(1.dp, Color(0xFF3F8CFF), RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.MonetizationOn,
                    contentDescription = "Coins",
                    tint = Color(0xFFFFE03F),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${userStats.coins} COINS",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Main Buttons Panel
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Classic Mode Button
                Button(
                    onClick = { showLevels = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3F8CFF)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(56.dp)
                        .shadow(8.dp, RoundedCornerShape(12.dp))
                        .testTag("classic_mode_btn")
                ) {
                    Icon(Icons.Filled.Games, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "CLASSIC CAMPAIGN",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Arcade Mode Button
                Button(
                    onClick = { onStartGame(GameMode.ARCADE, 1) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF923F)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(56.dp)
                        .shadow(8.dp, RoundedCornerShape(12.dp))
                        .testTag("arcade_mode_btn")
                ) {
                    Icon(Icons.Filled.Speed, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "ARCADE SURVIVAL",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Shop & Daily Rewards Button
                Row(
                    modifier = Modifier.fillMaxWidth(0.85f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { showShop = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A1F38)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .border(1.dp, Color(0xFF3F8CFF), RoundedCornerShape(12.dp))
                    ) {
                        Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = Color(0xFF4CFFFF))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SHOP", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }

                    val now = System.currentTimeMillis()
                    val canClaim = now - userStats.lastClaimedTimestamp >= 24 * 60 * 60 * 1000L
                    Button(
                        onClick = {
                            if (viewModel.claimDailyReward()) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Claimed 150 Coins Daily Reward!")
                                }
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Rewards claimed! Come back in 24 hours.")
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (canClaim) Color(0xFF4CFF4C) else Color(0xFF1A1F38)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .border(
                                1.dp,
                                if (canClaim) Color(0xFF4CFF4C) else Color(0xFF555555),
                                RoundedCornerShape(12.dp)
                            )
                    ) {
                        Icon(
                            Icons.Filled.CardGiftcard,
                            contentDescription = null,
                            tint = if (canClaim) Color.Black else Color(0xFFFFB23F)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (canClaim) "CLAIM!" else "CLAIMED",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (canClaim) Color.Black else Color.Gray
                        )
                    }
                }
            }

            // High Score & Accessibility Colorblind selector
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF141724)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "ARCADE HIGH SCORE: ${userStats.arcadeHighScore}",
                        color = Color(0xFFFE03F) ?: Color(0xFFFFE03F),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Colorblind Assist",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Applies distinct symbols inside colors",
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = userStats.colorblindMode,
                            onCheckedChange = { viewModel.changeColorblindMode(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF4CFFF4) ?: Color(0xFF4CFFFF),
                                checkedTrackColor = Color(0xFF1B1D2E)
                            )
                        )
                    }
                }
            }
        }
    }

    // Level Selector Bottom Sheet / Dialog
    if (showLevels) {
        AlertDialog(
            onDismissRequest = { showLevels = false },
            containerColor = Color(0xFF0F111A),
            title = {
                Text(
                    text = "SELECT CLASSIC LEVEL",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Box(modifier = Modifier.height(320.dp)) {
                    val levelsList = (1..60).toList()
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(levelsList) { lvl ->
                            val isUnlocked = lvl <= userStats.highestLevelUnlocked
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isUnlocked) Color(0xFF1A1F38) else Color(
                                            0xFF16161C
                                        )
                                    )
                                    .border(
                                        1.dp,
                                        if (isUnlocked) Color(0xFF3F8CFF) else Color(0xFF333333),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable(enabled = isUnlocked) {
                                        showLevels = false
                                        onStartGame(GameMode.CLASSIC, lvl)
                                    }
                                    .testTag("level_btn_${lvl}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isUnlocked) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "$lvl",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp
                                        )
                                        // Simple stars representation (1-3 stars)
                                        Row {
                                            Icon(
                                                Icons.Default.Star,
                                                contentDescription = null,
                                                tint = Color(0xFFFFE03F),
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Locked",
                                        tint = Color.Gray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLevels = false }) {
                    Text("CLOSE", color = Color(0xFFFF4949))
                }
            }
        )
    }

    // Shop Dialog
    if (showShop) {
        AlertDialog(
            onDismissRequest = { showShop = false },
            containerColor = Color(0xFF0F111A),
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BOOSTERS SHOP",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = Color(0xFFFFE03F))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${userStats.coins}", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    ShopItemRow(
                        name = "Fireball Booster",
                        desc = "Passes through and pops all bubbles vertically.",
                        cost = 150,
                        ownedCount = userStats.fireballsCount,
                        onBuy = {
                            if (!viewModel.buyBooster("fireball")) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Not enough coins!")
                                }
                            }
                        }
                    )

                    ShopItemRow(
                        name = "Bomb Booster",
                        desc = "Creates high impact explosions on hits.",
                        cost = 150,
                        ownedCount = userStats.bombsCount,
                        onBuy = {
                            if (!viewModel.buyBooster("bomb")) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Not enough coins!")
                                }
                            }
                        }
                    )

                    ShopItemRow(
                        name = "Laser Aim Extension",
                        desc = "Extends pointer line aiming with wall bounces.",
                        cost = 100,
                        ownedCount = userStats.lasersCount,
                        onBuy = {
                            if (!viewModel.buyBooster("laser")) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Not enough coins!")
                                }
                            }
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showShop = false }) {
                    Text("DONE", color = Color(0xFF3F8CFF))
                }
            }
        )
    }
}

@Composable
fun ShopItemRow(
    name: String,
    desc: String,
    cost: Int,
    ownedCount: Int,
    onBuy: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF141724))
            .border(1.dp, Color(0xFF2E324A), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(desc, color = Color.Gray, fontSize = 11.sp, lineHeight = 14.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Owned: $ownedCount", color = Color(0xFF4CFFFF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        
        Spacer(modifier = Modifier.width(8.dp))

        Button(
            onClick = onBuy,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3F8CFF)),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.height(38.dp)
        ) {
            Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = Color(0xFFFFE03F), modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("$cost", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
    }
}

@Composable
fun GamePlayScreen(
    viewModel: GameViewModel,
    gameState: ActiveGameState,
    userStats: UserStats,
    onBackToMenu: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var isPaused by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .statusBarsPadding(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackToMenu,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF1A1F38))
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (viewModel.gameMode.collectAsStateWithLifecycle().value == GameMode.CLASSIC) {
                            "LEVEL ${viewModel.activeLevelId.collectAsStateWithLifecycle().value}"
                        } else {
                            "ARCADE SURVIVAL"
                        },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "SCORE: ${gameState.score}",
                        color = Color(0xFF4CFFFF),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                IconButton(
                    onClick = {
                        isPaused = true
                        viewModel.pauseGame()
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF1A1F38))
                ) {
                    Icon(Icons.Default.Pause, contentDescription = "Pause", tint = Color.White)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Main Interactive Physics Arena Container
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(0.95f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0A0C16))
                    .border(2.dp, Color(0xFF1B1D2E), RoundedCornerShape(16.dp))
            ) {
                // Interactive Gameplay canvas
                GameCanvas(
                    gameState = gameState,
                    viewModel = viewModel,
                    colorblindMode = userStats.colorblindMode,
                    modifier = Modifier.fillMaxSize()
                )

                // Message notifications / combo alerts
                if (gameState.msgNotification.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC1A1F38))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = gameState.msgNotification,
                            color = Color(0xFFFF923F),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom shooter control panel: swaps previews & triggers fireballs/bombs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Fireball Booster Button
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { viewModel.activateFireballBooster() },
                        enabled = userStats.fireballsCount > 0,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(
                                if (gameState.currentFireballActive) Color(0xFFFF4949)
                                else if (userStats.fireballsCount > 0) Color(0xFF1A1F38)
                                else Color(0xFF16161C)
                            )
                            .border(
                                1.dp,
                                if (gameState.currentFireballActive) Color.White else Color(0xFF888888),
                                CircleShape
                            )
                            .testTag("fireball_btn")
                    ) {
                        Icon(
                            Icons.Default.Whatshot,
                            contentDescription = "Fireball",
                            tint = if (gameState.currentFireballActive) Color.White else Color(0xFFFF4949)
                        )
                    }
                    Text(
                        text = "Fireball (${userStats.fireballsCount})",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Bubble Loading / Swap Control
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF141724))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    // Ammo Loaded (Active Color)
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(BubbleColors[gameState.currentShooterBubble.colorIndex]),
                        contentAlignment = Alignment.Center
                    ) {
                        if (userStats.colorblindMode) {
                            Text(
                                text = ColorblindSymbols[gameState.currentShooterBubble.colorIndex],
                                color = Color.Black,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Swap Button
                    IconButton(
                        onClick = { viewModel.swapShooterBubbles() },
                        modifier = Modifier.size(28.dp).testTag("swap_btn")
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap", tint = Color.LightGray)
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Next ammo queue
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(
                                BubbleColors[gameState.nextShooterBubble.colorIndex].copy(
                                    alpha = 0.5f
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (userStats.colorblindMode) {
                            Text(
                                text = ColorblindSymbols[gameState.nextShooterBubble.colorIndex],
                                color = Color.Black.copy(alpha = 0.5f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Bomb Booster Button
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { viewModel.activateBombBooster() },
                        enabled = userStats.bombsCount > 0,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(
                                if (gameState.currentBombActive) Color(0xFFFF923F)
                                else if (userStats.bombsCount > 0) Color(0xFF1A1F38)
                                else Color(0xFF16161C)
                            )
                            .border(
                                1.dp,
                                if (gameState.currentBombActive) Color.White else Color(0xFF888888),
                                CircleShape
                            )
                            .testTag("bomb_btn")
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = "Bomb",
                            tint = if (gameState.currentBombActive) Color.Black else Color(0xFFFF923F)
                        )
                    }
                    Text(
                        text = "Bomb (${userStats.bombsCount})",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Laser Aim Guide Button
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { viewModel.activateLaserBooster() },
                        enabled = userStats.lasersCount > 0,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(
                                if (gameState.currentLaserActive) Color(0xFF4CFFFF)
                                else if (userStats.lasersCount > 0) Color(0xFF1A1F38)
                                else Color(0xFF16161C)
                            )
                            .border(
                                1.dp,
                                if (gameState.currentLaserActive) Color.White else Color(0xFF888888),
                                CircleShape
                            )
                    ) {
                        Icon(
                            Icons.Default.Gesture,
                            contentDescription = "Laser",
                            tint = if (gameState.currentLaserActive) Color.Black else Color(0xFF4CFFFF)
                        )
                    }
                    Text(
                        text = "Laser (${userStats.lasersCount})",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    // GAME OVER Dialog Overlay
    if (gameState.gameStatus == GameStatus.GAME_OVER) {
        AlertDialog(
            onDismissRequest = { /* No dismiss allowed to bypass */ },
            containerColor = Color(0xFF0F111A),
            title = {
                Text(
                    text = "GAME OVER!",
                    color = Color(0xFFFF4949),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Filled.SentimentDissatisfied,
                        contentDescription = "Sad",
                        tint = Color(0xFFFF4949),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "FINAL SCORE: ${gameState.score}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Bubbles reached bottom threshold. Fire sharper next time!",
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Button(
                        onClick = onBackToMenu,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A1F38))
                    ) {
                        Text("MENU")
                    }
                    Button(
                        onClick = { viewModel.startGame() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF923F))
                    ) {
                        Text("RETRY")
                    }
                }
            }
        )
    }

    // LEVEL CLEAR Dialog Overlay
    if (gameState.gameStatus == GameStatus.LEVEL_CLEAR) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = Color(0xFF0F111A),
            title = {
                Text(
                    text = "VICTORY !!",
                    color = Color(0xFF4CFF4C),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFFE03F), modifier = Modifier.size(32.dp))
                        Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFFE03F), modifier = Modifier.size(42.dp))
                        Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFFE03F), modifier = Modifier.size(32.dp))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "VICTORY SCORE: ${gameState.score}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "You cleared all bubbles! Unlocked next level & earned coins.",
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Button(
                        onClick = onBackToMenu,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A1F38))
                    ) {
                        Text("MENU")
                    }
                    Button(
                        onClick = {
                            val nextLvl = (viewModel.activeLevelId.value + 1).coerceAtMost(60)
                            viewModel.selectLevel(nextLvl)
                            viewModel.startGame()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CFF4C))
                    ) {
                        Text("NEXT", color = Color.Black)
                    }
                }
            }
        )
    }

    // PAUSED Overlay Dialog
    if (isPaused) {
        AlertDialog(
            onDismissRequest = {
                isPaused = false
                viewModel.resumeGame()
            },
            containerColor = Color(0xFF0F111A),
            title = {
                Text(
                    text = "GAME PAUSED",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "Classic retro shooting holds for you. Ready to resume?",
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Button(
                        onClick = {
                            isPaused = false
                            onBackToMenu()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A1F38))
                    ) {
                        Text("QUIT")
                    }

                    Button(
                        onClick = {
                            isPaused = false
                            viewModel.resumeGame()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3F8CFF))
                    ) {
                        Text("RESUME")
                    }
                }
            }
        )
    }
}

@Composable
fun GameCanvas(
    gameState: ActiveGameState,
    viewModel: GameViewModel,
    colorblindMode: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(gameState.gameStatus) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val relativeX = offset.x * (BubblePhysics.ARENA_WIDTH / size.width)
                        val relativeY = offset.y * (BubblePhysics.ARENA_HEIGHT / size.height)
                        viewModel.updateAim(relativeX, relativeY, true)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val relativeX = change.position.x * (BubblePhysics.ARENA_WIDTH / size.width)
                        val relativeY = change.position.y * (BubblePhysics.ARENA_HEIGHT / size.height)
                        viewModel.updateAim(relativeX, relativeY, true)
                    },
                    onDragEnd = {
                        viewModel.fireBubble()
                    },
                    onDragCancel = {
                        viewModel.updateAim(180f, 0f, false)
                    }
                )
            }
            .pointerInput(gameState.gameStatus) {
                // Also support quick single taps pointing and shooting directly!
                detectTapGestures { offset ->
                    val relativeX = offset.x * (BubblePhysics.ARENA_WIDTH / size.width)
                    val relativeY = offset.y * (BubblePhysics.ARENA_HEIGHT / size.height)
                    viewModel.updateAim(relativeX, relativeY, false)
                    viewModel.fireBubble()
                }
            }
    ) {
        val scaleX = size.width / BubblePhysics.ARENA_WIDTH
        val scaleY = size.height / BubblePhysics.ARENA_HEIGHT
        
        // Draw bottom dead line (row 12 threshold limit)
        val deadLineY = 12 * BubblePhysics.ROW_HEIGHT + BubblePhysics.BUBBLE_RADIUS
        drawLine(
            color = Color(0xFFFF4949).copy(alpha = 0.4f),
            start = Offset(0f, deadLineY * scaleY),
            end = Offset(size.width, deadLineY * scaleY),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        )

        // Draw aiming laser line if aiming
        if (gameState.isAiming || gameState.currentLaserActive) {
            drawAimingLaser(gameState, scaleX, scaleY)
        }

        // Draw static grid bubbles
        for ((coords, bubble) in gameState.grid) {
            if (bubble.colorIndex > 0) {
                val center = BubblePhysics.getBubbleCenter(coords.first, coords.second)
                drawBubbleCircle(
                    center = center,
                    colIndex = bubble.colorIndex,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    colorblindMode = colorblindMode,
                    radius = BubblePhysics.BUBBLE_RADIUS
                )
            }
        }

        // Draw launched flying bubble if any
        val launchP = gameState.launchedPos
        val launchB = gameState.launchedBubble
        if (launchP != null && launchB != null) {
            if (launchB.isFireball) {
                // Fireball render (flaming gradient)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color(0xFFFFE03F), Color(0xFFFF4949)),
                        center = Offset(launchP.x * scaleX, launchP.y * scaleY),
                        radius = BubblePhysics.BUBBLE_RADIUS * scaleX * 1.3f
                    ),
                    center = Offset(launchP.x * scaleX, launchP.y * scaleY),
                    radius = BubblePhysics.BUBBLE_RADIUS * scaleX * 1.2f
                )
            } else if (launchB.isBomb) {
                // Bomb render (metallic bomb with danger symbols)
                drawCircle(
                    color = Color.DarkGray,
                    center = Offset(launchP.x * scaleX, launchP.y * scaleY),
                    radius = BubblePhysics.BUBBLE_RADIUS * scaleX
                )
                drawCircle(
                    color = Color(0xFFFF923F),
                    center = Offset(launchP.x * scaleX, launchP.y * scaleY),
                    radius = BubblePhysics.BUBBLE_RADIUS * scaleX * 0.4f
                )
            } else {
                drawBubbleCircle(
                    center = launchP,
                    colIndex = launchB.colorIndex,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    colorblindMode = colorblindMode,
                    radius = BubblePhysics.BUBBLE_RADIUS
                )
            }
        }

        // Draw shooter gun base $(180c, 560c)$
        drawShooterGun(gameState.aimAngle, scaleX, scaleY, gameState)

        // Draw popping particles
        for (p in gameState.particles) {
            drawCircle(
                color = BubbleColors[p.color].copy(alpha = p.alpha),
                center = Offset(p.x * scaleX, p.y * scaleY),
                radius = p.size * scaleX * p.alpha
            )
        }
    }
}

fun DrawScope.drawAimingLaser(gameState: ActiveGameState, scaleX: Float, scaleY: Float) {
    val laserColor = if (gameState.currentLaserActive) Color(0xFF4CFFFF) else Color(0xFFFF4949).copy(alpha = 0.7f)
    var start = Point2D(180f, 540f)
    var angle = gameState.aimAngle
    
    var dx = kotlin.math.cos(angle)
    var dy = kotlin.math.sin(angle)

    var currentDist = 0f
    val maxDist = if (gameState.currentLaserActive) 1000f else 320f
    val step = 10f

    val points = mutableListOf<Point2D>()
    points.add(start)

    var curPos = start
    while (currentDist < maxDist) {
        val nextX = curPos.x + dx * step
        val nextY = curPos.y + dy * step
        
        // Check side reflections
        if (nextX <= BubblePhysics.BUBBLE_RADIUS) {
            dx = -dx
        } else if (nextX >= BubblePhysics.ARENA_WIDTH - BubblePhysics.BUBBLE_RADIUS) {
            dx = -dx
        }

        curPos = Point2D(nextX, nextY)
        points.add(curPos)
        currentDist += step
        
        // Stop tracing if we hit top wall
        if (curPos.y <= BubblePhysics.BUBBLE_RADIUS) break
    }

    // Draw traceable segments as small dots
    for (i in 0 until points.size step 2) {
        val p = points[i]
        drawCircle(
            color = laserColor,
            center = Offset(p.x * scaleX, p.y * scaleY),
            radius = 3.5f * scaleX
        )
    }
}

fun DrawScope.drawBubbleCircle(
    center: Point2D,
    colIndex: Int,
    scaleX: Float,
    scaleY: Float,
    colorblindMode: Boolean,
    radius: Float
) {
    val px = center.x * scaleX
    val py = center.y * scaleY
    val radPx = radius * scaleX

    val bubbleColor = BubbleColors.getOrElse(colIndex) { Color.Gray }

    // Glowy radial gradients
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.9f), bubbleColor, bubbleColor.copy(alpha = 0.4f)),
            center = Offset(px - radPx * 0.35f, py - radPx * 0.35f),
            radius = radPx * 1.2f
        ),
        center = Offset(px, py),
        radius = radPx
    )

    // Dark ring contour
    drawCircle(
        color = Color.Black.copy(alpha = 0.25f),
        center = Offset(px, py),
        radius = radPx,
        style = Stroke(width = 1.5f.dp.toPx())
    )

    // Accessibility symbols overlay
    if (colorblindMode && colIndex in 1..7) {
        val textStr = ColorblindSymbols[colIndex]
        
        // Draw small shadow/outline to make symbol perfectly crisp
        val textPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 14.dp.toPx()
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            textAlign = android.graphics.Paint.Align.CENTER
        }
        drawContext.canvas.nativeCanvas.drawText(
            textStr,
            px,
            py + 5.dp.toPx(),
            textPaint
        )

        val textPaintFore = android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 13.dp.toPx()
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            textAlign = android.graphics.Paint.Align.CENTER
        }
        drawContext.canvas.nativeCanvas.drawText(
            textStr,
            px,
            py + 4.dp.toPx(),
            textPaintFore
        )
    }
}

fun DrawScope.drawShooterGun(
    angle: Float,
    scaleX: Float,
    scaleY: Float,
    gameState: ActiveGameState
) {
    val ox = 180f * scaleX
    val oy = 560f * scaleY
    
    // Shooter pointer tube
    val l = 38f
    val tipX = ox + kotlin.math.cos(angle) * l * scaleX
    val tipY = oy + kotlin.math.sin(angle) * l * scaleY

    // Draw nozzle tube
    drawLine(
        color = Color(0xFF1B1D2E),
        start = Offset(ox, oy),
        end = Offset(tipX, tipY),
        strokeWidth = 14f * scaleX,
        cap = StrokeCap.Round
    )

    drawLine(
        color = if (gameState.currentFireballActive) Color(0xFFFF4949)
                else if (gameState.currentBombActive) Color(0xFFFF923F)
                else Color(0xFF3F8CFF),
        start = Offset(ox, oy),
        end = Offset(tipX, tipY),
        strokeWidth = 8f * scaleX,
        cap = StrokeCap.Round
    )

    // Draw solid shooter base ring
    drawCircle(
        color = Color(0xFF1A1F38),
        center = Offset(ox, oy),
        radius = 22f * scaleX
    )
    drawCircle(
        color = Color(0xFF3F8CFF),
        center = Offset(ox, oy),
        radius = 18f * scaleX,
        style = Stroke(width = 3f * scaleX)
    )
}
