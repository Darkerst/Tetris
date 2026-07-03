package com.darkerst.tetris

/**
 * Pure game logic for Tetris, kept free of any Compose/UI dependency so it's
 * easy to reason about and unit test independently from rendering.
 */

const val COLS = 10
const val ROWS = 20

enum class PieceType { I, O, T, S, Z, J, L }

/** Relative cell coordinates for each piece, laid out on a 4x4 local grid. */
private val SHAPES: Map<PieceType, List<Pair<Int, Int>>> = mapOf(
    PieceType.I to listOf(0 to 1, 1 to 1, 2 to 1, 3 to 1),
    PieceType.O to listOf(1 to 0, 2 to 0, 1 to 1, 2 to 1),
    PieceType.T to listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1),
    PieceType.S to listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1),
    PieceType.Z to listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1),
    PieceType.J to listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1),
    PieceType.L to listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1),
)

data class Piece(
    val type: PieceType,
    val cells: List<Pair<Int, Int>> = SHAPES.getValue(type),
    val x: Int = 3,
    val y: Int = -1,
) {
    fun absoluteCells(): List<Pair<Int, Int>> = cells.map { (cx, cy) -> (cx + x) to (cy + y) }

    fun moved(dx: Int, dy: Int) = copy(x = x + dx, y = y + dy)

    fun rotated(): Piece {
        if (type == PieceType.O) return this
        val pivotX = 1
        val pivotY = 1
        val newCells = cells.map { (cx, cy) ->
            val rx = pivotX - (cy - pivotY)
            val ry = pivotY + (cx - pivotX)
            rx to ry
        }
        return copy(cells = newCells)
    }
}

typealias Grid = List<List<PieceType?>>

data class GameState(
    val grid: Grid = List(ROWS) { List(COLS) { null } },
    val current: Piece,
    val next: PieceType,
    val bag: List<PieceType> = emptyList(),
    val score: Int = 0,
    val lines: Int = 0,
    val level: Int = 1,
    val paused: Boolean = false,
    val gameOver: Boolean = false,
) {
    val dropIntervalMs: Long
        get() = (800L - (level - 1) * 70L).coerceAtLeast(100L)
}

fun newBag(): List<PieceType> = PieceType.values().toList().shuffled()

fun newGame(): GameState {
    var bag = newBag()
    val firstType = bag.first()
    bag = bag.drop(1)
    if (bag.isEmpty()) bag = newBag()
    val nextType = bag.first()
    bag = bag.drop(1)
    return GameState(
        current = Piece(firstType),
        next = nextType,
        bag = bag,
    )
}

private fun collides(grid: Grid, cells: List<Pair<Int, Int>>): Boolean {
    for ((x, y) in cells) {
        if (x < 0 || x >= COLS || y >= ROWS) return true
        if (y >= 0 && grid[y][x] != null) return true
    }
    return false
}

fun canMove(state: GameState, dx: Int, dy: Int): Boolean {
    val moved = state.current.moved(dx, dy)
    return !collides(state.grid, moved.absoluteCells())
}

fun move(state: GameState, dx: Int, dy: Int): GameState {
    if (state.paused || state.gameOver) return state
    return if (canMove(state, dx, dy)) state.copy(current = state.current.moved(dx, dy)) else state
}

fun rotate(state: GameState): GameState {
    if (state.paused || state.gameOver) return state
    val rotated = state.current.rotated()
    // Simple wall-kick: try the rotation in place, then nudged left/right.
    for (kick in intArrayOf(0, -1, 1, -2, 2)) {
        val kicked = rotated.copy(x = rotated.x + kick)
        if (!collides(state.grid, kicked.absoluteCells())) {
            return state.copy(current = kicked)
        }
    }
    return state
}

private fun drawNextPiece(bag: List<PieceType>): Pair<PieceType, List<PieceType>> {
    var b = bag
    if (b.isEmpty()) b = newBag()
    val type = b.first()
    b = b.drop(1)
    return type to b
}

/** Locks the current piece into the grid, clears completed lines, and spawns the next piece. */
fun lockPiece(state: GameState): GameState {
    val cells = state.current.absoluteCells()
    if (cells.any { (_, y) -> y < 0 }) {
        return state.copy(gameOver = true, paused = false)
    }

    val newGrid = state.grid.map { it.toMutableList() }
    for ((x, y) in cells) {
        newGrid[y][x] = state.current.type
    }

    var cleared = 0
    val remaining = newGrid.filter { row -> !row.all { it != null } }
    cleared = ROWS - remaining.size
    val finalGrid: Grid = List(cleared) { List(COLS) { null } } + remaining

    val (nextType, newBagState) = drawNextPiece(state.bag)
    val spawned = Piece(state.next)

    val points = when (cleared) {
        1 -> 100; 2 -> 300; 3 -> 500; 4 -> 800; else -> 0
    } * state.level
    val newLines = state.lines + cleared
    val newLevel = 1 + newLines / 10

    val spawnedBlocked = collides(finalGrid, spawned.absoluteCells())

    return state.copy(
        grid = finalGrid,
        current = spawned,
        next = nextType,
        bag = newBagState,
        score = state.score + points,
        lines = newLines,
        level = newLevel,
        gameOver = spawnedBlocked,
    )
}

/** Advances gravity by one step: moves the piece down, or locks it if it can't move further. */
fun tick(state: GameState): GameState {
    if (state.paused || state.gameOver) return state
    return if (canMove(state, 0, 1)) {
        state.copy(current = state.current.moved(0, 1))
    } else {
        lockPiece(state)
    }
}

fun ghostY(state: GameState): Int {
    var gy = state.current.y
    while (!collides(state.grid, state.current.copy(y = gy + 1).absoluteCells())) gy++
    return gy
}

fun hardDrop(state: GameState): GameState {
    if (state.paused || state.gameOver) return state
    val dropDistance = ghostY(state) - state.current.y
    val dropped = state.current.copy(y = ghostY(state))
    val bonus = dropDistance * 2
    return lockPiece(dropped.let { state.copy(current = it, score = state.score + bonus) })
}

fun togglePause(state: GameState): GameState {
    if (state.gameOver) return state
    return state.copy(paused = !state.paused)
}
