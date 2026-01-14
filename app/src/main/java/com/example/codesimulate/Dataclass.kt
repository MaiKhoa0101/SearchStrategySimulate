package com.example.codesimulate

import java.util.*

data class SearchNode(
    val step: Int,
    val label: String,
    val state: Array<IntArray>,
    val children: List<ChildNode>,
    val openList: List<String>,
    val fatherInfo: String,
    val parent: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as SearchNode
        return label == other.label
    }

    override fun hashCode(): Int {
        return label.hashCode()
    }
}

data class ChildNode(
    val label: String,
    val state: Array<IntArray>
)

data class State(
    val grid: Array<IntArray>,
    val label: String,
    val parent: String?,
    val depth: Int
) {
    fun copy(): Array<IntArray> {
        return Array(3) { row -> grid[row].copyOf() }
    }
}

class PuzzleSolver(
    private val startState: Array<IntArray>,
    private val goalState: Array<IntArray>
) {
    private val visited = mutableSetOf<String>()
    private val allStates = mutableMapOf<String, Array<IntArray>>()

    // Thay thế biến Char cũ bằng 2 biến đếm số nguyên
    private var charIndex = 0  // 0='A', 1='B', ... 25='Z'
    private var roundIndex = 0 // 0="", 1="1", 2="2"...

    // Giới hạn số bước để tránh chạy quá lâu
    private val MAX_STEPS = 31 // Tăng lên chút để thấy được A1 B1 nếu cần
    private val MAX_VISITED = 100

    fun solveBFS(): List<SearchNode> {
        reset() // Reset sẽ đặt lại bộ đếm
        val result = mutableListOf<SearchNode>()
        val queue: Queue<State> = LinkedList()

        val startLabel = "A"
        // Đánh dấu A đã dùng để getNextLabel không sinh ra A nữa (tùy logic reset bên dưới)

        queue.offer(State(startState, startLabel, null, 0))
        allStates[startLabel] = startState
        visited.add(stateToString(startState))

        var step = 0

        // Bước 0: Khởi tạo
        result.add(
            SearchNode(
                step = step++,
                label = "",
                state = startState,
                children = emptyList(),
                openList = listOf("A"),
                fatherInfo = ""
            )
        )

        while (queue.isNotEmpty() && step < MAX_STEPS && visited.size < MAX_VISITED) {
            val current = queue.poll()

            // Kiểm tra đích
            if (current != null) {
                if (stateToString(current.grid) == stateToString(goalState)) {
                    break
                }
            }

            val children = getNeighbors(current.grid)
            val childNodes = mutableListOf<ChildNode>()
            val newOpenList = mutableListOf<String>()
            val fatherInfoList = mutableListOf<String>()

            // Thêm các trạng thái hiện có vào open list (trừ current)
            queue.forEach { state ->
                if (state.label != current.label) {
                    newOpenList.add(state.label)
                }
            }

            for (child in children) {
                val childStr = stateToString(child)
                if (!visited.contains(childStr)) {
                    visited.add(childStr)
                    val childLabel = getNextLabel() // Sinh nhãn mới: B, C... Z, A1...
                    allStates[childLabel] = child

                    queue.offer(State(child, childLabel, current.label, current.depth + 1))
                    childNodes.add(ChildNode(childLabel, child))
                    newOpenList.add(childLabel)
                    fatherInfoList.add("Father($childLabel)=${current.label}")
                }
            }

            if (childNodes.isNotEmpty() || step == 1) {
                result.add(
                    SearchNode(
                        step = step++,
                        label = current.label,
                        state = current.grid,
                        children = childNodes,
                        openList = newOpenList.sorted(), // Sắp xếp alpha-b (cần custom sort nếu muốn A1 đứng sau Z chính xác)
                        fatherInfo = fatherInfoList.joinToString("\n")
                    )
                )
            }
        }

        return result
    }

    fun solveDFS(): List<SearchNode> {
        reset()
        val result = mutableListOf<SearchNode>()
        val stack = Stack<State>()

        val startLabel = "A"
        stack.push(State(startState, startLabel, null, 0))
        allStates[startLabel] = startState
        visited.add(stateToString(startState))

        var step = 0

        // Bước 0: Khởi tạo
        result.add(
            SearchNode(
                step = step++,
                label = "",
                state = startState,
                children = emptyList(),
                openList = listOf("A"),
                fatherInfo = ""
            )
        )

        while (stack.isNotEmpty() && step < MAX_STEPS && visited.size < MAX_VISITED) {
            val current = stack.pop()

            if (stateToString(current.grid) == stateToString(goalState)) {
                break
            }

            val children = getNeighbors(current.grid)
            val childNodes = mutableListOf<ChildNode>()
            val newOpenList = mutableListOf<String>()
            val fatherInfoList = mutableListOf<String>()

            stack.forEach { state ->
                if (state.label != current.label) {
                    newOpenList.add(state.label)
                }
            }

            val validChildren = mutableListOf<Array<IntArray>>()
            for (child in children) {
                val childStr = stateToString(child)
                if (!visited.contains(childStr)) {
                    validChildren.add(child)
                }
            }

            for (i in validChildren.indices.reversed()) {
                val child = validChildren[i]
                val childStr = stateToString(child)
                visited.add(childStr)
                val childLabel = getNextLabel()
                allStates[childLabel] = child

                stack.push(State(child, childLabel, current.label, current.depth + 1))
                childNodes.add(0, ChildNode(childLabel, child))
                newOpenList.add(childLabel)
                fatherInfoList.add("Father($childLabel)=${current.label}")
            }

            if (childNodes.isNotEmpty() || step == 1) {
                result.add(
                    SearchNode(
                        step = step++,
                        label = current.label,
                        state = current.grid,
                        children = childNodes,
                        openList = newOpenList.sorted(),
                        fatherInfo = fatherInfoList.joinToString("\n")
                    )
                )
            }
        }

        return result
    }
    private fun getNeighbors(state: Array<IntArray>): List<Array<IntArray>> {
        val neighbors = mutableListOf<Array<IntArray>>()
        val (row, col) = findEmpty(state)

        val moves = listOf(
            Pair(-1, 0), // Lên
            Pair(1, 0),  // Xuống
            Pair(0, -1), // Trái
            Pair(0, 1)   // Phải
        )

        for ((dr, dc) in moves) {
            val newRow = row + dr
            val newCol = col + dc

            if (newRow in 0..2 && newCol in 0..2) {
                val newState = Array(3) { i -> state[i].copyOf() }
                newState[row][col] = newState[newRow][newCol]
                newState[newRow][newCol] = 0
                neighbors.add(newState)
            }
        }

        return neighbors
    }

    private fun findEmpty(state: Array<IntArray>): Pair<Int, Int> {
        for (i in 0..2) {
            for (j in 0..2) {
                if (state[i][j] == 0) {
                    return Pair(i, j)
                }
            }
        }
        return Pair(-1, -1)
    }

    private fun stateToString(state: Array<IntArray>): String {
        return state.joinToString(",") { it.joinToString(",") }
    }

    // --- PHẦN ĐÃ SỬA ĐỔI ---

    // Hàm sinh nhãn mới: B->Z, A1->Z1, A2->Z2...
    private fun getNextLabel(): String {
        // Tính toán ký tự hiện tại (A + index)
        val charCode = ('A'.code + charIndex).toChar()

        // Nếu roundIndex = 0 thì không có số, ngược lại thêm số vào sau
        val suffix = if (roundIndex == 0) "" else roundIndex.toString()

        val label = "$charCode$suffix"

        // Tăng index cho lần sau
        charIndex++

        // Nếu vượt quá Z (25), reset về A (0) và tăng vòng đếm (round) lên
        if (charIndex > 25) {
            charIndex = 0
            roundIndex++
        }

        return label
    }

    private fun reset() {
        visited.clear()
        allStates.clear()

        // Vì "A" đã được dùng làm Start Node trong hàm solve(),
        // nên ta bắt đầu sinh từ "B" (index = 1).
        charIndex = 1
        roundIndex = 0
    }
}