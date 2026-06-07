package cloud.duo.computronium_athenaeum.lambda

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * State holder for the Lambda Solver app.
 * Manages input text, reduction history, environment, and UI state.
 */
class LambdaState {
    /** The raw input text in the editor. */
    var inputText: String by mutableStateOf(HELLO_TEXT + "\n\n\n")

    /** Reduction history — each step is a string representation of the expression. */
    var history: List<Expression> by mutableStateOf(emptyList())
        private set

    /** Macro environment after parsing. */
    var env: Environment by mutableStateOf(emptyMap())
        private set

    /** Indices of history entries that have been expanded (for long strings). */
    var expandedIndices: Set<Int> by mutableStateOf(emptySet())
        private set

    /** Current error message, or null if no error. */
    var errorMsg: String? by mutableStateOf(null)
        private set

    /** Whether we're currently computing (to show a loading indicator). */
    var isComputing: Boolean by mutableStateOf(false)
        private set

    /** Maximum number of reduction steps. */
    var maxSteps: Int = 5000

    /** Whether dark mode is active. */
    var isDarkMode: Boolean by mutableStateOf(true)

    /**
     * Parse the current input text and reset the reduction history.
     */
    fun parseInput() {
        parseProgram(inputText)
            .onSuccess { (parsedEnv, mainExpr) ->
                env = parsedEnv
                history = listOf(mainExpr)
                expandedIndices = emptySet()
                errorMsg = null
            }
            .onFailure { e ->
                errorMsg = "解析错误: ${e.message}"
                history = emptyList()
                expandedIndices = emptySet()
            }
    }

    /**
     * Perform a single beta-reduction step.
     */
    fun step() {
        val last = history.lastOrNull()
        if (last != null) {
            val next = betaReduce(last, env)
            if (!aEqual(last, next)) {
                history = history + next
            }
        } else {
            parseInput()
        }
    }

    /**
     * Perform full reduction (up to [maxSteps] steps).
     */
    fun reduceFull() {
        parseInput()
        if (history.isEmpty()) return

        val newHistory = history.toMutableList()
        for (i in 0 until maxSteps) {
            val last = newHistory.last()
            val next = betaReduce(last, env)
            if (aEqual(last, next)) break
            newHistory.add(next)
        }
        history = newHistory
    }

    /**
     * Toggle expansion state for a history entry at [index].
     */
    fun toggleExpand(index: Int) {
        expandedIndices = if (index in expandedIndices) {
            expandedIndices - index
        } else {
            expandedIndices + index
        }
    }

    /**
     * Collapse all expanded history entries.
     */
    fun collapseAll() {
        expandedIndices = emptySet()
    }

    /**
     * Load a demo example.
     */
    fun loadDemo(demo: Demo) {
        inputText = HELLO_TEXT + demo.code
        history = emptyList()
        errorMsg = null
        expandedIndices = emptySet()
    }
}
