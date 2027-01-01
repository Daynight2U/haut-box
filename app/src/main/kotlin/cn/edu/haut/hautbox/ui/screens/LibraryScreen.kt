package cn.edu.haut.hautbox.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.data.campus.BookHolding
import cn.edu.haut.hautbox.data.campus.CatalogBook
import cn.edu.haut.hautbox.data.campus.HautLibraryOpacClient
import cn.edu.haut.hautbox.data.campus.LibraryAuthRequired
import cn.edu.haut.hautbox.data.campus.LibraryWebSession
import cn.edu.haut.hautbox.data.campus.LibraryHomeOverview
import cn.edu.haut.hautbox.data.campus.LibrarySearchField
import cn.edu.haut.hautbox.data.campus.LibrarySearchResult
import cn.edu.haut.hautbox.ui.components.EmptyStateCard
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassIconButton
import cn.edu.haut.hautbox.ui.components.GlassPillButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.SectionEyebrow
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onBack: () -> Unit,
    initialOverview: LibraryHomeOverview? = null,
    searchHistory: List<String> = emptyList(),
    savedBooks: List<CatalogBook> = emptyList(),
    onRecordSearch: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onToggleSaveBook: (CatalogBook) -> Unit = {},
    onOpenWebUrl: ((String) -> Unit)? = null,
    connectLibrary: @Composable (onConnected: () -> Unit, onCancel: () -> Unit) -> Unit = { connected, cancel ->
        val home = HautLibraryOpacClient.webSearchUrl("", LibrarySearchField.ALL)
        LibraryWebAccess(false, home, cancel, connected, { onOpenWebUrl?.invoke(home) }, resumeOnReturn = true)
    },
    search: (String, LibrarySearchField, Int, LibraryWebSession?) -> Result<LibrarySearchResult> =
        { keyword, field, page, session -> HautLibraryOpacClient.searchBooks(keyword, field, page, session = session) },
) {
    val t = LocalHautTokens.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var query by remember { mutableStateOf("") }
    var field by remember { mutableStateOf(LibrarySearchField.ALL) }
    var overview by remember { mutableStateOf(initialOverview) }
    var searchBooks by remember { mutableStateOf<List<CatalogBook>?>(null) }
    var totalCount by remember { mutableStateOf(0) }
    var currentPage by remember { mutableStateOf(1) }
    var loadingMore by remember { mutableStateOf(false) }
    var activeKeyword by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(initialOverview == null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isDemoFallback by remember { mutableStateOf(initialOverview?.isDemoFallback == true) }
    var selectedBook by remember { mutableStateOf<CatalogBook?>(null) }

    var activeField by remember { mutableStateOf(field) }
    var needsAuth by remember { mutableStateOf(false) }
    var webQuery by remember { mutableStateOf<Pair<String, LibrarySearchField>?>(null) }
    val context = LocalContext.current
    val session = remember(context) { LibraryCookies.activeSession(context) }
    var connecting by remember { mutableStateOf(false) }
    var requestId by remember { mutableStateOf(0) }

    fun clearResults() {
        requestId++
        connecting = false
        query = ""
        activeKeyword = null
        searchBooks = null
        errorMsg = null
        needsAuth = false
        loading = false
        loadingMore = false
        isDemoFallback = overview?.isDemoFallback == true
    }

    fun loadHome() {
        loading = true
        errorMsg = null
        scope.launch {
            val home = withContext(Dispatchers.IO) { HautLibraryOpacClient.fetchHomeOverview(session) }
            overview = home
            if (activeKeyword != null) return@launch
            isDemoFallback = home.isDemoFallback
            loading = false
        }
    }

    LaunchedEffect(initialOverview) {
        if (initialOverview == null) {
            loadHome()
        }
    }

    fun requestPage(keyword: String, target: LibrarySearchField, page: Int, allowConnect: Boolean = true) {
        val id = ++requestId
        needsAuth = false
        isDemoFallback = false
        loading = page == 1
        loadingMore = page > 1
        errorMsg = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { search(keyword, target, page, session) }
            if (id != requestId) return@launch
            loading = false
            loadingMore = false
            result.onSuccess { r ->
                activeField = r.field
                searchBooks = if (page == 1) r.books else searchBooks.orEmpty() + r.books
                totalCount = r.totalCount
                currentPage = page
            }.onFailure { err ->
                if (page == 1) {
                    searchBooks = emptyList()
                    totalCount = 0
                }
                needsAuth = err is LibraryAuthRequired
                errorMsg = err.message ?: "馆藏暂时无法连接"
                // 每次用户请求至多接续一次认证，避免会话过期时循环跳转。
                connecting = needsAuth && allowConnect && session != null
            }
        }
    }

    fun executeSearch(kw: String = query, targetField: LibrarySearchField = field) {
        val clean = HautLibraryOpacClient.normalizeKeyword(kw, targetField)
        if (clean.isBlank()) {
            clearResults()
            return
        }
        keyboard?.hide()
        onRecordSearch(clean)
        query = clean
        activeField = targetField
        activeKeyword = clean
        currentPage = 0
        searchBooks = emptyList()
        requestPage(clean, targetField, 1)
    }

    fun loadNextPage() {
        val kw = activeKeyword ?: return
        if (!loading && !loadingMore) requestPage(kw, activeField, currentPage + 1)
    }

    if (connecting) {
        connectLibrary(
            {
                connecting = false
                activeKeyword?.let { requestPage(it, activeField, currentPage + 1, allowConnect = false) }
            },
            { connecting = false },
        )
        return
    }

    val displayedBooks = searchBooks ?: overview?.hotBooks ?: HautLibraryOpacClient.demoBooks()
    val keywords = overview?.hotKeywords ?: HautLibraryOpacClient.defaultKeywords

    fun retry() {
        val key = activeKeyword
        if (key == null) loadHome()
        else if (!searchBooks.isNullOrEmpty() && errorMsg != null) loadNextPage()
        else executeSearch(key, activeField)
    }

    val officialUrl = HautLibraryOpacClient.webSearchUrl(activeKeyword.orEmpty(), activeField)
    webQuery?.let { (keyword, searchField) ->
        val url = HautLibraryOpacClient.webSearchUrl(keyword, searchField)
        LibraryWebAccess(
            hasQuery = keyword.isNotBlank(),
            url = url,
            onClose = { webQuery = null },
            onExternal = { onOpenWebUrl?.invoke(url) },
            onRetry = {
                webQuery = null
                when {
                    keyword.isBlank() -> if (activeKeyword == null) loadHome()
                    keyword == activeKeyword && searchField == activeField -> retry()
                    else -> executeSearch(keyword, searchField)
                }
            },
        )
        return
    }

    PageTopPadding {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(
                icon = HautIcons.Back,
                contentDescription = "返回",
                onClick = onBack,
                size = 38.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "河南工业大学图书馆",
                    fontSize = 11.5.sp,
                    color = t.textTertiary,
                )
                Text(
                    text = "馆藏检索",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = t.textPrimary,
                )
            }
            GlassPillButton(
                label = "移动馆藏",
                showArrow = false,
                onClick = {
                    keyboard?.hide()
                    webQuery = query to field
                },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 搜索区
            item {
                GlassCard(radius = 22.dp, padding = PaddingValues(14.dp), strong = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = field.placeholder,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = HautIcons.Search,
                                    contentDescription = null,
                                    tint = t.textTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            trailingIcon = {
                                if (query.isNotEmpty() || activeKeyword != null) {
                                    IconButton(onClick = {
                                        clearResults()
                                    }) {
                                        Icon(
                                            imageVector = HautIcons.Close,
                                            contentDescription = "清除",
                                            tint = t.textTertiary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { executeSearch() }),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = t.primary,
                                unfocusedBorderColor = t.border,
                                focusedTextColor = t.textPrimary,
                                unfocusedTextColor = t.textPrimary,
                            ),
                        )
                        GlassPillButton(
                            label = "检索",
                            accent = true,
                            showArrow = false,
                            onClick = { executeSearch() },
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LibrarySearchField.entries) { f ->
                            val selected = f == field
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) t.primary.copy(alpha = if (t.isDark) 0.24f else 0.14f)
                                        else t.well,
                                    )
                                    .border(
                                        0.7.dp,
                                        if (selected) t.primary.copy(alpha = 0.45f) else t.border,
                                        CircleShape,
                                    )
                                    .clickable {
                                        field = f
                                        if (activeKeyword != null && query.isNotBlank()) {
                                            executeSearch(query, f)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = f.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) t.primary else t.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // 最近搜索历史
            if (activeKeyword == null && searchHistory.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionEyebrow("最近搜索")
                        Text(
                            text = "清空",
                            fontSize = 11.5.sp,
                            color = t.textTertiary,
                            modifier = Modifier
                                .clickable(onClick = onClearHistory)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (kw in searchHistory) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(t.well)
                                    .border(0.7.dp, t.border, CircleShape)
                                    .clickable { executeSearch(kw, LibrarySearchField.ALL) }
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text(text = kw, fontSize = 12.sp, color = t.textSecondary)
                            }
                        }
                    }
                }
            }

            // 离线书单收藏（无网也可在书架边查索书号）
            if (activeKeyword == null && savedBooks.isNotEmpty()) {
                item { SectionEyebrow("我的书单收藏（${savedBooks.size} · 离线可读索书号）") }
                items(savedBooks, key = { "saved_${it.bibId}_${it.callNo}_${it.title}" }) { book ->
                    CatalogBookCard(book = book, onClick = { selectedBook = book })
                }
            }

            // 热门检索词
            if (activeKeyword == null && keywords.isNotEmpty()) {
                item {
                    SectionEyebrow("校园热搜词")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (kw in keywords) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(t.panelStrong)
                                    .border(0.75.dp, t.border, CircleShape)
                                    .clickable { executeSearch(kw, LibrarySearchField.ALL) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = kw,
                                    fontSize = 12.5.sp,
                                    color = t.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            if (needsAuth) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("馆藏会话尚未连接", color = t.textPrimary, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassPillButton(label = "继续检索", accent = true, showArrow = false, onClick = { retry() })
                                if (onOpenWebUrl != null) {
                                    GlassPillButton(label = "浏览器查书", showArrow = false, onClick = { onOpenWebUrl(officialUrl) })
                                }
                            }
                        }
                    }
                }
            } else if (errorMsg != null || isDemoFallback) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.warning.copy(alpha = if (t.isDark) 0.16f else 0.10f))
                            .border(0.7.dp, t.warning.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = errorMsg ?: "当前显示馆藏示例书目，点击可查看借阅状态；联网检索将实时直连图书馆。",
                            fontSize = 12.sp,
                            color = t.warning,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "重试",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = t.primary,
                            modifier = Modifier
                                .clickable {
                                    retry()
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                        if (onOpenWebUrl != null) {
                            Text(
                                text = "网页版",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = t.secondary,
                                modifier = Modifier
                                    .clickable { onOpenWebUrl(officialUrl) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            if (!loading && (errorMsg == null || displayedBooks.isNotEmpty())) item {
                SectionEyebrow(
                    if (activeKeyword != null) "检索结果 · 共 $totalCount 册相关（${displayedBooks.size} 条）"
                    else "热门馆藏推荐",
                )
            }

            if (loading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = t.primary, strokeWidth = 2.5.dp)
                    }
                }
            } else if (displayedBooks.isEmpty() && !needsAuth) {
                item {
                    EmptyStateCard(
                        icon = HautIcons.Book,
                        title = if (errorMsg != null) "馆藏检索连接失败" else "未找到匹配馆藏",
                        subtitle = if (errorMsg != null) {
                            "请确认手机网络正常后点击重试，或稍后再试。"
                        } else {
                            "请尝试缩短关键词或切换为「全部」检索字段。"
                        },
                        actionLabel = if (errorMsg != null) "重新检索" else null,
                        onAction = if (errorMsg != null && activeKeyword != null) {
                            { executeSearch(activeKeyword!!, field) }
                        } else null,
                    )
                }
            } else {
                itemsIndexed(displayedBooks, key = { idx, it -> "${idx}_${it.bibId}_${it.callNo}" }) { _, book ->
                    CatalogBookCard(book = book, onClick = { selectedBook = book })
                }
                if (!needsAuth && activeKeyword != null && displayedBooks.size < totalCount) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (loadingMore) {
                                CircularProgressIndicator(color = t.primary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                            } else {
                                GlassPillButton(
                                    label = "加载更多（已显示 ${displayedBooks.size} / $totalCount）",
                                    accent = true,
                                    showArrow = false,
                                    onClick = ::loadNextPage,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.navigationBarsPadding()) }
        }
    }

    selectedBook?.let { book ->
        val bookKey = book.bibId.ifBlank { "${book.title}::${book.callNo}" }
        val isSaved = savedBooks.any { it.bibId.ifBlank { "${it.title}::${it.callNo}" } == bookKey }
        BookHoldingsSheet(
            session = session,
            book = book,
            isSaved = isSaved,
            onToggleSave = { onToggleSaveBook(book) },
            onDismiss = { selectedBook = null },
        )
    }
}

@Composable
private fun CatalogBookCard(
    book: CatalogBook,
    onClick: () -> Unit,
) {
    val t = LocalHautTokens.current
    val avail = book.availableCount > 0
    val statusColor = if (avail) t.success else t.warning

    GlassCard(
        radius = 20.dp,
        padding = PaddingValues(15.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = t.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (book.bibliography.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = book.bibliography,
                        fontSize = 12.sp,
                        color = t.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = if (t.isDark) 0.20f else 0.12f))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (book.totalCount > 0) "可借 ${book.availableCount}/${book.totalCount}" else if (avail) "在架" else "查看馆藏",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (book.callNo.isNotBlank()) {
                Text(
                    text = "索书号 ${book.callNo}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = t.primary,
                )
            }
            if (book.isbn.isNotBlank()) {
                Text(
                    text = "ISBN ${book.isbn}",
                    fontSize = 11.sp,
                    color = t.textTertiary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookHoldingsSheet(
    session: LibraryWebSession?,
    book: CatalogBook,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    var holdings by remember(book.bibId) { mutableStateOf(book.inlineHoldings) }
    var loadingHoldings by remember(book.bibId) { mutableStateOf(book.inlineHoldings.isEmpty()) }
    var holdingsError by remember(book.bibId) { mutableStateOf<String?>(null) }

    LaunchedEffect(book.bibId) {
        if (book.inlineHoldings.isEmpty()) {
            val res = withContext(Dispatchers.IO) { HautLibraryOpacClient.fetchHoldings(book, session) }
            loadingHoldings = false
            res.onSuccess { holdings = it }
                .onFailure { holdingsError = it.message ?: "馆藏详情获取失败" }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (t.isDark) Color(0xFF10192E) else Color(0xFFFDFEFF),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = book.title,
                    fontSize = 18.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = t.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                GlassPillButton(
                    label = if (isSaved) "已收藏" else "收藏书单",
                    accent = isSaved,
                    showArrow = false,
                    onClick = onToggleSave,
                )
            }
            if (book.bibliography.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = book.bibliography, fontSize = 12.5.sp, color = t.textSecondary)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (book.callNo.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(t.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "索书号 ${book.callNo}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = t.primary,
                        )
                    }
                }
                if (book.isbn.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(t.well)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "ISBN ${book.isbn}",
                            fontSize = 12.sp,
                            color = t.textSecondary,
                        )
                    }
                }
            }
            if (book.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = book.summary,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = t.textSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "馆藏复本分布",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = t.textPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))

            when {
                loadingHoldings -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = t.primary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                }
                holdingsError != null && holdings.isEmpty() -> {
                    Text(text = holdingsError ?: "", fontSize = 12.5.sp, color = t.warning)
                }
                holdings.isEmpty() -> {
                    Text(text = "暂无单册复本记录，可至图书馆服务台咨询。", fontSize = 12.5.sp, color = t.textTertiary)
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        holdings.take(10).forEachIndexed { i, h ->
                            HoldingItemRow(holding = h)
                            if (i != holdings.take(10).lastIndex) {
                                HorizontalDivider(thickness = 0.5.dp, color = t.border)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldingItemRow(holding: BookHolding) {
    val t = LocalHautTokens.current
    val fg = if (holding.isAvailable) t.success else t.textTertiary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = holding.location,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = t.textPrimary,
            )
            if (holding.barcode.isNotBlank() || holding.callNo.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = listOfNotNull(
                        holding.callNo.takeIf { it.isNotBlank() },
                        holding.barcode.takeIf { it.isNotBlank() }?.let { "条码 $it" },
                    ).joinToString(" · "),
                    fontSize = 11.5.sp,
                    color = t.textTertiary,
                )
            }
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(fg.copy(alpha = 0.14f))
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                text = holding.status,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
            )
        }
    }
}
