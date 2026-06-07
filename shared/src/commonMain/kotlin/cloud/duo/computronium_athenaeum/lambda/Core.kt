package cloud.duo.computronium_athenaeum.lambda

/**
 * Core lambda calculus operations:
 * alpha equality, free variables, substitution, beta reduction.
 */

/**
 * Check if two expressions are alpha-equivalent,
 * using a mapping from variables in expr1 to variables in expr2.
 */
fun alphaEqual(
    expr1: Expression,
    expr2: Expression,
    mapping: MutableMap<Char, Char> = mutableMapOf()
): Boolean {
    return when {
        expr1 is Expression.Variable && expr2 is Expression.Variable -> {
            val v1 = expr1.name
            val v2 = expr2.name
            mapping[v1]?.let { it == v2 } ?: run { mapping[v1] = v2; true }
        }
        expr1 is Expression.Lambda && expr2 is Expression.Lambda -> {
            val newMapping = mapping.toMutableMap()
            newMapping[expr1.param] = expr2.param
            alphaEqual(expr1.body, expr2.body, newMapping)
        }
        expr1 is Expression.Applied && expr2 is Expression.Applied -> {
            alphaEqual(expr1.func, expr2.func, mapping) &&
                    alphaEqual(expr1.arg, expr2.arg, mapping)
        }
        expr1 is Expression.Constant && expr2 is Expression.Constant -> {
            expr1.name == expr2.name
        }
        else -> false
    }
}

/** Public convenience: check alpha equality with fresh mapping. */
fun aEqual(expr1: Expression, expr2: Expression): Boolean =
    alphaEqual(expr1, expr2, mutableMapOf())

/**
 * Collect free variables of an expression into [free],
 * given a set of [bound] variables.
 */
private fun freeVariables(
    expr: Expression,
    bound: Set<Char>,
    free: MutableSet<Char>
) {
    when (expr) {
        is Expression.Variable -> {
            if (expr.name !in bound) free.add(expr.name)
        }
        is Expression.Lambda -> {
            freeVariables(expr.body, bound + expr.param, free)
        }
        is Expression.Applied -> {
            freeVariables(expr.func, bound, free)
            freeVariables(expr.arg, bound, free)
        }
        is Expression.Constant -> {
            // macros have no free variables
        }
    }
}

/** Get all free variables of an expression. */
fun getFreeVariables(expr: Expression): Set<Char> {
    val free = mutableSetOf<Char>()
    freeVariables(expr, emptySet(), free)
    return free
}

/**
 * Generate a fresh variable name not in [existing].
 * Uses 'a'..'z', falls back to 'z' if all taken.
 */
private fun generateFreshVar(existing: Set<Char>): Char {
    for (c in 'a'..'z') {
        if (c !in existing) return c
    }
    return 'z'
}

/**
 * Alpha-convert: rename all free occurrences of [oldParam] to [newParam]
 * within [expr], avoiding [bound] variables.
 */
private fun alphaConvert(
    expr: Expression,
    oldParam: Char,
    newParam: Char,
    bound: Set<Char> = emptySet()
): Expression {
    return when (expr) {
        is Expression.Variable -> {
            if (expr.name == oldParam) Expression.Variable(newParam) else expr
        }
        is Expression.Lambda -> {
            if (expr.param == oldParam) {
                Expression.Lambda(newParam, alphaConvert(expr.body, oldParam, newParam, bound))
            } else {
                Expression.Lambda(
                    expr.param,
                    alphaConvert(expr.body, oldParam, newParam, bound + expr.param)
                )
            }
        }
        is Expression.Applied -> {
            Expression.Applied(
                alphaConvert(expr.func, oldParam, newParam, bound),
                alphaConvert(expr.arg, oldParam, newParam, bound)
            )
        }
        is Expression.Constant -> expr
    }
}

/**
 * Substitute [replacement] for free occurrences of [v] in [target],
 * performing alpha conversion to avoid variable capture.
 */
fun substitute(
    target: Expression,
    v: Char,
    replacement: Expression
): Expression {
    val freeVarsRepl = getFreeVariables(replacement)

    fun inner(
        expr: Expression,
        varName: Char,
        repl: Expression,
        bound: Set<Char>,
        freeRepl: Set<Char>
    ): Expression {
        return when (expr) {
            is Expression.Variable -> {
                if (expr.name == varName) repl else expr
            }
            is Expression.Lambda -> {
                if (expr.param == varName) {
                    // Shadowed — don't substitute
                    Expression.Lambda(expr.param, expr.body)
                } else if (expr.param in freeRepl) {
                    // Need to alpha-convert to avoid capture
                    val allVars = bound + expr.param + freeRepl
                    val fresh = generateFreshVar(allVars)
                    val newBody = alphaConvert(expr.body, expr.param, fresh, bound + fresh)
                    Expression.Lambda(
                        fresh,
                        inner(newBody, varName, repl, bound + fresh, freeRepl)
                    )
                } else {
                    Expression.Lambda(
                        expr.param,
                        inner(expr.body, varName, repl, bound + expr.param, freeRepl)
                    )
                }
            }
            is Expression.Applied -> {
                Expression.Applied(
                    inner(expr.func, varName, repl, bound, freeRepl),
                    inner(expr.arg, varName, repl, bound, freeRepl)
                )
            }
            is Expression.Constant -> expr
        }
    }

    return inner(target, v, replacement, emptySet(), freeVarsRepl)
}

/**
 * Perform a single beta-reduction step on [expr],
 * with macro expansion from [env] (lazy expansion).
 */
fun betaReduce(expr: Expression, env: Environment): Expression {
    return when (expr) {
        is Expression.Variable -> expr
        is Expression.Constant -> {
            // Lazy macro expansion
            env[expr.name] ?: expr
        }
        is Expression.Lambda -> {
            Expression.Lambda(expr.param, betaReduce(expr.body, env))
        }
        is Expression.Applied -> {
            when (val func = expr.func) {
                is Expression.Lambda -> {
                    // β-reduction
                    substitute(func.body, func.param, expr.arg)
                }
                is Expression.Constant -> {
                    // Macro in function position — expand it first
                    val def = env[func.name]
                    if (def != null) {
                        Expression.Applied(def, expr.arg)
                    } else {
                        Expression.Applied(func, betaReduce(expr.arg, env))
                    }
                }
                else -> {
                    val reducedFunc = betaReduce(func, env)
                    val reducedArg = betaReduce(expr.arg, env)
                    if (reducedFunc is Expression.Lambda) {
                        substitute(reducedFunc.body, reducedFunc.param, reducedArg)
                    } else {
                        Expression.Applied(reducedFunc, reducedArg)
                    }
                }
            }
        }
    }
}
