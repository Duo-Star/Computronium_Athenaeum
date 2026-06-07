package cloud.duo.computronium_athenaeum.lambda

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Color definitions for lambda calculus syntax highlighting.
 */
object LambdaColors {
    // Base text colors
    val baseDark = Color(0xFFD4D4D4)
    val baseLight = Color(0xFF333333)

    // Latest step highlight
    val latestDark = Color(0xFF90EE90)    // LightGreen
    val latestLight = Color(0xFF006400)   // DarkGreen

    // History (non-latest) step text
    val historyDark = Color.Gray
    val historyLight = Color(0xFF646464)

    // Lambda keyword (\ or λ)
    val lambdaDark = Color(0xFFC864FF)
    val lambdaLight = Color(0xFF640096)

    // Macro brackets [...]
    val macroDark = Color(0xFF64C8FF)
    val macroLight = Color(0xFF00008B)   // DarkBlue

    // Comments
    val commentDark = Color(0xFF6A9955)
    val commentLight = Color(0xFF228B22) // ForestGreen

    // Rainbow parentheses — 3 cycling colors
    val rainbowDark = listOf(
        Color(0xFFFFD700),   // GOLD
        Color(0xFF55C8FF),   // cyan-ish
        Color(0xFFFFA064),   // orange-ish
    )
    val rainbowLight = listOf(
        Color(0xFFC89600),   // dark gold
        Color(0xFF0064C8),   // blue
        Color(0xFFC85000),   // dark orange
    )

    // Error highlight
    val errorColor = Color.Red

    // Editor background
    val editorBgDark = Color(0xFF1E1E1E)
    val editorBgLight = Color(0xFFFFFFFF)
}

/**
 * Build a syntax-highlighted [AnnotatedString] for lambda calculus text.
 *
 * @param text          The raw text to highlight.
 * @param isLatest      Whether this is the latest step (brighter color).
 * @param checkClosing  Whether to check for mismatched parentheses.
 * @param isDarkMode    Dark/light mode toggle.
 * @param fontSize      Font size for the text.
 */
fun buildLambdaAnnotatedString(
    text: String,
    isLatest: Boolean = false,
    checkClosing: Boolean = true,
    isDarkMode: Boolean = true,
    fontSize: TextUnit = 14.sp,
): AnnotatedString = buildAnnotatedString {
    val chars = text.toCharArray()
    val len = chars.size

    // --- Choose colors based on mode ---
    val colorBase = if (isLatest) {
        if (isDarkMode) LambdaColors.latestDark else LambdaColors.latestLight
    } else {
        if (isDarkMode) LambdaColors.historyDark else LambdaColors.historyLight
    }
    val colorLambda = if (isDarkMode) LambdaColors.lambdaDark else LambdaColors.lambdaLight
    val colorMacro = if (isDarkMode) LambdaColors.macroDark else LambdaColors.macroLight
    val colorComment = if (isDarkMode) LambdaColors.commentDark else LambdaColors.commentLight
    val rainbowColors = if (isDarkMode) LambdaColors.rainbowDark else LambdaColors.rainbowLight

    // --- First pass: find mismatched parentheses (skip comments) ---
    val errorIndices = mutableSetOf<Int>()
    if (checkClosing) {
        val stack = mutableListOf<Int>()
        var i = 0
        while (i < len) {
            // Skip comments
            if (i + 1 < len && chars[i] == '-' && chars[i + 1] == '-') {
                if (i + 2 < len && chars[i + 2] == '/') {
                    // Multi-line: --/ ... /
                    i += 3
                    while (i < len && chars[i] != '/') i++
                    if (i < len) i++
                } else {
                    // Single-line: -- ... \n
                    i += 2
                    while (i < len && chars[i] != '\n') i++
                }
                continue
            }
            when (chars[i]) {
                '(' -> stack.add(i)
                ')' -> if (stack.isEmpty()) errorIndices.add(i) else stack.removeLast()
            }
            i++
        }
        errorIndices.addAll(stack)
    }

    // --- Second pass: build the annotated string ---
    var depth = 0
    var i = 0

    while (i < len) {
        val c = chars[i]

        // --- Comment detection ---
        val isCommentStart = i + 1 < len && c == '-' && chars[i + 1] == '-'
        if (isCommentStart) {
            val commentContent = StringBuilder()

            if (i + 2 < len && chars[i + 2] == '/') {
                // Multi-line comment
                commentContent.append("--/")
                i += 3
                while (i < len) {
                    val cc = chars[i]
                    commentContent.append(cc)
                    i++
                    if (cc == '/') break
                }
            } else {
                // Single-line comment
                commentContent.append("--")
                i += 2
                while (i < len) {
                    val cc = chars[i]
                    commentContent.append(cc)
                    i++
                    if (cc == '\n') break
                }
            }

            withStyle(SpanStyle(
                color = colorComment,
                fontSize = fontSize,
                fontStyle = FontStyle.Italic,
            )) {
                append(commentContent.toString())
            }
            continue
        }

        // --- Normal character ---
        var color = colorBase
        var weight = FontWeight.Normal

        if (i in errorIndices) {
            color = LambdaColors.errorColor
            weight = FontWeight.Bold
        } else {
            when (c) {
                '\\', 'λ' -> color = colorLambda
                '[', ']' -> color = colorMacro
                '(' -> {
                    color = rainbowColors[depth % rainbowColors.size]
                    depth++
                }
                ')' -> {
                    if (depth > 0) {
                        depth--
                        color = rainbowColors[depth % rainbowColors.size]
                    } else {
                        color = LambdaColors.errorColor
                    }
                }
            }
        }

        withStyle(SpanStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = weight,
        )) {
            append(c.toString())
        }
        i++
    }
}

/**
 * [VisualTransformation] that applies lambda calculus syntax highlighting
 * to a text field.
 */
class LambdaVisualTransformation(
    private val isDarkMode: Boolean,
    private val checkClosing: Boolean = true,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val annotated = buildLambdaAnnotatedString(
            text = text.text,
            isLatest = false,
            checkClosing = checkClosing,
            isDarkMode = isDarkMode,
        )
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}
