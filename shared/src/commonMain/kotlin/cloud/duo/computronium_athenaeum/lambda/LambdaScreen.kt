package cloud.duo.computronium_athenaeum.lambda

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ShieldMoon
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cloud.duo.computronium_athenaeum.isMobilePlatform
import kotlinx.coroutines.launch

private val MONOSPACE_FAMILY = FontFamily.Monospace

/** Threshold for smart truncation of long expressions. */
private const val TRUNCATION_THRESHOLD = 123

/**
 * Main screen for the Lambda Solver.
 * Two-column layout on desktop; tab+pager layout on mobile.
 */
@Composable
fun LambdaScreen(state: LambdaState = remember { LambdaState() }) {
    val colorScheme = if (state.isDarkMode) {
        darkColorScheme()
    } else {
        lightColorScheme()
    }

    MaterialTheme(colorScheme = colorScheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding()
            ) {
                TopBar(state)

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Error banner
                state.errorMsg?.let { err ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = err,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.error)
                }

                // Main content — fills remaining height
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (isMobilePlatform) {
                        MobileLayout(state)
                    } else {
                        DesktopLayout(state)
                    }
                }
            }
        }
    }
}

// =============================================================================
// Desktop layout: two columns side by side
// =============================================================================

@Composable
private fun DesktopLayout(state: LambdaState) {
    Row(modifier = Modifier.fillMaxSize()) {
        EditorPanel(
            state = state,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        HistoryPanel(
            state = state,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

// =============================================================================
// Mobile layout: tab bar + HorizontalPager with swipe
// =============================================================================

@Composable
private fun MobileLayout(state: LambdaState) {
    val tabTitles = listOf("代码", "历史")
    val pagerState = rememberPagerState(pageCount = { tabTitles.size })
    val coroutineScope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = pagerState.currentPage) {
            tabTitles.forEachIndexed { index, title ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(index)
                        }
                    },
                    text = { Text(title) },
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            when (page) {
                0 -> EditorPanel(
                    state = state,
                    modifier = Modifier.fillMaxSize(),
                )
                1 -> HistoryPanel(
                    state = state,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

// =============================================================================
// Top Bar
// =============================================================================

@Composable
private fun TopBar(state: LambdaState) {
    var showMoreMenu by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "λ Lambda 求解器",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )

        Spacer(modifier = Modifier.weight(1f))

        // Run (解算)
        IconButton(onClick = { state.reduceFull() }) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "运行",
                tint = MaterialTheme.colorScheme.primary,
            )
        }

        // Step (单步)
        IconButton(onClick = { state.step() }) {
            Icon(
                imageVector = Icons.Default.KeyboardDoubleArrowRight,
                contentDescription = "单步",
                tint = MaterialTheme.colorScheme.primary,
            )
        }

        // Demo examples dropdown
        DemoDropdown(state)

        // More menu (⋮)
        Box {
            IconButton(onClick = { showMoreMenu = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "更多",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            DropdownMenu(
                expanded = showMoreMenu,
                onDismissRequest = { showMoreMenu = false },
            ) {
                // Dark/Light mode toggle
                DropdownMenuItem(
                    text = {
                        Text(if (state.isDarkMode) "日间模式" else "夜间模式")
                    },
//                    leadingIcon = {
//                        Icon(
//                            imageVector = if (state.isDarkMode) Icons.Default.WbSunny
//                            else Icons.Default.ShieldMoon,
//                            contentDescription = null,
//                        )
//                    },
                    onClick = {
                        state.isDarkMode = !state.isDarkMode
                        showMoreMenu = false
                    },
                )

                // Reset (重置)
                DropdownMenuItem(
                    text = { Text("重置") },
                    onClick = {
                        state.parseInput()
                        showMoreMenu = false
                    },
                )

                // Collapse All (全部折叠) — only when expanded items exist
                if (state.expandedIndices.isNotEmpty()) {
                    DropdownMenuItem(
                        text = { Text("全部折叠") },
                        onClick = {
                            state.collapseAll()
                            showMoreMenu = false
                        },
                    )
                }

                HorizontalDivider()

                // About (关于)
                DropdownMenuItem(
                    text = { Text("关于") },
                    onClick = {
                        showAbout = true
                        showMoreMenu = false
                    },
                )
            }
        }
    }

    // About Dialog
    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}

@Composable
private fun DemoDropdown(state: LambdaState) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        TextButton(onClick = { expanded = true }) {
            Text(
                text = "示例",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            for (demo in DEMOS) {
                DropdownMenuItem(
                    text = { Text(demo.title) },
                    onClick = {
                        state.loadDemo(demo)
                        expanded = false
                    },
                )
            }
        }
    }
}

// =============================================================================
// About Dialog
// =============================================================================

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "关于",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column {
                Text("Computronium Athenaeum")
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Lambda 求解器 v1.0",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("作者: Duo")
                Spacer(modifier = Modifier.height(8.dp))
                // Clickable link with underline
                val linkAnnotated = buildAnnotatedString {
                    append("个人网站: ")
                    withStyle(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = TextDecoration.Underline,
                        )
                    ) {
                        append("mduo.cloud")
                    }
                }
                Text(
                    text = linkAnnotated,
                    modifier = Modifier.clickable {
                        uriHandler.openUri("https://mduo.cloud")
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        },
    )
}

// =============================================================================
// Editor Panel (shared by desktop and mobile)
// =============================================================================

@Composable
private fun EditorPanel(
    state: LambdaState,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(8.dp)) {
        val editorBg = if (state.isDarkMode) {
            LambdaColors.editorBgDark
        } else {
            LambdaColors.editorBgLight
        }
        val textColor = if (state.isDarkMode) {
            LambdaColors.baseDark
        } else {
            LambdaColors.baseLight
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = editorBg,
            shape = MaterialTheme.shapes.small,
            tonalElevation = 1.dp,
        ) {
            val vScrollState = rememberScrollState()
            val hScrollState = rememberScrollState()

            // Outer Box enables both vertical and horizontal scrolling.
            // Inner BasicTextField gets a very wide minimum width so lines never wrap.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(vScrollState)
                    .horizontalScroll(hScrollState)
                    .padding(12.dp),
            ) {
                BasicTextField(
                    value = state.inputText,
                    onValueChange = { state.inputText = it },
                    modifier = Modifier
                        .widthIn(min = 5000.dp)
                        .fillMaxHeight(),
                    textStyle = TextStyle(
                        fontFamily = MONOSPACE_FAMILY,
                        fontSize = 14.sp,
                        color = textColor,
                        lineHeight = 20.sp,
                    ),
                    visualTransformation = LambdaVisualTransformation(
                        isDarkMode = state.isDarkMode,
                        checkClosing = true,
                    ),
                    decorationBox = { innerTextField ->
                        if (state.inputText.isEmpty()) {
                            Text(
                                text = "在此输入 lambda 表达式...",
                                style = TextStyle(
                                    fontFamily = MONOSPACE_FAMILY,
                                    fontSize = 14.sp,
                                    color = textColor.copy(alpha = 0.4f),
                                ),
                            )
                        }
                        innerTextField()
                    },
                )
            }
        }
    }
}

// =============================================================================
// History Panel (shared by desktop and mobile)
// =============================================================================

@Composable
private fun HistoryPanel(
    state: LambdaState,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(8.dp)) {
        if (state.history.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "雪莉酱卡哇伊呆苏ki~",
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        } else {
            val listState = rememberLazyListState()

            LaunchedEffect(state.history.size) {
                if (state.history.isNotEmpty()) {
                    listState.animateScrollToItem(state.history.size - 1)
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(
                    items = state.history,
                    key = { index, _ -> index },
                ) { index, expr ->
                    HistoryItem(
                        index = index,
                        expr = expr,
                        isLatest = index == state.history.lastIndex,
                        isExpanded = index in state.expandedIndices,
                        isDarkMode = state.isDarkMode,
                        onToggleExpand = { state.toggleExpand(index) },
                    )

                    if (index < state.history.lastIndex) {
                        Text(
                            text = "  ↓ β 规约",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                    )
                }
            }
        }
    }
}

// =============================================================================
// Single History Item
// =============================================================================

@Composable
private fun HistoryItem(
    index: Int,
    expr: Expression,
    isLatest: Boolean,
    isExpanded: Boolean,
    isDarkMode: Boolean,
    onToggleExpand: () -> Unit,
) {
    val fullStr = expr.toString()
    val totalLen = fullStr.length
    val isLong = totalLen > TRUNCATION_THRESHOLD

    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Row(
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = "$index.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 6.dp),
            )

            Column(modifier = Modifier.weight(1f)) {
                val displayText = when {
                    !isLong || isExpanded -> fullStr
                    else -> fullStr.take(TRUNCATION_THRESHOLD)
                }

                val annotated = buildLambdaAnnotatedString(
                    text = displayText,
                    isLatest = isLatest,
                    checkClosing = false,
                    isDarkMode = isDarkMode,
                    fontSize = 14.sp,
                )

                Text(
                    text = annotated,
                    fontFamily = MONOSPACE_FAMILY,
                    lineHeight = 20.sp,
                )

                if (isLong && !isExpanded) {
                    Text(
                        text = " ...",
                        fontFamily = MONOSPACE_FAMILY,
                        fontSize = 14.sp,
                        color = if (isDarkMode) LambdaColors.historyDark else LambdaColors.historyLight,
                    )
                }

                if (isLong) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            onClick = onToggleExpand,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text(
                                text = if (isExpanded) "收起" else "展开",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Text(
                            text = "(>_<)-该步骤很长: $totalLen 符",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
