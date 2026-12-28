// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.R
import helium314.keyboard.latin.dictionary.history.UserHistoryDictionary
import helium314.keyboard.latin.utils.BackButton
import helium314.keyboard.latin.utils.CloseIcon
import helium314.keyboard.latin.utils.SearchIcon
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.getSecondaryLocales
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.DropDownField
import helium314.keyboard.settings.dialogs.ThreeButtonAlertDialog
import helium314.keyboard.settings.screens.EditWordDialog
import helium314.keyboard.settings.screens.PersonalWord
import helium314.keyboard.settings.screens.addWord
import helium314.keyboard.settings.screens.deleteWord
import helium314.keyboard.settings.screens.getAllWords
import helium314.keyboard.settings.screens.getLocaleDisplayNameForUserDictSettings
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class WordsTab(@StringRes val title: Int, @PluralsRes val search: Int, @StringRes val empty: Int, @StringRes val add: Int?) {
    OWN(R.string.cadmus_words_own, R.plurals.cadmus_search_words, R.string.cadmus_no_own_words, R.string.user_dict_add_word_button),
    LEARNED(R.string.cadmus_words_learned, R.plurals.cadmus_search_words, R.string.cadmus_no_learned_words, null),
    BLOCKED(R.string.cadmus_words_blocked, R.plurals.cadmus_search_words, R.string.cadmus_no_blocked_words, R.string.cadmus_block_word),
    SNIPPETS(R.string.cadmus_words_snippets, R.plurals.cadmus_search_snippets, R.string.cadmus_no_snippets, R.string.cadmus_add_snippet),
}

/** One line of the list. [delete] and [undo] work on the stored words and run away from the screen. */
private class WordRow(val title: String, val detail: String, val item: Any, val delete: () -> Unit, val undo: () -> Unit)

/** the languages the keyboard writes, with those added to a main language */
fun usedLocales(): List<Locale> = SubtypeSettings.getEnabledSubtypes(true)
    .flatMap { listOf(it.locale()) + getSecondaryLocales(it.extraValue) }.distinct()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordsScreen(startTab: WordsTab, onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(startTab) }
    var search by rememberSaveable { mutableStateOf("") }
    var changes by remember { mutableIntStateOf(0) } // reads the words again
    var edited: Any? by remember { mutableStateOf(null) }
    var isAdding by rememberSaveable { mutableStateOf(false) }
    var loaded: Pair<WordsTab, List<WordRow>>? by remember { mutableStateOf(null) }
    val typoMarks = remember { TypoMarks { likelyTypos(ctx, usedLocales(), it) } }
    LaunchedEffect(tab, changes) { loaded = withContext(Dispatchers.IO) { tab to rowsOf(tab, ctx, typoMarks) } }
    BackHandler { if (search.isNotEmpty()) search = "" else onClickBack() }

    fun delete(row: WordRow) = scope.launch {
        withContext(Dispatchers.IO) { row.delete() }
        changes++
        snackbar.currentSnackbarData?.dismiss()
        val result = snackbar.showSnackbar(ctx.getString(R.string.cadmus_word_deleted, row.title),
            ctx.getString(R.string.cadmus_undo), duration = SnackbarDuration.Long)
        if (result != SnackbarResult.ActionPerformed) return@launch
        withContext(Dispatchers.IO) { row.undo() }
        changes++
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        topBar = { TopAppBar(
            title = { Text(stringResource(R.string.cadmus_page_words)) },
            navigationIcon = { BackButton(onClickBack) },
            actions = { tab.add?.let { add ->
                IconButton({ isAdding = true }) { Icon(painterResource(R.drawable.ic_plus), stringResource(add)) }
            } }
        ) },
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(
            bottom = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding())) }
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding)) {
            val tabs: @Composable () -> Unit = {
                WordsTab.entries.forEach {
                    Tab(it == tab, { tab = it; search = "" }, text = {
                        Text(stringResource(it.title), maxLines = 1, overflow = TextOverflow.Ellipsis) })
                }
            }
            // in large font four equal tabs would cut their names off, so they scroll
            if (LocalDensity.current.fontScale > 1.3f) PrimaryScrollableTabRow(tab.ordinal, edgePadding = 0.dp, divider = { }, tabs = tabs)
            else PrimaryTabRow(tab.ordinal, divider = { }, tabs = tabs)
            val rows = loaded?.takeIf { it.first == tab }?.second ?: return@Column // still reading
            if (rows.isEmpty()) return@Column Hint(stringResource(tab.empty))
            SearchField(search, pluralStringResource(tab.search, rows.size, rows.size)) { search = it }
            val found = rows.filter { it.title.contains(search.trim(), true) || tab == WordsTab.SNIPPETS && it.detail.contains(search.trim(), true) }
            if (found.isEmpty()) return@Column Hint(stringResource(R.string.cadmus_no_word_found))
            val canEdit = tab == WordsTab.OWN || tab == WordsTab.SNIPPETS
            WordList(found, if (canEdit) ({ edited = it.item }) else null) { delete(it) }
        }
    }

    fun dismiss() { isAdding = false; edited = null; changes++ }
    val item = edited
    when {
        tab == WordsTab.OWN && item is PersonalWord -> EditWordDialog(item, item.locale, ::dismiss)
        tab == WordsTab.OWN && isAdding -> EditWordDialog(PersonalWord("", null, null, null), usedLocales().firstOrNull(), ::dismiss)
        tab == WordsTab.BLOCKED && isAdding -> BlockWordDialog(::dismiss)
        tab == WordsTab.SNIPPETS && (item is String || isAdding) -> {
            val snippets = Snippets.read(ctx.prefs())
            EditSnippetDialog(item as? String ?: "", snippets, { Snippets.write(ctx.prefs(), it) }, ::dismiss)
        }
    }
}

private fun rowsOf(tab: WordsTab, context: Context, typoMarks: TypoMarks): List<WordRow> = when (tab) {
    WordsTab.OWN -> getAllWords(context).map { word ->
        val language = word.locale.getLocaleDisplayNameForUserDictSettings(context)
        WordRow(word.word, listOfNotNull(language, word.shortcut?.let { context.getString(R.string.cadmus_word_shortcut, it) }).joinToString(),
            word, { deleteWord(word, word.locale, context.contentResolver) }, { addWord(word, word.locale, context) })
    }
    WordsTab.LEARNED -> {
        val levels = sortedMapOf<String, MutableMap<UserHistoryDictionary, Int>>(String.CASE_INSENSITIVE_ORDER.thenBy { it })
        usedLocales().forEach { locale ->
            val dictionary = UserHistoryDictionary.getDictionary(context, locale)
            dictionary.wordLevels.forEach { (word, level) -> levels.getOrPut(word) { LinkedHashMap() }[dictionary] = level }
        }
        val newWords = NewWords.of(context)
        val own = getAllWords(context).map { it.word }.toSet()
        // seldom used, not proven and close to a frequent word: offered for deletion at the top
        val typos = typoMarks.of(levels.filter { (word, inDictionaries) ->
            howOftenGroup(inDictionaries.values.max()) < 2 && word !in own && newWords.count(word) < NewWords.USES_NEAR
        }.keys)
        levels.map { (word, inDictionaries) ->
            val detail = typos[word]?.let { context.getString(R.string.cadmus_maybe_typo, it) }
                ?: context.getString(howOften(inDictionaries.values.max()))
            var counted = 0
            WordRow(word, detail, word, {
                inDictionaries.keys.forEach { it.removeUnigramEntryDynamically(word); it.onFinishInput() }
                counted = newWords.deleted(word)
            }, {
                inDictionaries.forEach { (dictionary, level) -> learnAgain(dictionary, word, level) }
                newWords.set(word, counted)
            }) to if (word in typos) 3 else howOftenGroup(inDictionaries.values.max())
        }.sortedByDescending { it.second }.map { it.first }
    }
    WordsTab.BLOCKED -> usedLocales().flatMap { locale ->
        val blocked = BlockedWords.of(locale, context)
        blocked.all().map { word -> WordRow(word, locale.getLocaleDisplayNameForUserDictSettings(context), word,
            { blocked.remove(word) }, { blocked.add(word) }) }
    }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    WordsTab.SNIPPETS -> Snippets.read(context.prefs()).map { (shortcut, text) -> WordRow(shortcut, text, shortcut,
        { Snippets.write(context.prefs(), Snippets.read(context.prefs()) - shortcut) },
        { Snippets.write(context.prefs(), Snippets.read(context.prefs()) + (shortcut to text)) }) }
}

/** The dictionary keeps a level instead of a count: each time a word is typed it rises by one, up to 15. A known word starts at 2. */
private fun howOftenGroup(level: Int) = if (level >= 8) 2 else if (level >= 4) 1 else 0

private fun howOften(level: Int) =
    listOf(R.string.cadmus_typed_rarely, R.string.cadmus_typed_sometimes, R.string.cadmus_typed_often)[howOftenGroup(level)]

private fun learnAgain(dictionary: UserHistoryDictionary, word: String, level: Int) {
    val now = TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis()).toInt()
    repeat(maxOf(1, if (level > 1) level - 1 else 1)) {
        UserHistoryDictionary.addToDictionary(dictionary, NgramContext.EMPTY_PREV_WORDS_INFO, word, level > 1, now)
    }
    dictionary.onFinishInput()
}

@Composable
private fun Hint(text: String) = Text(text, Modifier.padding(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun SearchField(text: String, hint: String, onChange: (String) -> Unit) = TextField(
    value = text,
    onValueChange = onChange,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    placeholder = { Text(hint) },
    leadingIcon = { SearchIcon() },
    trailingIcon = if (text.isEmpty()) null else ({
        IconButton({ onChange("") }) { CloseIcon(R.string.cadmus_clear_search) }
    }),
    singleLine = true,
    shape = RoundedCornerShape(28.dp),
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    colors = TextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )
)

@Composable
private fun WordList(rows: List<WordRow>, onClick: ((WordRow) -> Unit)?, onDelete: (WordRow) -> Unit) {
    val space = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues()
    LazyColumn(contentPadding = space, modifier = Modifier.padding(horizontal = 16.dp)) {
        itemsIndexed(rows) { i, row ->
            val top = if (i == 0) 20.dp else 0.dp
            val bottom = if (i == rows.lastIndex) 20.dp else 0.dp
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.surface)
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(top, top, bottom, bottom)) {
                Row(
                    (if (onClick == null) Modifier else Modifier.clickable { onClick(row) })
                        .fillMaxWidth().heightIn(min = 60.dp).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(row.title, style = MaterialTheme.typography.bodyLarge)
                        Text(row.detail, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton({ onDelete(row) }) {
                        Icon(painterResource(R.drawable.ic_bin_rounded), stringResource(R.string.cadmus_delete_word, row.title))
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockWordDialog(onDismissRequest: () -> Unit) {
    val ctx = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    val locales = remember { usedLocales() }
    var word by rememberSaveable { mutableStateOf("") }
    var locale by remember { mutableStateOf(locales.first()) }
    ThreeButtonAlertDialog(
        onDismissRequest = onDismissRequest,
        onConfirmed = { BlockedWords.of(locale, ctx).add(word.trim()) },
        checkOk = { word.isNotBlank() },
        confirmButtonText = stringResource(R.string.cadmus_block),
        title = { Text(stringResource(R.string.cadmus_block_word)) },
        content = {
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(word, { word = it }, Modifier.fillMaxWidth().focusRequester(focusRequester), singleLine = true,
                    label = { Text(stringResource(R.string.cadmus_word)) })
                if (locales.size > 1) DropDownField(locales, locale, { locale = it }) {
                    Text(it.getLocaleDisplayNameForUserDictSettings(ctx))
                }
            }
        }
    )
}
