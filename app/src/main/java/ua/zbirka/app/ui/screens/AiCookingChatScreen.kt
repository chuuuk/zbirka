package ua.zbirka.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random
import ua.zbirka.app.R
import ua.zbirka.app.data.ai.CookingChatAnswer
import ua.zbirka.app.data.ai.CookingChatTurn
import ua.zbirka.app.data.local.ChatHistoryStore
import ua.zbirka.app.data.local.ChatRecipeCardData
import ua.zbirka.app.data.local.ChatThread
import ua.zbirka.app.data.local.PersistedChatMessage
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.policy.ContextualChatChipPolicy
import ua.zbirka.app.domain.policy.CookingChatRecipePolicy
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.PortionScaler
import ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy
import ua.zbirka.app.ui.components.MissingApiKeyCard
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.components.ZbirkaTopBar
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.time.LocalDateTime
import java.util.UUID

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val isError: Boolean = false,
    val retryQuestion: String? = null,
    val canSaveAsRecipe: Boolean = false,
    val recipeCard: ChatRecipeCardData? = null,
)

object CookingPromptRotator {
    fun slicePrompts(allPrompts: List<String>, page: Int, batchSize: Int = 3): List<String> {
        if (allPrompts.isEmpty()) return emptyList()
        val safeBatch = batchSize.coerceAtLeast(1).coerceAtMost(allPrompts.size)
        val start = (page * safeBatch) % allPrompts.size
        return List(safeBatch) { idx -> allPrompts[(start + idx) % allPrompts.size] }
    }
}

object ThinkingWordPicker {
    fun pickNextIndex(poolSize: Int, previousIndex: Int, random: Random = Random.Default): Int {
        if (poolSize <= 1) return 0
        val candidates = (0 until poolSize).filter { it != previousIndex }
        return candidates[random.nextInt(candidates.size)]
    }
}

@Composable
fun ThinkingDotsText(
    word: String,
    active: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    var dotCount by remember(word, active) { mutableIntStateOf(0) }
    LaunchedEffect(word, active) {
        if (!active) {
            dotCount = 0
            return@LaunchedEffect
        }
        while (active) {
            delay(420L)
            dotCount = (dotCount + 1) % 4
        }
    }
    val annotated = remember(word, dotCount, color) {
        buildAnnotatedString {
            append(word)
            append(".".repeat(dotCount))
            val hiddenDots = 3 - dotCount
            if (hiddenDots > 0) {
                withStyle(SpanStyle(color = color.copy(alpha = 0f))) {
                    append(".".repeat(hiddenDots))
                }
            }
        }
    }
    Text(
        text = annotated,
        style = style,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AiCookingChatScreen(
    hasApiKey: Boolean = true,
    isOnline: Boolean = true,
    recentRecipeTitles: List<String> = emptyList(),
    contextRecipe: Recipe? = null,
    isUkrainian: Boolean = true,
    onOpenSettings: () -> Unit = {},
    onBack: () -> Unit,
    onSaveMessageAsRecipe: ((String) -> Unit)? = null,
    onSaveStructuredRecipe: ((RecipeDraft) -> Unit)? = null,
    onAskQuestion: suspend (question: String, history: List<CookingChatTurn>) -> Result<CookingChatAnswer>,
) {
    val context = LocalContext.current
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val isImeVisible = WindowInsets.isImeVisible

    val historyStore = remember(context) { ChatHistoryStore(context) }
    var savedThreads by remember { mutableStateOf(historyStore.loadThreads()) }
    var activeThreadId by remember(contextRecipe?.id) {
        mutableStateOf(
            if (contextRecipe != null) UUID.randomUUID().toString()
            else historyStore.loadActiveThreadId() ?: UUID.randomUUID().toString(),
        )
    }
    var attachedRecipe by remember(contextRecipe?.id) { mutableStateOf(contextRecipe) }

    var messages by remember(activeThreadId) {
        val loaded = if (contextRecipe == null) {
            savedThreads.firstOrNull { it.id == activeThreadId }?.messages?.map { m ->
                ChatMessage(
                    id = m.id,
                    text = m.text,
                    isUser = m.isUser,
                    isError = m.isError,
                    retryQuestion = m.retryQuestion,
                    canSaveAsRecipe = m.canSaveAsRecipe,
                    recipeCard = m.recipeCard,
                )
            }.orEmpty()
        } else {
            emptyList()
        }
        mutableStateOf(loaded)
    }

    val now = remember { LocalDateTime.now() }
    val allPrompts = remember(isUkrainian, now.hour, now.monthValue, now.dayOfMonth, now.dayOfWeek) {
        ContextualChatChipPolicy.buildPromptPool(
            hourOfDay = now.hour,
            month = now.monthValue,
            dayOfMonth = now.dayOfMonth,
            isUkrainian = isUkrainian,
            dayOfWeek = now.dayOfWeek.value,
        )
    }
    val visiblePrompts = remember(allPrompts) { allPrompts.take(5) }

    var inputText by remember { mutableStateOf("") }
    var isThinking by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showNewChatConfirm by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showApiKeyHelpSheet by remember { mutableStateOf(false) }

    fun persistActiveThread(currentMessages: List<ChatMessage>) {
        if (currentMessages.isEmpty()) return
        val firstUserText = currentMessages.firstOrNull { it.isUser }?.text.orEmpty().take(48)
        val threadTitle = attachedRecipe?.title ?: firstUserText.ifBlank { "Chat" }
        val thread = ChatThread(
            id = activeThreadId,
            title = threadTitle,
            updatedAtEpochMs = System.currentTimeMillis(),
            attachedRecipeTitle = attachedRecipe?.title,
            messages = currentMessages.map { m ->
                PersistedChatMessage(
                    id = m.id,
                    text = m.text,
                    isUser = m.isUser,
                    isError = m.isError,
                    retryQuestion = m.retryQuestion,
                    canSaveAsRecipe = m.canSaveAsRecipe,
                    recipeCard = m.recipeCard,
                )
            },
        )
        savedThreads = historyStore.saveThread(thread, setActive = true)
    }

    LaunchedEffect(messages.size, isThinking) {
        val targetCount = messages.size + if (isThinking) 1 else 0
        if (targetCount > 0) {
            listState.animateScrollToItem((targetCount - 1).coerceAtLeast(0))
        }
    }

    fun sendQuestion(rawQuestion: String, isRetry: Boolean = false) {
        val clean = rawQuestion.trim()
        if (clean.isEmpty() || isThinking) return

        // Intercept explicit user save intents ("збережи рецепт", "додай у збірку")
        if (!isRetry && CookingChatRecipePolicy.isSaveRecipeIntent(clean)) {
            val latestStructured = messages.lastOrNull { !it.isUser && it.recipeCard != null }?.recipeCard
            if (latestStructured != null && onSaveStructuredRecipe != null) {
                inputText = ""
                onSaveStructuredRecipe(latestStructured.toRecipeDraft())
                return
            }
            val latestRecipeMsg = messages.lastOrNull { msg ->
                !msg.isUser && !msg.isError && (msg.canSaveAsRecipe || CookingChatRecipePolicy.hasRecipeStructure(msg.text))
            }
            if (latestRecipeMsg != null && onSaveMessageAsRecipe != null) {
                inputText = ""
                onSaveMessageAsRecipe(latestRecipeMsg.text)
                return
            }
        }

        val priorHistory = buildList {
            attachedRecipe?.let { r ->
                val ingList = r.allIngredients.joinToString(", ") { it.name }
                add(
                    CookingChatTurn(
                        isUser = true,
                        text = "Active recipe context: ${r.title} (${r.servings} servings). Ingredients: $ingList.",
                    ),
                )
            }
            messages.filter { !it.isError }.forEach { m ->
                add(CookingChatTurn(isUser = m.isUser, text = m.text))
            }
        }

        inputText = ""
        val nextMessages = if (isRetry) {
            messages.filterNot { it.isError && it.retryQuestion == clean }
        } else {
            messages + ChatMessage(text = clean, isUser = true)
        }
        messages = nextMessages
        persistActiveThread(nextMessages)

        scope.launch {
            isThinking = true
            val result = onAskQuestion(clean, priorHistory)
            isThinking = false
            result.onSuccess { answer ->
                val canSave = answer.recipeCard != null || CookingChatRecipePolicy.shouldShowSaveAction(
                    text = answer.text,
                    modelIsRecipe = answer.isRecipe,
                )
                val updated = messages + ChatMessage(
                    text = answer.text,
                    isUser = false,
                    canSaveAsRecipe = canSave,
                    recipeCard = answer.recipeCard,
                )
                messages = updated
                persistActiveThread(updated)
            }.onFailure { err ->
                val updated = messages + ChatMessage(
                    text = err.message ?: context.getString(R.string.chat_not_sent_label),
                    isUser = false,
                    isError = true,
                    retryQuestion = clean,
                )
                messages = updated
                persistActiveThread(updated)
            }
        }
    }

    val isEmpty = messages.isEmpty()

    ZbirkaScreenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
            ) {
                // Standardized ZbirkaTopBar: hide overflow menu when chat is empty (and no history)
                ZbirkaTopBar(
                    title = stringResource(R.string.ai_chat_title),
                    onBack = onBack,
                    trailingAction = if (!isEmpty || savedThreads.isNotEmpty()) {
                        {
                            Box {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(CircleShape)
                                        .background(colors.surface)
                                        .border(sizes.borderThin, colors.cardBorder, CircleShape)
                                        .clickable { showOverflowMenu = true },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreHoriz,
                                        contentDescription = null,
                                        tint = colors.ink,
                                        modifier = Modifier.size(sizes.iconMd),
                                    )
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                    shape = shapes.buttonLarge,
                                    containerColor = colors.surface,
                                    border = BorderStroke(sizes.borderThin, colors.cardBorder),
                                ) {
                                    if (!isEmpty) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = stringResource(R.string.chat_menu_new),
                                                    style = typography.bodyMedium,
                                                    color = colors.ink,
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                showNewChatConfirm = true
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(R.string.chat_menu_history),
                                                style = typography.bodyMedium,
                                                color = colors.ink,
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.History,
                                                contentDescription = null,
                                                tint = colors.inkMuted,
                                                modifier = Modifier.size(sizes.iconSm),
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            savedThreads = historyStore.loadThreads()
                                            showHistorySheet = true
                                        },
                                    )
                                }
                            }
                        }
                    } else null,
                )

                // Soft yellow offline banner with unified WarningAmber icon
                AnimatedVisibility(visible = !isOnline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.xxs)
                            .clip(shapes.button)
                            .background(colors.warningContainer)
                            .padding(horizontal = spacing.md, vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = colors.onWarning,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                        Text(
                            text = stringResource(R.string.chat_offline_banner),
                            style = typography.caption,
                            color = colors.onWarning,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Optional attached Recipe Detail context pill
                attachedRecipe?.let { recipeCtx ->
                    Row(
                        modifier = Modifier
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.xxs)
                            .clip(shapes.chip)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                            .padding(start = spacing.md, end = spacing.xs, top = spacing.xxs, bottom = spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_context_recipe_pill, recipeCtx.title),
                            style = typography.caption,
                            color = colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Box(
                            modifier = Modifier
                                .size(sizes.stepBadge)
                                .clip(CircleShape)
                                .clickable { attachedRecipe = null },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_dismiss),
                                tint = colors.inkMuted,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                    }
                }

                // Compact yellow banner when viewing existing chat history without an API key
                AnimatedVisibility(visible = !hasApiKey && !isEmpty) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.xxs)
                            .clip(shapes.button)
                            .background(colors.warningContainer)
                            .padding(horizontal = spacing.md, vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = colors.onWarning,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                        Text(
                            text = stringResource(R.string.ai_not_connected_title),
                            style = typography.caption,
                            color = colors.onWarning,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(colors.accent)
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                        ) {
                            Text(
                                text = stringResource(R.string.ai_not_connected_configure_pill),
                                style = typography.caption,
                                color = colors.onAccent,
                            )
                        }
                    }
                }

                // Main feed or lightweight Empty Hero
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    if (isEmpty) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = spacing.screenHorizontal),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (!hasApiKey) {
                                // Muted official StrawberryMascot + small yellow WarningAmber badge
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    Box(modifier = Modifier.graphicsLayer { alpha = 0.55f }) {
                                        StrawberryMascot(
                                            mood = StrawberryMascotMood.WELCOME,
                                            size = sizes.mascotLg,
                                            useThemeAccent = false,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.stepBadge)
                                            .clip(CircleShape)
                                            .background(colors.warningContainer)
                                            .border(sizes.borderAccent, colors.background, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = colors.onWarning,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(spacing.md))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shapes.card)
                                        .background(colors.warningContainer)
                                        .padding(spacing.md),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    Text(
                                        text = stringResource(R.string.ai_not_connected_title),
                                        style = typography.sectionHeading,
                                        color = colors.onWarning,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = stringResource(R.string.ai_not_connected_chat_body),
                                        style = typography.body,
                                        color = colors.onWarning,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                Spacer(modifier = Modifier.height(spacing.md))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(sizes.primaryActionHeight)
                                        .clip(shapes.buttonLarge)
                                        .background(colors.accent)
                                        .clickable(onClick = onOpenSettings),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.ai_not_connected_open_settings),
                                        style = typography.button,
                                        color = colors.onAccent,
                                    )
                                }
                                Spacer(modifier = Modifier.height(spacing.xs))
                                TextButton(onClick = { showApiKeyHelpSheet = true }) {
                                    Text(
                                        text = stringResource(R.string.ai_not_connected_where_key),
                                        style = typography.bodyMedium,
                                        color = colors.accent,
                                    )
                                }
                            } else {
                                StrawberryMascot(
                                    mood = StrawberryMascotMood.WELCOME,
                                    size = if (isImeVisible) sizes.mascotMd else sizes.mascotLg,
                                    useThemeAccent = true,
                                )
                                AnimatedVisibility(
                                    visible = !isImeVisible,
                                    enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                                        expandVertically(tween(200, easing = FastOutSlowInEasing)),
                                    exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                                        shrinkVertically(tween(200, easing = FastOutSlowInEasing)),
                                ) {
                                    Text(
                                        text = stringResource(R.string.chat_hero_welcome),
                                        style = typography.body,
                                        color = colors.inkMuted,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = spacing.md, start = spacing.md, end = spacing.md),
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = spacing.screenHorizontal,
                                vertical = spacing.sm,
                            ),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                if (msg.isUser) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.84f)
                                                .clip(shapes.card)
                                                .background(colors.accent)
                                                .padding(spacing.md),
                                        ) {
                                            Text(
                                                text = msg.text,
                                                style = typography.body,
                                                color = colors.onAccent,
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        // Persistent 36dp strawberry mascot avatar beside every assistant reply
                                        Box(
                                            modifier = Modifier
                                                .size(sizes.chatAvatarSize)
                                                .clip(CircleShape)
                                                .background(colors.surface)
                                                .border(sizes.borderThin, colors.cardBorder, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            StrawberryMascot(
                                                mood = StrawberryMascotMood.CURIOUS,
                                                size = sizes.iconLg,
                                                useThemeAccent = true,
                                            )
                                        }

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
                                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                        ) {
                                            // Intro / conversational bubble
                                            if (msg.text.isNotBlank()) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(shapes.card)
                                                        .background(if (msg.isError) colors.warningContainer else colors.surface)
                                                        .border(
                                                            sizes.borderThin,
                                                            if (msg.isError) colors.warningContainer else colors.cardBorder,
                                                            shapes.card,
                                                        )
                                                        .padding(spacing.md),
                                                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                                ) {
                                                    if (msg.isError) {
                                                        Text(
                                                            text = stringResource(R.string.chat_not_sent_label),
                                                            style = typography.overline,
                                                            color = colors.onWarning,
                                                        )
                                                    }
                                                    Text(
                                                        text = msg.text,
                                                        style = typography.body,
                                                        color = if (msg.isError) colors.onWarning else colors.ink,
                                                    )
                                                    if (msg.isError && !msg.retryQuestion.isNullOrBlank()) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(shapes.chip)
                                                                .background(colors.accent)
                                                                .clickable(enabled = !isThinking) {
                                                                    sendQuestion(msg.retryQuestion, isRetry = true)
                                                                }
                                                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                                                        ) {
                                                            Text(
                                                                text = stringResource(R.string.ai_chat_retry),
                                                                style = typography.chip,
                                                                color = colors.onAccent,
                                                            )
                                                        }
                                                    } else if (msg.recipeCard == null && msg.canSaveAsRecipe && onSaveMessageAsRecipe != null) {
                                                        Row(
                                                            modifier = Modifier
                                                                .padding(top = spacing.xxs)
                                                                .clip(shapes.chip)
                                                                .background(colors.accent)
                                                                .clickable(enabled = !isThinking) {
                                                                    onSaveMessageAsRecipe(msg.text)
                                                                }
                                                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.BookmarkAdd,
                                                                contentDescription = null,
                                                                tint = colors.onAccent,
                                                                modifier = Modifier.size(sizes.iconSm),
                                                            )
                                                            Text(
                                                                text = stringResource(R.string.chat_recipe_save_btn),
                                                                style = typography.chip,
                                                                color = colors.onAccent,
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // Native structured Zbirka Recipe Card inside chat
                                            msg.recipeCard?.let { card ->
                                                ChatStructuredRecipeCard(
                                                    card = card,
                                                    isUkrainian = isUkrainian,
                                                    isFollowUpEnabled = isOnline && hasApiKey && !isThinking,
                                                    onSaveOffline = { scaledServings ->
                                                        if (onSaveStructuredRecipe != null) {
                                                            onSaveStructuredRecipe(card.toRecipeDraft(scaledServings))
                                                        } else {
                                                            onSaveMessageAsRecipe?.invoke(msg.text)
                                                        }
                                                    },
                                                    onFollowUpClick = { followUp -> sendQuestion(followUp) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // In-feed incoming typing bubble with 36dp strawberry avatar + 3 pulsing dots
                            if (isThinking) {
                                item(key = "typing_bubble") {
                                    InFeedTypingBubble()
                                }
                            }
                        }
                    }
                }

                // Starter chips ("Спробуйте") — visible ONLY in empty chat above input bar
                AnimatedVisibility(
                    visible = isEmpty,
                    enter = fadeIn(tween(200)) + expandVertically(tween(220), expandFrom = Alignment.Bottom),
                    exit = fadeOut(tween(180)) + shrinkVertically(tween(220), shrinkTowards = Alignment.Bottom),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_try_label),
                            style = typography.overline,
                            color = colors.inkMuted,
                        )
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { alpha = if (hasApiKey && isOnline) 1f else 0.45f },
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            maxLines = 2,
                        ) {
                            visiblePrompts.forEach { prompt ->
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = sizes.minTouchTarget)
                                        .clip(shapes.chip)
                                        .background(colors.surface)
                                        .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                        .clickable(enabled = hasApiKey && !isThinking && isOnline) { sendQuestion(prompt) }
                                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = prompt,
                                        style = typography.chip,
                                        color = if (hasApiKey && isOnline) colors.ink else colors.inkMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom question input bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = sizes.primaryActionHeight)
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = sizes.searchBarHeight)
                            .heightIn(min = sizes.searchBarHeight, max = sizes.chatInputMaxHeight)
                            .clip(shapes.card)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.card)
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = stringResource(
                                    if (hasApiKey) R.string.ai_chat_placeholder else R.string.ai_not_connected_input_hint,
                                ),
                                style = typography.body,
                                color = colors.inkMuted,
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { if (hasApiKey) inputText = it },
                            enabled = hasApiKey,
                            textStyle = typography.body.copy(color = colors.ink),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    val canSend = hasApiKey && inputText.isNotBlank() && !isThinking
                    Box(
                        modifier = Modifier
                            .size(sizes.primaryActionHeight)
                            .clip(CircleShape)
                            .background(if (canSend) colors.accent else colors.surfaceMuted)
                            .clickable(enabled = canSend) { sendQuestion(inputText) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.ai_chat_send),
                            tint = if (canSend) colors.onAccent else colors.inkMuted,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }
                }
            }

            if (showApiKeyHelpSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showApiKeyHelpSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    shape = shapes.sheetTop,
                    containerColor = colors.background,
                    scrimColor = colors.scrim,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Text(
                            text = stringResource(R.string.ai_key_help_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                        Text(
                            text = stringResource(R.string.ai_key_help_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(colors.accent)
                                .clickable {
                                    showApiKeyHelpSheet = false
                                    onOpenSettings()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.ai_not_connected_open_settings),
                                style = typography.button,
                                color = colors.onAccent,
                            )
                        }
                    }
                }
            }

            if (showNewChatConfirm) {
                AlertDialog(
                    onDismissRequest = { showNewChatConfirm = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.chat_new_confirm_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.chat_new_confirm_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showNewChatConfirm = false
                                persistActiveThread(messages)
                                val freshId = UUID.randomUUID().toString()
                                activeThreadId = freshId
                                historyStore.setActiveThreadId(freshId)
                                messages = emptyList()
                                inputText = ""
                                attachedRecipe = null
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.chat_menu_new),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showNewChatConfirm = false }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            }

            if (showHistorySheet) {
                ModalBottomSheet(
                    onDismissRequest = { showHistorySheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    shape = shapes.sheetTop,
                    containerColor = colors.background,
                    scrimColor = colors.scrim,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_history_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                        if (savedThreads.isEmpty()) {
                            Text(
                                text = stringResource(R.string.chat_history_empty),
                                style = typography.body,
                                color = colors.inkMuted,
                                modifier = Modifier.padding(vertical = spacing.md),
                            )
                        } else {
                            savedThreads.forEach { thread ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shapes.button)
                                        .background(colors.surface)
                                        .border(
                                            sizes.borderThin,
                                            if (thread.id == activeThreadId) colors.accent else colors.cardBorder,
                                            shapes.button,
                                        )
                                        .clickable {
                                            activeThreadId = thread.id
                                            historyStore.setActiveThreadId(thread.id)
                                            messages = thread.messages.map { m ->
                                                ChatMessage(
                                                    id = m.id,
                                                    text = m.text,
                                                    isUser = m.isUser,
                                                    isError = m.isError,
                                                    retryQuestion = m.retryQuestion,
                                                    canSaveAsRecipe = m.canSaveAsRecipe,
                                                    recipeCard = m.recipeCard,
                                                )
                                            }
                                            showHistorySheet = false
                                        }
                                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = thread.title,
                                        style = typography.bodyMedium,
                                        color = colors.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.minTouchTarget)
                                            .clip(CircleShape)
                                            .clickable {
                                                savedThreads = historyStore.deleteThread(thread.id)
                                                if (thread.id == activeThreadId) {
                                                    activeThreadId = UUID.randomUUID().toString()
                                                    messages = emptyList()
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = colors.inkMuted,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InFeedTypingBubble() {
    val colors = ZbirkaTheme.colors
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val a11yLabel = stringResource(R.string.chat_typing_a11y)

    val transition = rememberInfiniteTransition(label = "chat_typing_dots")
    val dot1 by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 0, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot1",
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot2",
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot3",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = a11yLabel },
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(sizes.chatAvatarSize)
                .clip(CircleShape)
                .background(colors.surface)
                .border(sizes.borderThin, colors.cardBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            StrawberryMascot(
                mood = StrawberryMascotMood.CELEBRATE,
                size = sizes.iconLg,
                useThemeAccent = true,
            )
        }
        Row(
            modifier = Modifier
                .clip(shapes.card)
                .background(colors.surface)
                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(dot1, dot2, dot3).forEach { alpha ->
                Box(
                    modifier = Modifier
                        .size(sizes.typingDotSize)
                        .graphicsLayer { this.alpha = alpha }
                        .clip(CircleShape)
                        .background(colors.accent),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatStructuredRecipeCard(
    card: ChatRecipeCardData,
    isUkrainian: Boolean,
    isFollowUpEnabled: Boolean = true,
    onSaveOffline: (scaledServings: Int) -> Unit,
    onFollowUpClick: (String) -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    var currentServings by remember(card.title, card.servings) {
        mutableIntStateOf(card.servings.coerceIn(1, 24))
    }
    var stepsExpanded by remember(card.title) { mutableStateOf(false) }

    val baseServings = card.servings.coerceAtLeast(1)
    val scaleFactor = currentServings.toDouble() / baseServings.toDouble()

    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.card)
                .background(colors.surface)
                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                .padding(spacing.md)
                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = card.title,
                style = typography.sectionHeading,
                color = colors.ink,
            )

            // Metadata row: N порцій · X хв · духовка Y °C
            val servingsText = pluralStringResource(R.plurals.servings_count_plural, currentServings, currentServings)
            val metaParts = buildList {
                add(servingsText)
                if (card.timeMin > 0) add(stringResource(R.string.meta_minutes, card.timeMin))
                card.temperatureC?.let { add(stringResource(R.string.chat_recipe_oven_meta, it)) }
            }
            Text(
                text = metaParts.joinToString(" · "),
                style = typography.caption,
                color = colors.inkMuted,
            )

            HorizontalDivider(thickness = sizes.borderThin, color = colors.cardBorder)

            // Ingredients list (live scaled)
            Text(
                text = stringResource(R.string.review_gate_section_ingredients),
                style = typography.overline,
                color = colors.inkMuted,
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                card.ingredients.forEach { ing ->
                    val parsedUnit = IngredientParser.parseQuantityOnly(ing.unit.ifBlank { "за смаком" })
                    val qtyText = if (ing.amount != null) {
                        val scaled = PortionScaler.roundForUnit(ing.amount * scaleFactor, parsedUnit.unit)
                        val fmt = PortionScaler.formatAmount(scaled, null, parsedUnit.unit)
                        val u = SmartUnitSuggestionPolicy.normalizeUnitToUkrainian(ing.unit)
                        if (u.isBlank()) fmt else "$fmt $u"
                    } else {
                        ing.unit.ifBlank { if (isUkrainian) "за смаком" else "to taste" }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = SmartUnitSuggestionPolicy.capitalizeFirst(ing.name),
                            style = typography.body,
                            color = colors.ink,
                            modifier = Modifier.weight(1f).padding(end = spacing.sm),
                        )
                        Text(
                            text = qtyText,
                            style = typography.cardTitle,
                            color = colors.ink,
                        )
                    }
                }
            }

            // Collapsible steps section (collapsed by default)
            if (card.steps.isNotEmpty()) {
                HorizontalDivider(thickness = sizes.borderThin, color = colors.cardBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.minTouchTarget)
                        .clickable { stepsExpanded = !stepsExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.chat_recipe_steps_header, card.steps.size),
                        style = typography.cardTitle,
                        color = colors.ink,
                    )
                    Icon(
                        imageVector = if (stepsExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = colors.inkMuted,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                }
                AnimatedVisibility(visible = stepsExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        card.steps.forEachIndexed { idx, stepText ->
                            Text(
                                text = "${idx + 1}. $stepText",
                                style = typography.body,
                                color = colors.ink,
                            )
                        }
                    }
                }
            }

            // Actions: Primary blue concise "У Збірку" + Secondary outlined "Порції: N"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .heightIn(min = sizes.minTouchTarget)
                        .clip(shapes.buttonLarge)
                        .background(colors.accent)
                        .clickable { onSaveOffline(currentServings) }
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.chat_recipe_save_short),
                        style = typography.button,
                        color = colors.onAccent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = sizes.minTouchTarget)
                        .clip(shapes.buttonLarge)
                        .background(colors.background)
                        .border(sizes.borderThin, colors.outlineStrong, shapes.buttonLarge)
                        .clickable {
                            currentServings = if (currentServings >= 12) 1 else currentServings + 1
                        }
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${stringResource(R.string.chat_recipe_servings_btn)}: $currentServings",
                        style = typography.button,
                        color = colors.ink,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        // Dynamic context-aware follow-up chips below recipe card (never suggesting "Без духовки" if no oven)
        val defaultReplace = stringResource(R.string.chat_followup_replace)
        val defaultFewer = stringResource(R.string.chat_followup_fewer_servings)
        val defaultNoOven = stringResource(R.string.chat_followup_no_oven)
        val followUps = remember(card.quickReplies, card.temperatureC, isUkrainian) {
            val fromAi = card.quickReplies
                .filter { chip ->
                    if (card.temperatureC == null) {
                        val lower = chip.lowercase()
                        !lower.contains("духов") && !lower.contains("oven")
                    } else {
                        true
                    }
                }
                .take(3)
            if (fromAi.size >= 2) {
                fromAi
            } else if (card.temperatureC != null) {
                listOf(defaultReplace, defaultFewer, defaultNoOven)
            } else {
                listOf(
                    defaultReplace,
                    defaultFewer,
                    if (isUkrainian) "Швидший варіант" else "Faster version",
                )
            }
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = if (isFollowUpEnabled) 1f else 0.45f },
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            followUps.forEach { label ->
                Box(
                    modifier = Modifier
                        .clip(shapes.chip)
                        .background(colors.surface)
                        .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                        .clickable(enabled = isFollowUpEnabled) { onFollowUpClick(label) }
                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                ) {
                    Text(
                        text = label,
                        style = typography.caption,
                        color = if (isFollowUpEnabled) colors.ink else colors.inkMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
