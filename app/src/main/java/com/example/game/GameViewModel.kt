package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Random

enum class GameMode {
    CLASSIC,
    ARCADE
}

enum class GameStatus {
    MENU,
    PLAYING,
    PAUSED,
    GAME_OVER,
    LEVEL_CLEAR
}

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val color: Int,
    val alpha: Float = 1.0f,
    val size: Float = 6f
)

data class ActiveGameState(
    val grid: Map<Pair<Int, Int>, Bubble> = emptyMap(),
    val currentShooterBubble: Bubble = Bubble(1),
    val nextShooterBubble: Bubble = Bubble(2),
    val launchedPos: Point2D? = null,
    val launchedVel: Point2D? = null,
    val launchedBubble: Bubble? = null,
    val aimAngle: Float = -Math.PI.toFloat() / 2f, // pointing straight up
    val isAiming: Boolean = false,
    val score: Int = 0,
    val shotsCount: Int = 0,
    val consecutivePops: Int = 0,
    val gameStatus: GameStatus = GameStatus.MENU,
    val msgNotification: String = "",
    val particles: List<Particle> = emptyList(),
    val currentFireballActive: Boolean = false,
    val currentBombActive: Boolean = false,
    val currentLaserActive: Boolean = false
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: GameRepository
    val userStats: StateFlow<UserStats>
    
    private val _activeLevelId = MutableStateFlow(1)
    val activeLevelId = _activeLevelId.asStateFlow()

    private val _gameMode = MutableStateFlow(GameMode.CLASSIC)
    val gameMode = _gameMode.asStateFlow()

    // Active state of current play session
    private val _gameState = MutableStateFlow(ActiveGameState())
    val gameState = _gameState.asStateFlow()

    private val rand = Random()
    private var gameLoopJob: Job? = null

    init {
        val database = GameDatabase.getDatabase(application)
        repository = GameRepository(database.gameDao())
        
        userStats = repository.userStats.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserStats()
        )

        // Trigger safe statistical initialize on start
        viewModelScope.launch {
            repository.getOrInitializeStats()
        }
    }

    fun selectLevel(levelId: Int) {
        _activeLevelId.value = levelId
    }

    fun setGameMode(mode: GameMode) {
        _gameMode.value = mode
    }

    fun changeColorblindMode(enabled: Boolean) {
        viewModelScope.launch {
            val stats = userStats.value
            repository.saveStats(stats.copy(colorblindMode = enabled))
        }
    }

    fun claimDailyReward(): Boolean {
        val stats = userStats.value
        val now = System.currentTimeMillis()
        val oneDayMillis = 24 * 60 * 60 * 1000L
        
        if (now - stats.lastClaimedTimestamp >= oneDayMillis) {
            val bonusCoins = 150
            val newConsecutive = if (now - stats.lastClaimedTimestamp < 2 * oneDayMillis) {
                stats.consecutiveDays + 1
            } else {
                1
            }
            viewModelScope.launch {
                repository.saveStats(
                    stats.copy(
                        coins = stats.coins + bonusCoins,
                        consecutiveDays = newConsecutive,
                        lastClaimedTimestamp = now
                    )
                )
            }
            return true
        }
        return false
    }

    /**
     * Start playing a selected level (Classic) or infinite progression (Arcade)
     */
    fun startGame() {
        stopGameLoop()
        
        val initialGrid = if (_gameMode.value == GameMode.CLASSIC) {
            LevelGenerator.generateLevel(_activeLevelId.value)
        } else {
            // Arcade mode: generate level based on high score or 1
            LevelGenerator.generateLevel(1)
        }

        val firstColor = pickRandomColorFromGrid(initialGrid)
        val secondColor = pickRandomColorFromGrid(initialGrid)

        _gameState.value = ActiveGameState(
            grid = initialGrid,
            currentShooterBubble = Bubble(firstColor),
            nextShooterBubble = Bubble(secondColor),
            gameStatus = GameStatus.PLAYING,
            score = 0,
            shotsCount = 0,
            particles = emptyList()
        )

        startGameLoop()
    }

    fun pauseGame() {
        if (_gameState.value.gameStatus == GameStatus.PLAYING) {
            _gameState.value = _gameState.value.copy(gameStatus = GameStatus.PAUSED)
        }
    }

    fun resumeGame() {
        if (_gameState.value.gameStatus == GameStatus.PAUSED) {
            _gameState.value = _gameState.value.copy(gameStatus = GameStatus.PLAYING)
        }
    }

    fun quitToMenu() {
        stopGameLoop()
        _gameState.value = _gameState.value.copy(gameStatus = GameStatus.MENU)
    }

    /**
     * Swap current shooter bubble with the previewed next bubble
     */
    fun swapShooterBubbles() {
        val currState = _gameState.value
        if (currState.gameStatus != GameStatus.PLAYING || currState.launchedPos != null) return

        _gameState.value = currState.copy(
            currentShooterBubble = currState.nextShooterBubble,
            nextShooterBubble = currState.currentShooterBubble
        )
    }

    /**
     * Update target shooting angle from drag position
     */
    fun updateAim(touchX: Float, touchY: Float, isAiming: Boolean) {
        val currState = _gameState.value
        if (currState.gameStatus != GameStatus.PLAYING || currState.launchedPos != null) return

        // Shooter origin $(180f, 560f)$
        val dx = touchX - 180f
        val dy = touchY - 560f
        
        // Clamping to avoid shooting backwards
        var angle = kotlin.math.atan2(dy, dx)
        
        // Clamp between -2.95 (leftwards limit) and -0.19 (rightwards limit)
        angle = angle.coerceIn(-2.95f, -0.19f)

        _gameState.value = currState.copy(
            aimAngle = angle,
            isAiming = isAiming
        )
    }

    /**
     * Fire the bubble at the current aim angle
     */
    fun fireBubble() {
        val currState = _gameState.value
        if (currState.gameStatus != GameStatus.PLAYING || currState.launchedPos != null) return

        val speed = 15f
        val vx = kotlin.math.cos(currState.aimAngle) * speed
        val vy = kotlin.math.sin(currState.aimAngle) * speed

        SoundSynth.playShoot()

        val activeBubble = if (currState.currentFireballActive) {
            Bubble(0, isFireball = true)
        } else if (currState.currentBombActive) {
            Bubble(0, isBomb = true)
        } else {
            currState.currentShooterBubble
        }

        _gameState.value = currState.copy(
            launchedPos = Point2D(180f, 540f),
            launchedVel = Point2D(vx, vy),
            launchedBubble = activeBubble,
            isAiming = false,
            shotsCount = currState.shotsCount + 1,
            currentFireballActive = false, // Consume
            currentBombActive = false      // Consume
        )
    }

    /**
     * Buy Booster
     */
    fun buyBooster(type: String): Boolean {
        val stats = userStats.value
        val cost = when (type) {
            "fireball" -> 150
            "bomb" -> 150
            "laser" -> 100
            else -> 0
        }

        if (stats.coins >= cost) {
            viewModelScope.launch {
                val updated = when (type) {
                    "fireball" -> stats.copy(coins = stats.coins - cost, fireballsCount = stats.fireballsCount + 1)
                    "bomb" -> stats.copy(coins = stats.coins - cost, bombsCount = stats.bombsCount + 1)
                    "laser" -> stats.copy(coins = stats.coins - cost, lasersCount = stats.lasersCount + 1)
                    else -> stats
                }
                repository.saveStats(updated)
            }
            return true
        }
        return false
    }

    fun activateFireballBooster(): Boolean {
        val stats = userStats.value
        val currState = _gameState.value
        if (currState.launchedPos != null || currState.gameStatus != GameStatus.PLAYING) return false
        if (stats.fireballsCount > 0 && !currState.currentFireballActive) {
            viewModelScope.launch {
                repository.saveStats(stats.copy(fireballsCount = stats.fireballsCount - 1))
            }
            _gameState.value = currState.copy(
                currentFireballActive = true,
                currentBombActive = false
            )
            return true
        }
        return false
    }

    fun activateBombBooster(): Boolean {
        val stats = userStats.value
        val currState = _gameState.value
        if (currState.launchedPos != null || currState.gameStatus != GameStatus.PLAYING) return false
        if (stats.bombsCount > 0 && !currState.currentBombActive) {
            viewModelScope.launch {
                repository.saveStats(stats.copy(bombsCount = stats.bombsCount - 1))
            }
            _gameState.value = currState.copy(
                currentBombActive = true,
                currentFireballActive = false
            )
            return true
        }
        return false
    }

    fun activateLaserBooster(): Boolean {
        val stats = userStats.value
        val currState = _gameState.value
        if (currState.launchedPos != null || currState.gameStatus != GameStatus.PLAYING) return false
        if (stats.lasersCount > 0 && !currState.currentLaserActive) {
            viewModelScope.launch {
                repository.saveStats(stats.copy(lasersCount = stats.lasersCount - 1))
            }
            _gameState.value = currState.copy(
                currentLaserActive = true
            )
            return true
        }
        return false
    }

    // Pick a random bubble color index that exists on active grid
    private fun pickRandomColorFromGrid(grid: Map<Pair<Int, Int>, Bubble>): Int {
        val activeColors = grid.values.map { it.colorIndex }.filter { it in 1..7 }.distinct()
        return if (activeColors.isNotEmpty()) {
            activeColors[rand.nextInt(activeColors.size)]
        } else {
            rand.nextInt(5) + 1 // Default to 5 basic colors
        }
    }

    private fun startGameLoop() {
        gameLoopJob = viewModelScope.launch {
            while (true) {
                delay(16) // ~60fps updates
                val state = _gameState.value
                if (state.gameStatus == GameStatus.PLAYING) {
                    updatePhysics()
                }
            }
        }
    }

    private fun stopGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = null
    }

    private fun updatePhysics() {
        val state = _gameState.value
        val pos = state.launchedPos
        val vel = state.launchedVel
        val bubble = state.launchedBubble

        // Update particles fade
        val updatedParticles = state.particles.mapNotNull {
            if (it.alpha <= 0.05f) null else it.copy(
                x = it.x + it.vx,
                y = it.y + it.vy,
                alpha = it.alpha - 0.04f
            )
        }

        if (pos != null && vel != null && bubble != null) {
            // Move bubble
            var nextX = pos.x + vel.x
            val nextY = pos.y + vel.y
            var nextVx = vel.x

            // Side wall bounce
            if (nextX <= BubblePhysics.BUBBLE_RADIUS) {
                nextX = BubblePhysics.BUBBLE_RADIUS
                nextVx = -vel.x
                SoundSynth.playDrop() // Cute bounce beep
            } else if (nextX >= BubblePhysics.ARENA_WIDTH - BubblePhysics.BUBBLE_RADIUS) {
                nextX = BubblePhysics.ARENA_WIDTH - BubblePhysics.BUBBLE_RADIUS
                nextVx = -vel.x
                SoundSynth.playDrop() // Cute bounce beep
            }

            val nextPos = Point2D(nextX, nextY)

            if (bubble.isFireball) {
                // FIREBALL: rolls through all bubbles, popping everything in collision trajectory
                val collidesWith = mutableListOf<Pair<Int, Int>>()
                for ((coords, b) in state.grid) {
                    if (b.colorIndex > 0) {
                        val center = BubblePhysics.getBubbleCenter(coords.first, coords.second)
                        if (BubblePhysics.getDistance(nextPos, center) <= BubblePhysics.BUBBLE_DIAMETER) {
                            collidesWith.add(coords)
                        }
                    }
                }

                val newGrid = state.grid.toMutableMap()
                var newlyPoppedScore = 0
                val fireballParticles = state.particles.toMutableList()
                
                for (coords in collidesWith) {
                    val b = newGrid[coords]
                    if (b != null && b.colorIndex > 0) {
                        newGrid.remove(coords)
                        newlyPoppedScore += 15
                        SoundSynth.playPop()
                        // Add particle burst
                        val center = BubblePhysics.getBubbleCenter(coords.first, coords.second)
                        val colorRes = b.colorIndex
                        repeat(5) {
                            fireballParticles.add(
                                Particle(
                                    x = center.x,
                                    y = center.y,
                                    vx = (rand.nextFloat() - 0.5f) * 6f,
                                    vy = (rand.nextFloat() - 0.5f) * 6f,
                                    color = colorRes
                                )
                            )
                        }
                    }
                }

                // If fireball flies off screen
                if (nextPos.y <= 0) {
                    // Check floating bubbles
                    val floaters = BubblePhysics.findFloatingBubbles(newGrid)
                    for (floater in floaters) {
                        newGrid.remove(floater)
                        newlyPoppedScore += 25
                    }

                    // Done with fireball launch
                    val nextShooter = pickRandomColorFromGrid(newGrid)
                    
                    _gameState.value = state.copy(
                        launchedPos = null,
                        launchedVel = null,
                        launchedBubble = null,
                        currentShooterBubble = state.nextShooterBubble,
                        nextShooterBubble = Bubble(nextShooter),
                        grid = newGrid,
                        score = state.score + newlyPoppedScore,
                        particles = fireballParticles + updatedParticles
                    )
                    checkLevelCompletion()
                } else {
                    _gameState.value = state.copy(
                        launchedPos = nextPos,
                        launchedVel = Point2D(nextVx, vel.y),
                        grid = newGrid,
                        score = state.score + newlyPoppedScore,
                        particles = fireballParticles + updatedParticles
                    )
                }

            } else {
                // NORMAL OR BOMB BUBBLE: Standard collision snapping
                val collides = BubblePhysics.checkCollision(nextPos, state.grid)
                if (collides) {
                    val slot = BubblePhysics.findClosestEmptyGridSlot(nextPos, state.grid)
                    val newGrid = state.grid.toMutableMap()
                    
                    val newParticles = state.particles.toMutableList()
                    var addedScore = 0
                    var notificationMsg = ""
                    var consecutivePopsCount = state.consecutivePops

                    if (bubble.isBomb) {
                        SoundSynth.playBomb()
                        // Explode in radius 2
                        val center = BubblePhysics.getBubbleCenter(slot.first, slot.second)
                        
                        // Particle ring
                        repeat(16) { i ->
                            val theta = (i * Math.PI * 2 / 16).toFloat()
                            val speedP = 4f + rand.nextFloat() * 4f
                            newParticles.add(
                                Particle(
                                    x = center.x,
                                    y = center.y,
                                    vx = kotlin.math.cos(theta) * speedP,
                                    vy = kotlin.math.sin(theta) * speedP,
                                    color = 2 // orange explosion themed
                                )
                            )
                        }

                        // Collect target tiles
                        val triggerSet = mutableSetOf<Pair<Int, Int>>()
                        triggerSet.add(slot)
                        val n1 = BubblePhysics.getNeighbors(slot.first, slot.second)
                        triggerSet.addAll(n1)
                        for (nb in n1) {
                            triggerSet.addAll(BubblePhysics.getNeighbors(nb.first, nb.second))
                        }

                        // Remove from grid
                        for (t in triggerSet) {
                            val targetBubble = newGrid[t]
                            if (targetBubble != null && targetBubble.colorIndex > 0) {
                                newGrid.remove(t)
                                addedScore += 15
                            }
                        }

                    } else {
                        // Place bubble
                        newGrid[slot] = bubble
                        
                        // Check pop matches
                        val matches = BubblePhysics.findConnectedMatches(slot.first, slot.second, newGrid)
                        if (matches.size >= 3) {
                            SoundSynth.playPop()
                            consecutivePopsCount++

                            for (m in matches) {
                                newGrid.remove(m)
                                val center = BubblePhysics.getBubbleCenter(m.first, m.second)
                                repeat(5) {
                                    newParticles.add(
                                        Particle(
                                            x = center.x,
                                            y = center.y,
                                            vx = (rand.nextFloat() - 0.5f) * 6f,
                                            vy = (rand.nextFloat() - 0.5f) * 6f,
                                            color = bubble.colorIndex
                                        )
                                    )
                                }
                            }
                            addedScore += matches.size * 10

                            // 7 pops in a row fireball unlock
                            if (consecutivePopsCount >= 7) {
                                consecutivePopsCount = 0
                                incrementBooster("fireball")
                                notificationMsg = "FIREBALL UNLOCKED!"
                                SoundSynth.playWin()
                            }
                        } else {
                            consecutivePopsCount = 0 // Reset streak
                        }
                    }

                    // Find and drop floating bubbles
                    val floaters = BubblePhysics.findFloatingBubbles(newGrid)
                    if (floaters.isNotEmpty()) {
                        SoundSynth.playDrop()
                        for (f in floaters) {
                            val droppedBubble = newGrid[f]
                            if (droppedBubble != null) {
                                newGrid.remove(f)
                                addedScore += 20
                                val center = BubblePhysics.getBubbleCenter(f.first, f.second)
                                repeat(3) {
                                    newParticles.add(
                                        Particle(
                                            x = center.x,
                                            y = center.y,
                                            vx = 0f,
                                            vy = 2f + rand.nextFloat() * 4f, // gravity falling particles
                                            color = droppedBubble.colorIndex
                                        )
                                    )
                                }
                            }
                        }

                        // 10+ dropped bubbles bomb reward
                        if (floaters.size >= 10) {
                            incrementBooster("bomb")
                            notificationMsg = "BOMB UNLOCKED!"
                            SoundSynth.playWin()
                        }
                    }

                    // Check if Arcade mode needs a ceiling shift down
                    if (gameMode.value == GameMode.ARCADE && state.shotsCount > 0 && state.shotsCount % 5 == 0) {
                        // Shift grid down
                        val shiftedGrid = mutableMapOf<Pair<Int, Int>, Bubble>()
                        for ((coords, b) in newGrid) {
                            if (b.colorIndex > 0) {
                                shiftedGrid[Pair(coords.first + 1, coords.second)] = b
                            }
                        }
                        newGrid.clear()
                        newGrid.putAll(shiftedGrid)
                        notificationMsg = "CAUTION: CEILING SHIFT!"
                        SoundSynth.playDrop()
                    }

                    // Check Game Over (any bubble at/below row 12)
                    var isGameOver = false
                    for ((coords, b) in newGrid) {
                        if (b.colorIndex > 0 && coords.first >= 12) {
                            isGameOver = true
                            break
                        }
                    }

                    val finalStatus = if (isGameOver) {
                        SoundSynth.playGameOver()
                        GameStatus.GAME_OVER
                    } else {
                        state.gameStatus
                    }

                    // Save arcade high scores or stats if game over
                    if (isGameOver) {
                        saveGameResults(onClear = false, finalScore = state.score + addedScore)
                    }

                    // Choose next bubble
                    val nextShooter = pickRandomColorFromGrid(newGrid)

                    _gameState.value = state.copy(
                        launchedPos = null,
                        launchedVel = null,
                        launchedBubble = null,
                        currentShooterBubble = state.nextShooterBubble,
                        nextShooterBubble = Bubble(nextShooter),
                        grid = newGrid,
                        particles = newParticles + updatedParticles,
                        score = state.score + addedScore,
                        consecutivePops = consecutivePopsCount,
                        msgNotification = notificationMsg,
                        gameStatus = finalStatus
                    )

                    if (finalStatus != GameStatus.GAME_OVER) {
                        checkLevelCompletion()
                    }

                } else {
                    // Flying
                    _gameState.value = state.copy(
                        launchedPos = nextPos,
                        particles = updatedParticles
                    )
                }
            }
        } else {
            // Just particles updating
            if (updatedParticles != state.particles) {
                _gameState.value = state.copy(particles = updatedParticles)
            }
        }
    }

    private fun checkLevelCompletion() {
        val state = _gameState.value
        // If no colored bubbles are left
        val hasColoredBubbles = state.grid.values.any { it.colorIndex in 1..7 }
        if (!hasColoredBubbles && state.gameStatus == GameStatus.PLAYING) {
            stopGameLoop()
            SoundSynth.playWin()
            _gameState.value = state.copy(gameStatus = GameStatus.LEVEL_CLEAR)
            saveGameResults(onClear = true, finalScore = state.score)
        }
    }

    private fun saveGameResults(onClear: Boolean, finalScore: Int) {
        viewModelScope.launch {
            val stats = userStats.value
            var updatedStats = stats

            if (gameMode.value == GameMode.CLASSIC) {
                if (onClear) {
                    val stars = when {
                        _gameState.value.shotsCount <= 12 -> 3
                        _gameState.value.shotsCount <= 18 -> 2
                        else -> 1
                    }
                    val currentRecord = repository.getLevelRecordFlow(_activeLevelId.value).firstOrNull()
                    val newRecord = LevelRecord(
                        levelId = _activeLevelId.value,
                        stars = maxOf(stars, currentRecord?.stars ?: 0),
                        highScore = maxOf(finalScore, currentRecord?.highScore ?: 0)
                    )
                    repository.saveLevelRecord(newRecord)

                    // Unlock next level
                    val nextLvl = _activeLevelId.value + 1
                    val unlocked = maxOf(stats.highestLevelUnlocked, nextLvl)
                    
                    // Coins reward: 50 plus 20 per star
                    val coinsClaimed = 50 + stars * 20
                    updatedStats = stats.copy(
                        highestLevelUnlocked = unlocked,
                        coins = stats.coins + coinsClaimed
                    )
                }
            } else {
                // Arcade Mode
                if (finalScore > stats.arcadeHighScore) {
                    updatedStats = stats.copy(
                        arcadeHighScore = finalScore
                    )
                }
                // Reward coins based on points in arcade mode (1 coin per 10 points)
                val coinReward = (finalScore / 10).coerceAtMost(200)
                updatedStats = updatedStats.copy(
                    coins = updatedStats.coins + coinReward
                )
            }

            repository.saveStats(updatedStats)
        }
    }

    private fun incrementBooster(type: String) {
        viewModelScope.launch {
            val stats = userStats.value
            val updated = when (type) {
                "fireball" -> stats.copy(fireballsCount = stats.fireballsCount + 1)
                "bomb" -> stats.copy(bombsCount = stats.bombsCount + 1)
                "laser" -> stats.copy(lasersCount = stats.lasersCount + 1)
                else -> stats
            }
            repository.saveStats(updated)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopGameLoop()
    }
}
