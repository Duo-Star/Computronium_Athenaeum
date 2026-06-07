package cloud.duo.computronium_athenaeum.lambda

/**
 * Parser for lambda calculus expressions with macro definitions.
 * Grammar:
 *   program = definition* expression
 *   definition = '[' name ']' ':' expression ';'
 *   expression = atom+
 *   atom = variable | '\' param+ '.' expression | 'λ' param+ '.' expression
 *         | '[' name ']' | '(' expression ')'
 *
 * Supports comments:
 *   -- single line
 *   --/ multi line /
 */

sealed class ParseError(message: String) : Exception(message) {
    object UnexpectedEndOfInput : ParseError("Unexpected end of input")
    data class InvalidCharacter(val c: Char) : ParseError("Invalid character: '$c'")
    object InvalidLambdaSyntax : ParseError("Invalid lambda syntax")
    object MismatchedParentheses : ParseError("Mismatched parentheses")
    object InvalidMacroDefinition : ParseError("Invalid macro definition")
}

/**
 * Remove comments from input string.
 * -- single line, --/ ... / multi line.
 */
fun removeComments(input: String): String {
    val sb = StringBuilder()
    var i = 0
    val chars = input.toCharArray()

    while (i < chars.size) {
        val c = chars[i]
        if (c == '-' && i + 1 < chars.size && chars[i + 1] == '-') {
            // Comment start
            if (i + 2 < chars.size && chars[i + 2] == '/') {
                // Multi-line comment: --/ ... /
                i += 3
                while (i < chars.size && chars[i] != '/') i++
                if (i < chars.size) i++ // skip closing /
            } else {
                // Single-line comment: -- ... \n
                i += 2
                while (i < chars.size && chars[i] != '\n') i++
            }
        } else {
            sb.append(c)
        }
        i++
    }
    return sb.toString()
}

/**
 * Parse a full program with macro definitions.
 * Returns a Pair of (environment, main expression).
 */
fun parseProgram(input: String): Result<Pair<Environment, Expression>> {
    return try {
        // 1. Remove comments
        val noComments = removeComments(input)

        // 2. Remove whitespace
        val clean = noComments.filter { !it.isWhitespace() }
        if (clean.isEmpty()) throw ParseError.UnexpectedEndOfInput

        // 3. Split by ';' — definitions are terminated by semicolons
        val parts = clean.split(';').filter { it.isNotEmpty() }
        if (parts.isEmpty()) throw ParseError.UnexpectedEndOfInput

        // 4. Last part is the main expression
        val mainExprStr = parts.last()

        // 5. Parse preceding definitions
        val env = mutableMapOf<String, Expression>()
        for (defStr in parts.dropLast(1)) {
            val colonIdx = defStr.indexOf(':')
            if (colonIdx < 0) throw ParseError.InvalidMacroDefinition

            val namePart = defStr.substring(0, colonIdx)
            val bodyPart = defStr.substring(colonIdx + 1)

            if (!namePart.startsWith('[') || !namePart.endsWith(']'))
                throw ParseError.InvalidMacroDefinition
            val name = namePart.substring(1, namePart.length - 1)
            if (name.isEmpty()) throw ParseError.InvalidMacroDefinition

            val bodyExpr = parseOneExpression(bodyPart)
            env[name] = bodyExpr
        }

        // 6. Parse main expression
        val mainExpr = parseOneExpression(mainExprStr)

        Result.success(Pair(env.toMap(), mainExpr))
    } catch (e: ParseError) {
        Result.failure(e)
    }
}

/**
 * Parse a single expression (public entry point for simple expressions).
 */
fun parseExpression(input: String): Result<Expression> {
    return try {
        val clean = input.filter { !it.isWhitespace() }
        Result.success(parseOneExpression(clean))
    } catch (e: ParseError) {
        Result.failure(e)
    }
}

/**
 * Core expression parser — parses a sequence of atoms (application is left-associative).
 */
private fun parseOneExpression(input: String): Expression {
    val chars = CharIterator(input)
    return parseExpression(chars, inLambda = false)
}

// ----- Internal parsing -----

private class CharIterator(private val s: String) {
    private var pos = 0

    fun peek(): Char? = if (pos < s.length) s[pos] else null

    fun next(): Char {
        if (pos >= s.length) throw ParseError.UnexpectedEndOfInput
        return s[pos++]
    }

    fun tryNext(): Char? {
        if (pos >= s.length) return null
        return s[pos++]
    }
}

private fun parseExpression(
    chars: CharIterator,
    inLambda: Boolean
): Expression {
    var expr = parseAtom(chars, inLambda)
    while (true) {
        val c = chars.peek() ?: break
        if (c == ')' || (inLambda && c == '.') || c == ';') break
        val nextExpr = parseAtom(chars, inLambda)
        expr = Expression.Applied(expr, nextExpr)
    }
    return expr
}

private fun parseAtom(
    chars: CharIterator,
    inLambda: Boolean
): Expression {
    val c = chars.peek() ?: throw ParseError.UnexpectedEndOfInput

    return when {
        c.isLowerCase() -> {
            chars.next()
            Expression.Variable(c)
        }
        c == '[' -> {
            chars.next() // consume [
            val name = StringBuilder()
            while (true) {
                val ch = chars.peek() ?: throw ParseError.InvalidLambdaSyntax
                if (ch == ']') break
                if (ch == ':' || ch == ';') throw ParseError.InvalidLambdaSyntax
                name.append(ch)
                chars.next()
            }
            if (name.isEmpty()) throw ParseError.InvalidLambdaSyntax
            chars.next() // consume ]
            Expression.Constant(name.toString())
        }
        c == '\\' || c == 'λ' -> {
            chars.next() // consume \ or λ
            val params = mutableListOf<Char>()
            while (true) {
                val ch = chars.peek() ?: throw ParseError.InvalidLambdaSyntax
                if (ch == '.') break
                if (!ch.isLowerCase()) throw ParseError.InvalidLambdaSyntax
                params.add(ch)
                chars.next()
            }
            if (params.isEmpty()) throw ParseError.InvalidLambdaSyntax
            chars.next() // consume .
            var body = parseExpression(chars, inLambda = true)
            // Build nested lambdas from right to left
            for (param in params.reversed()) {
                body = Expression.Lambda(param, body)
            }
            body
        }
        c == '(' -> {
            chars.next() // consume (
            val expr = parseExpression(chars, inLambda)
            val close = chars.tryNext()
            if (close != ')') throw ParseError.MismatchedParentheses
            expr
        }
        else -> throw ParseError.InvalidCharacter(c)
    }
}
