package cloud.duo.computronium_athenaeum.lambda

/**
 * Lambda calculus expression ADT.
 * Mirrors the Rust enum: Variable | Lambda | Applied | Constant
 */
sealed class Expression {

    data class Variable(val name: Char) : Expression() {
        override fun toString(): String = name.toString()
    }

    data class Lambda(val param: Char, val body: Expression) : Expression() {
        override fun toString(): String {
            // Collect chained params for concise display: λxy.body
            val params = mutableListOf(param)
            var cur: Expression = body
            while (cur is Lambda) {
                params.add(cur.param)
                cur = cur.body
            }
            // Use Unicode λ for display (both λ and \ are accepted in input)
            return "λ${params.joinToString("")}.$cur"
        }
    }

    data class Applied(val func: Expression, val arg: Expression) : Expression() {
        override fun toString(): String {
            val left = when (func) {
                is Variable, is Applied, is Constant -> func.toString()
                is Lambda -> "($func)"
            }
            val right = when (arg) {
                is Variable, is Constant -> arg.toString()
                else -> "($arg)"
            }
            return "$left$right"
        }
    }

    /**
     * Macro reference, displayed as [name] in output.
     */
    data class Constant(val name: String) : Expression() {
        override fun toString(): String = "[$name]"
    }
}

/** Alias for the macro environment table. */
typealias Environment = Map<String, Expression>
