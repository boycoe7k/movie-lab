package com.movielab.app

import android.os.Bundle
import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.io.IOException
import java.io.File
import android.os.StatFs
import java.net.UnknownHostException
import java.net.ConnectException
import java.net.SocketTimeoutException

private var appDarkMode by mutableStateOf(true)
private val Bg: Color get() = if (appDarkMode) Color(0xFF101114) else Color(0xFFF5F6F8)
private val Panel: Color get() = if (appDarkMode) Color(0xFF202126) else Color(0xFFFFFFFF)
private val Accent = Color(0xFF25D69A)
private val Muted: Color get() = if (appDarkMode) Color(0xFF9B9DA5) else Color(0xFF68707B)
private val AppText: Color get() = if (appDarkMode) Color(0xFFF7F8FA) else Color(0xFF17191D)
private val categories = listOf(
    "All", "Movies", "TV", "Action", "Horror", "Anime", "Classic Anime",
    "Cartoons", "K-Drama", "C-Drama", "SA Drama", "Romance", "Comedy",
    "Thriller", "Sci-Fi", "Documentary", "Short Drama", "Black Shows",
    "Christmas Movies", "New Releases", "Trending"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MovieLabApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieLabApp() {
    val context = LocalContext.current
    val view = LocalView.current
    SideEffect {
        val activity = context as? Activity
        activity?.window?.let { window ->
            window.statusBarColor = Bg.toArgb()
            window.navigationBarColor = Bg.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !appDarkMode
            controller.isAppearanceLightNavigationBars = !appDarkMode
        }
    }
    val prefs = remember { context.getSharedPreferences("movie_lab", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()
    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "system") ?: "system") }
    LaunchedEffect(themeMode, systemDark) {
        appDarkMode = when (themeMode) {
            "dark" -> true
            "light" -> false
            else -> systemDark
        }
    }
    var query by remember { mutableStateOf("") }
    var movies by remember { mutableStateOf<List<Movie>>(emptyList()) }
    var watchlist by remember { mutableStateOf<List<Movie>>(runCatching {
        val arr = JSONArray(prefs.getString("watchlist", "[]"))
        (0 until arr.length()).map { i -> arr.getJSONObject(i).let { o -> Movie(
            id = o.optString("id"), title = o.optString("title"), poster = o.optString("poster"),
            year = o.optString("year"), rating = o.optString("rating"), detailPath = o.optString("detailPath"),
            type = o.optString("type", "Movie"), genres = o.optString("genres")
        ) } }
    }.getOrDefault(emptyList())) }
    var loading by remember { mutableStateOf(true) }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var showingCachedCatalogue by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Movie?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeCategory by remember { mutableStateOf("All") }

    fun persistWatchlist(items: List<Movie>) {
        watchlist = items
        val arr = JSONArray()
        items.forEach { m -> arr.put(org.json.JSONObject().apply {
            put("id", m.id); put("title", m.title); put("poster", m.poster); put("year", m.year)
            put("rating", m.rating); put("detailPath", m.detailPath); put("type", m.type); put("genres", m.genres)
        }) }
        prefs.edit().putString("watchlist", arr.toString()).apply()
    }
    fun toggleSaved(movie: Movie) {
        val next = if (watchlist.any { it.id == movie.id }) watchlist.filterNot { it.id == movie.id } else watchlist + movie
        persistWatchlist(next)
    }
    fun loadHome() {
        selectedTab = 0; searching = false; query = ""; activeCategory = "All"; error = ""
        val cached = readMovieCache(prefs, "home_catalogue")
        if (cached.isNotEmpty()) {
            movies = cached
            loading = false
            showingCachedCatalogue = true
        } else {
            loading = true
            showingCachedCatalogue = false
        }
        scope.launch {
            try {
                val fresh = MovieApi.home()
                if (fresh.isNotEmpty()) {
                    movies = fresh
                    writeMovieCache(prefs, "home_catalogue", fresh)
                    showingCachedCatalogue = false
                    error = ""
                } else if (movies.isEmpty()) {
                    error = "No titles returned."
                }
            } catch (e: Exception) {
                if (movies.isNotEmpty()) {
                    showingCachedCatalogue = true
                    error = ""
                } else {
                    error = friendlyNetworkError(e)
                }
            } finally {
                loading = false
            }
        }
    }
    fun runSearch() {
        if (query.isBlank()) { loadHome(); return }
        selectedTab = 0; searching = true; loading = true; error = ""
        val cacheKey = "search_" + query.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")
        val cached = readMovieCache(prefs, cacheKey)
        movies = cached
        showingCachedCatalogue = cached.isNotEmpty()
        if (cached.isNotEmpty()) loading = false
        scope.launch {
            try {
                val fresh = MovieApi.search(query)
                if (fresh.isNotEmpty()) {
                    movies = fresh
                    writeMovieCache(prefs, cacheKey, fresh)
                    showingCachedCatalogue = false
                    error = ""
                } else if (movies.isEmpty()) error = "No results found for ‘$query’."
            } catch (e: Exception) {
                if (movies.isNotEmpty()) { showingCachedCatalogue = true; error = "" }
                else error = friendlyNetworkError(e)
            } finally { loading = false }
        }
    }
    LaunchedEffect(Unit) { loadHome() }

    MaterialTheme(colorScheme = if (appDarkMode) darkColorScheme(
        background = Bg, surface = Panel, primary = Accent, onBackground = AppText, onSurface = AppText
    ) else lightColorScheme(
        background = Bg, surface = Panel, primary = Color(0xFF07885F), onBackground = AppText, onSurface = AppText
    )) {
        Box(Modifier.fillMaxSize().background(Bg)) {
            Column(
                Modifier.fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = 102.dp)
            ) {
                // The search/header belongs to Home only; other tabs get their own page layouts.
                if (selectedTab == 0) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 7.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(R.drawable.movie_lab_mark),
                            contentDescription = "Movie Lab",
                            modifier = Modifier.size(42.dp),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(Modifier.width(10.dp))
                        Row(
                            Modifier.weight(1f).height(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Panel)
                                .padding(start = 12.dp, end = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Search, null, tint = Accent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                textStyle = TextStyle(color = AppText, fontSize = 13.sp),
                                decorationBox = { inner ->
                                    Box {
                                        if (query.isEmpty()) Text("Find movies, anime & series...", color = Muted, fontSize = 12.sp)
                                        inner()
                                    }
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { runSearch() })
                            )
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = ""; if (searching) loadHome() }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Close, "Clear search", tint = Muted, modifier = Modifier.size(17.dp))
                                }
                            }
                            IconButton(
                                onClick = { if (query.isNotBlank()) runSearch() else activeCategory = "All" },
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Accent)
                            ) {
                                Icon(Icons.Rounded.Tune, "Search", tint = Color(0xFF063B2B), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (!searching) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("● LIVE", "Trending", "Movies", "TV").forEachIndexed { i, label ->
                                Text(
                                    label,
                                    color = if (i == 1) AppText else if (i == 0) Accent else Muted,
                                    fontSize = 14.sp,
                                    fontWeight = if (i == 1) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(end = 23.dp).clickable {
                                        activeCategory = when (i) { 2 -> "Movies"; 3 -> "TV"; else -> "All" }
                                    }
                                )
                            }
                        }
                    }
                }

                // Each destination owns its content. Home loading/errors cannot cover other tabs.
                when (selectedTab) {
                    0 -> when {
                        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Accent)
                        }
                        error.isNotEmpty() -> OfflineState(
                            title = if (error == "Network Not Available") "Network Not Available" else error,
                            message = if (error == "Network Not Available") "Check your internet connection and try again." else "Please try again in a moment.",
                            onRetry = { if (searching) runSearch() else loadHome() }
                        )
                        searching -> Column {
                            SearchResults(movies, onSelect = { selected = it }, watchlist = watchlist, onSave = { toggleSaved(it) })
                        }
                        else -> Column {
                            HomeFeed(movies, activeCategory, onCategory = { activeCategory = it }, onSelect = { selected = it }, watchlist = watchlist, onSave = { toggleSaved(it) })
                        }
                    }
                    1 -> WatchlistScreen(watchlist, onSelect = { selected = it }, onRemove = { toggleSaved(it) })
                    2 -> ShortsScreen()
                    3 -> DownloadsScreen()
                    else -> SettingsScreen(themeMode = themeMode, onThemeChange = { mode ->
                        themeMode = mode
                        prefs.edit().putString("theme_mode", mode).apply()
                        appDarkMode = when (mode) { "dark" -> true; "light" -> false; else -> systemDark }
                    })
                }
            }
            FloatingBottomNav(
                selectedTab,
                onSelect = { tab ->
                    selectedTab = tab
                    if (tab == 0 && searching) loadHome()
                },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 7.dp)
            )
        }
        selected?.let { movie ->
            MovieDetailsScreen(
                movie = movie,
                recommendations = movies.filterNot { it.id == movie.id }.take(12),
                saved = watchlist.any { it.id == movie.id },
                onBack = { selected = null },
                onSave = { toggleSaved(movie) },
                onSelect = { selected = it }
            )
        }
    }
}

@Composable
private fun FloatingBottomNav(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    // Compact floating capsule: retain Movie Lab's five tabs and theme-aware colours.
    Row(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            .shadow(14.dp, RoundedCornerShape(40.dp), clip = false)
            .clip(RoundedCornerShape(40.dp))
            .background(Panel)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val entries = listOf(
            Triple("Home", Icons.Rounded.Home, 0),
            Triple("Watchlist", Icons.Rounded.Bookmark, 1),
            Triple("Shorts", Icons.Rounded.PlayArrow, 2),
            Triple("Downloads", Icons.Rounded.Download, 3),
            Triple("Me", Icons.Rounded.Person, 4)
        )
        entries.forEach { (label, icon, index) ->
            val active = selected == index
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(28.dp))
                    .clickable { onSelect(index) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = if (active) {
                        if (appDarkMode) Accent else Color(0xFF087A61)
                    } else Muted,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    label,
                    color = Muted,
                    fontSize = 9.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HomeFeed(
    movies: List<Movie>,
    category: String,
    onCategory: (String) -> Unit,
    onSelect: (Movie) -> Unit,
    watchlist: List<Movie>,
    onSave: (Movie) -> Unit
) {
    val filtered = when (category) {
        "Movies" -> movies.filter { it.type.equals("Movie", true) }
        "TV" -> movies.filter { it.type.contains("series", true) || it.type.contains("tv", true) }
        "All", "Trending" -> movies
        "New Releases" -> movies.sortedByDescending { it.year }.take(18)
        else -> movies.filter { movie ->
            val text = "${movie.title} ${movie.genres} ${movie.type}".lowercase()
            when (category) {
                "Anime", "Classic Anime", "Seasonal Anime" -> text.contains("anime") || text.contains("animation")
                "Cartoons", "Global Hits" -> text.contains("cartoon") || text.contains("animation") || text.contains("family")
                "K-Drama" -> text.contains("korean") || text.contains("k-drama") || text.contains("korea")
                "C-Drama" -> text.contains("chinese") || text.contains("c-drama") || text.contains("china")
                "SA Drama" -> text.contains("south african") || text.contains("sa drama") || text.contains("african")
                "Black Shows" -> text.contains("black") || text.contains("african american")
                "Christmas Movies" -> text.contains("christmas") || text.contains("holiday")
                "Short Drama" -> text.contains("short drama") || text.contains("mini drama")
                else -> text.contains(category.lowercase())
            }
        }
    }
    val series = filtered.filter { it.type.contains("series", true) || it.type.contains("tv", true) }
    val films = filtered.filterNot { it in series }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        if (category == "All") {
            item { movies.firstOrNull()?.let { HeroBanner(it, onSelect) } }
        }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 15.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { item ->
                    val active = item == category
                    Text(
                        item,
                        color = if (active) Color(0xFF062E22) else AppText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(CircleShape)
                            .background(if (active) Accent else Panel)
                            .clickable { onCategory(item) }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }

        if (category == "All") {
            item { MovieSection("Trending Now", movies.take(14), onSelect, watchlist, onSave, landscape = true) }
            item { MovieSection("Popular Series", series.take(18), onSelect, watchlist, onSave) }
            item { MovieSection("Popular Movies", films.take(18), onSelect, watchlist, onSave) }

            val shelves = listOf(
                "Christmas Movies" to listOf("christmas", "holiday"),
                "SA Drama" to listOf("south african", "sa drama", "african"),
                "K-Drama" to listOf("korean", "k-drama", "korea"),
                "C-Drama" to listOf("chinese", "c-drama", "china"),
                "Action Movies" to listOf("action"),
                "New Releases 2026" to listOf("2026"),
                "Horror Movies" to listOf("horror"),
                "Romance" to listOf("romance"),
                "Classic Anime" to listOf("anime", "animation"),
                "Global Hits" to listOf("family", "animation", "adventure"),
                "Trending Short Drama" to listOf("short drama", "mini drama"),
                "Must-watch Black Shows" to listOf("black", "african american"),
                "Cartoons" to listOf("cartoon", "animation")
            )
            shelves.forEach { (title, tokens) ->
                val shelfItems = movies.filter { movie ->
                    val text = "${movie.title} ${movie.genres} ${movie.type}".lowercase()
                    tokens.any { text.contains(it) }
                }.distinctBy { it.id }.take(18)
                if (shelfItems.isNotEmpty()) {
                    item { MovieSection(title, shelfItems, onSelect, watchlist, onSave) }
                }
            }
        } else {
            if (series.isNotEmpty()) item { MovieSection(if (category == "All") "Popular Series" else category, series.take(24), onSelect, watchlist, onSave) }
            if (films.isNotEmpty()) item { MovieSection(if (series.isEmpty()) category else "More $category", films.take(24), onSelect, watchlist, onSave) }
            if (filtered.isEmpty()) item {
                Box(Modifier.fillMaxWidth().padding(35.dp), contentAlignment = Alignment.Center) {
                    Text("No $category titles in the current catalogue yet.", color = Muted)
                }
            }
        }
    }
}

@Composable
private fun HeroBanner(movie: Movie, onSelect: (Movie) -> Unit) {
    Box(Modifier.fillMaxWidth().height(320.dp).clickable { onSelect(movie) }) {
        if (movie.poster.isNotBlank()) AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF164B3B), Panel))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, 0.4f to Color(0x22000000), 1f to Bg)))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 19.dp, vertical = 17.dp)) {
            Text("FEATURED", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text(movie.title, color = AppText, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOf(movie.year, movie.type, movie.rating.takeIf { it.isNotBlank() }?.let { "★ $it" }).filterNotNull().filter { it.isNotBlank() }.joinToString("  •  "), color = Color(0xFFE0E0E0), fontSize = 12.sp)
        }
    }
}

@Composable
private fun MovieSection(title: String, items: List<Movie>, onSelect: (Movie) -> Unit, watchlist: List<Movie>, onSave: (Movie) -> Unit, landscape: Boolean = false) {
    if (items.isEmpty()) return
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 17.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = AppText, fontSize = 18.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.weight(1f)); Text("All  ›", color = Muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(9.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 17.dp), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            items(items) { movie -> if (landscape) LandscapeCard(movie, onSelect) else PosterCard(movie, onSelect, watchlist.any { it.id == movie.id }, onSave) }
        }
    }
}

@Composable
private fun PosterCard(movie: Movie, onSelect: (Movie) -> Unit, saved: Boolean, onSave: (Movie) -> Unit, cardWidth: androidx.compose.ui.unit.Dp? = 138.dp) {
    val cardModifier = if (cardWidth == null) Modifier.fillMaxWidth() else Modifier.width(cardWidth)
    Column(cardModifier.clip(RoundedCornerShape(9.dp)).background(Panel).clickable { onSelect(movie) }) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.68f).background(Color(0xFF282A30)), contentAlignment = Alignment.Center) {
            if (movie.poster.isNotBlank()) AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(movie.title.take(1).uppercase(), color = Accent, fontSize = 35.sp, fontWeight = FontWeight.Bold)
            Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null, tint = if (saved) Accent else AppText,
                modifier = Modifier.align(Alignment.TopEnd).padding(7.dp).size(19.dp).clickable { onSave(movie) })
        }
        Text(movie.title, color = AppText, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp))
    }
}

@Composable
private fun LandscapeCard(movie: Movie, onSelect: (Movie) -> Unit) {
    Box(Modifier.width(230.dp).height(132.dp).clip(RoundedCornerShape(9.dp)).background(Panel).clickable { onSelect(movie) }) {
        if (movie.poster.isNotBlank()) AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000)))))
        Text(movie.title, color = AppText, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart).padding(9.dp))
        Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(27.dp).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, tint = Color(0xFF073B2C)) }
    }
}

@Composable
private fun SearchResults(movies: List<Movie>, onSelect: (Movie) -> Unit, watchlist: List<Movie>, onSave: (Movie) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text("SEARCH RESULTS  •  ${movies.size}", color = AppText, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 17.dp, vertical = 12.dp))
        LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(movies) { movie -> PosterCard(movie, onSelect, watchlist.any { it.id == movie.id }, onSave, cardWidth = null) }
        }
    }
}

@Composable
private fun WatchlistScreen(items: List<Movie>, onSelect: (Movie) -> Unit, onRemove: (Movie) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text("My Files", color = AppText, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp))
        if (items.isEmpty()) Box(Modifier.fillMaxSize().padding(30.dp), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.BookmarkBorder, null, tint = Accent, modifier = Modifier.size(48.dp)); Spacer(Modifier.height(12.dp)); Text("Your saved titles will appear here", color = AppText, fontWeight = FontWeight.Bold); Text("Add movies and series to your list using the bookmark icon.", color = Muted, fontSize = 12.sp)
        } } else LazyVerticalGrid(columns = GridCells.Fixed(3), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(items) { movie -> Column(Modifier.clickable { onSelect(movie) }) {
                Box(Modifier.fillMaxWidth().aspectRatio(0.68f).clip(RoundedCornerShape(8.dp)).background(Panel)) {
                    if (movie.poster.isNotBlank()) AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Icon(Icons.Rounded.Bookmark, null, tint = Accent, modifier = Modifier.align(Alignment.TopEnd).padding(7.dp).size(19.dp).clickable { onRemove(movie) })
                }
                Text(movie.title, color = AppText, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            } }
        }
    }
}

@Composable
private fun ShortsScreen() {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp)) {
        Text("Shorts", color = AppText, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Text("Quick picks and short-form discoveries.", color = Muted, fontSize = 13.sp)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Accent, modifier = Modifier.size(54.dp))
                Spacer(Modifier.height(10.dp))
                Text("Shorts are coming soon", color = AppText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("There aren't any short videos to show yet.", color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun DownloadsScreen() {
    val context = LocalContext.current
    var selectedSection by remember { mutableStateOf("MovieBox") }
    var refreshKey by remember { mutableIntStateOf(0) }
    val appFiles = remember(refreshKey) {
        val roots = listOfNotNull(
            context.getExternalFilesDir("Movies"),
            context.getExternalFilesDir("downloads"),
            context.getExternalFilesDir(null)?.resolve("Movies")
        )
        roots.flatMap { dir -> dir.listFiles()?.filter { it.isFile } ?: emptyList() }
            .distinctBy { it.absolutePath }
            .sortedByDescending { it.lastModified() }
    }
    val storage = remember(refreshKey) {
        runCatching {
            val path = context.getExternalFilesDir(null)?.absolutePath ?: context.filesDir.absolutePath
            val stat = StatFs(path)
            val free = stat.availableBytes
            val total = stat.totalBytes
            Pair(free, total)
        }.getOrDefault(Pair(0L, 0L))
    }
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1.0) String.format(java.util.Locale.US, "%.1f GB", gb)
        else String.format(java.util.Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0))
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 19.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Downloads", color = AppText, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            Surface(
                color = Panel, shape = RoundedCornerShape(24.dp),
                modifier = Modifier.clickable { refreshKey++ }
            ) {
                Row(Modifier.padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Download, null, tint = Accent, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Transfer", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        HorizontalDivider(color = Muted.copy(alpha = 0.18f))
        Row(
            Modifier.fillMaxWidth().padding(start = 19.dp, end = 19.dp, top = 18.dp, bottom = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Downloaded", color = AppText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${formatBytes(storage.first)} available", color = Muted, fontSize = 12.sp)
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            listOf("MovieBox", "Local files ${appFiles.size}", "Received").forEach { label ->
                val key = when {
                    label.startsWith("Local files") -> "Local files"
                    else -> label
                }
                val active = selectedSection == key
                Text(
                    label,
                    color = if (active) Color(0xFF17191D) else AppText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape)
                        .background(if (active) Color.White else Panel)
                        .clickable { selectedSection = key }
                        .padding(horizontal = 15.dp, vertical = 9.dp)
                )
            }
        }

        when (selectedSection) {
            "Local files" -> {
                if (appFiles.isEmpty()) {
                    DownloadsEmptyState(
                        title = "No local files yet",
                        message = "Videos saved inside Movie Lab will appear here.",
                        button = "Refresh",
                        onAction = { refreshKey++ }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 17.dp, vertical = 15.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(appFiles) { file ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                                    .background(Panel).padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(Bg), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = Accent, modifier = Modifier.size(23.dp))
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(file.name, color = AppText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(formatBytes(file.length()), color = Muted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
            "Received" -> DownloadsEmptyState(
                title = "Nothing received yet",
                message = "Files shared with Movie Lab will appear here.",
                button = "Refresh",
                onAction = { refreshKey++ }
            )
            else -> DownloadsEmptyState(
                title = "Your downloads will show up here",
                message = "Movie Lab downloads will be listed here when available.",
                button = "Find more free sources",
                onAction = { selectedSection = "Local files" }
            )
        }
    }
}

@Composable
private fun DownloadsEmptyState(
    title: String,
    message: String,
    button: String,
    onAction: () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(horizontal = 28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(112.dp).clip(RoundedCornerShape(28.dp))
                    .background(Brush.radialGradient(listOf(Color(0xFF343944), Bg))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Download, null, tint = Color(0xFF6E7583), modifier = Modifier.size(52.dp))
            }
            Spacer(Modifier.height(28.dp))
            Text(title, color = Muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            TextButton(onClick = onAction, colors = ButtonDefaults.textButtonColors(containerColor = Panel, contentColor = AppText)) {
                Text(button, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(7.dp))
            Text(message, color = Muted, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
private fun OfflineState(title: String, message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.WifiOff, contentDescription = "Offline", tint = Muted, modifier = Modifier.size(58.dp))
            Spacer(Modifier.height(16.dp))
            Text(title, color = AppText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(7.dp))
            Text(message, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(18.dp))
            Button(onClick = onRetry, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF063B2B))) {
                Text("Try again", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun writeMovieCache(
    prefs: android.content.SharedPreferences,
    key: String,
    movies: List<Movie>
) {
    val array = JSONArray()
    movies.forEach { movie ->
        array.put(org.json.JSONObject().apply {
            put("id", movie.id)
            put("title", movie.title)
            put("poster", movie.poster)
            put("year", movie.year)
            put("rating", movie.rating)
            put("detailPath", movie.detailPath)
            put("type", movie.type)
            put("genres", movie.genres)
        })
    }
    prefs.edit().putString(key, array.toString()).apply()
}

private fun readMovieCache(
    prefs: android.content.SharedPreferences,
    key: String
): List<Movie> = runCatching {
    val array = JSONArray(prefs.getString(key, "[]") ?: "[]")
    (0 until array.length()).mapNotNull { index ->
        val item = array.optJSONObject(index) ?: return@mapNotNull null
        Movie(
            id = item.optString("id"),
            title = item.optString("title"),
            poster = item.optString("poster"),
            year = item.optString("year"),
            rating = item.optString("rating"),
            detailPath = item.optString("detailPath"),
            type = item.optString("type", "Movie"),
            genres = item.optString("genres")
        )
    }.filter { it.id.isNotBlank() && it.title.isNotBlank() }
}.getOrDefault(emptyList())


private fun friendlyNetworkError(error: Throwable): String {
    var cause: Throwable? = error
    while (cause != null) {
        if (cause is UnknownHostException || cause is ConnectException || cause is SocketTimeoutException || cause is IOException) {
            return "Network Not Available"
        }
        cause = cause.cause
    }
    return "Something Went Wrong"
}

@Composable
private fun SettingsScreen(themeMode: String, onThemeChange: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("My Movie Lab", color = AppText, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
        Text("Make the app feel right for you.", color = Muted, fontSize = 14.sp)
        Surface(
            color = Panel,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("APPEARANCE", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(7.dp))
                Text("Theme", color = AppText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Choose how Movie Lab looks.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (appDarkMode) Color(0xFF14161A) else Color(0xFFE9EBEF))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (value, label) ->
                        val selected = themeMode == value
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                                .background(if (selected) Accent else Color.Transparent)
                                .clickable { onThemeChange(value) }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                color = if (selected) Color(0xFF063B2B) else AppText,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
        Text("Movie Lab • Version 1.5.0", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun EmptyTab(title: String, message: String) {
    Box(Modifier.fillMaxSize().padding(30.dp), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = AppText, fontSize = 23.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(8.dp)); Text(message, color = Muted)
    } }
}


@Composable
private fun MovieDetailsScreen(
    movie: Movie,
    recommendations: List<Movie>,
    saved: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onSelect: (Movie) -> Unit
) {
    val context = LocalContext.current
    var details by remember(movie.id, movie.detailPath) { mutableStateOf<MovieDetails?>(null) }
    var loadingDetails by remember(movie.id, movie.detailPath) { mutableStateOf(true) }
    var detailError by remember(movie.id, movie.detailPath) { mutableStateOf(false) }
    var selectedDub by remember(movie.id) { mutableStateOf("Original Audio") }
    var selectedSeason by remember(movie.id) { mutableIntStateOf(1) }

    LaunchedEffect(movie.id, movie.detailPath) {
        loadingDetails = true
        detailError = false
        try {
            details = MovieApi.details(movie)
            selectedSeason = details?.seasons?.firstOrNull()?.number ?: 1
        } catch (_: Exception) {
            detailError = true
        } finally {
            loadingDetails = false
        }
    }

    val info = details
    val title = info?.title?.ifBlank { movie.title } ?: movie.title
    val seasons = info?.seasons.orEmpty()
    val activeSeason = seasons.firstOrNull { it.number == selectedSeason }
    val episodeCount = activeSeason?.episodeCount ?: 0

    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Bg)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                item {
                    Box(Modifier.fillMaxWidth().height(365.dp)) {
                        val heroImage = info?.backdrop?.ifBlank { movie.poster } ?: movie.poster
                        if (heroImage.isNotBlank()) {
                            AsyncImage(
                                model = heroImage,
                                contentDescription = title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF173E35), Panel))))
                        }
                        Box(Modifier.fillMaxSize().background(
                            Brush.verticalGradient(0f to Color(0x44000000), 0.38f to Color(0x33000000), 1f to Bg)
                        ))
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding()
                                .padding(start = 12.dp, top = 6.dp).size(42.dp)
                                .clip(CircleShape).background(Color(0xAA111318))
                        ) { Icon(Icons.Rounded.ArrowBack, "Back", tint = Color.White) }

                        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 20.dp, vertical = 17.dp)) {
                            Text(
                                if (movie.type.contains("series", true) || movie.type.contains("tv", true)) "SERIES" else "MOVIE",
                                color = Accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp
                            )
                            Text(title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
                                lineHeight = 33.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                                (info?.rating ?: movie.rating).takeIf { it.isNotBlank() }?.let { DetailTag("★ $it") }
                                (info?.year ?: movie.year).takeIf { it.isNotBlank() }?.let { DetailTag(it) }
                                DetailTag(movie.type)
                                (info?.genres ?: movie.genres).split(",", "/", "|").firstOrNull { it.isNotBlank() }?.let { DetailTag(it.trim()) }
                            }
                            if (loadingDetails) {
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(Modifier.fillMaxWidth(0.45f), color = Accent)
                            }
                        }
                    }
                }

                item {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 15.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = onSave,
                                modifier = Modifier.weight(1f).height(46.dp),
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF052D22))
                            ) {
                                Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (saved) "Added to list" else "Add to list", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(android.content.Intent.EXTRA_TEXT, "https://movie-lab.zone.id/movie/${movie.id}")
                                    }
                                    context.startActivity(android.content.Intent.createChooser(send, "Share title"))
                                },
                                modifier = Modifier.height(46.dp), shape = RoundedCornerShape(24.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Muted.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText)
                            ) {
                                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp)); Text("Share", fontSize = 12.sp)
                            }
                            if (info?.trailerUrl?.startsWith("http") == true) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(info.trailerUrl)))
                                        }
                                    },
                                    modifier = Modifier.height(46.dp), shape = RoundedCornerShape(24.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Muted.copy(alpha = 0.45f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText)
                                ) { Text("Trailer", fontSize = 12.sp) }
                            }
                        }

                        Spacer(Modifier.height(23.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Language, null, tint = Accent, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("AUDIO / DUB VERSIONS", color = AppText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        if (info?.dubs?.isNotEmpty() == true) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                items(info.dubs) { dub ->
                                    val active = selectedDub == dub
                                    Text(
                                        dub, color = if (active) Color(0xFF062D22) else AppText,
                                        fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clip(RoundedCornerShape(18.dp))
                                            .background(if (active) Accent else Panel)
                                            .clickable { selectedDub = dub }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        } else {
                            Text("Audio options aren't listed for this title.", color = Muted, fontSize = 12.sp)
                        }

                        Spacer(Modifier.height(23.dp))
                        Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Info, null, tint = Accent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("SYNOPSIS", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(11.dp))
                                Text(
                                    when {
                                        !info?.description.isNullOrBlank() -> info!!.description
                                        loadingDetails -> "Loading synopsis…"
                                        detailError -> "Movie details are temporarily unavailable. Check your connection and try again."
                                        else -> "No synopsis is available for this title."
                                    },
                                    color = AppText, fontSize = 13.sp, lineHeight = 20.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(22.dp))
                        Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Groups, null, tint = Accent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("CAST", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(12.dp))
                                if (info?.cast?.isNotEmpty() == true) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                                        items(info.cast) { person ->
                                            Column(Modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Box(Modifier.size(62.dp).clip(CircleShape).background(Bg), contentAlignment = Alignment.Center) {
                                                    if (person.avatar.isNotBlank()) {
                                                        AsyncImage(person.avatar, contentDescription = person.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                                    } else {
                                                        Icon(Icons.Rounded.Person, null, tint = Muted, modifier = Modifier.size(30.dp))
                                                    }
                                                }
                                                Spacer(Modifier.height(6.dp))
                                                Text(person.name, color = AppText, fontSize = 10.sp, maxLines = 2,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                                if (person.role.isNotBlank()) Text(person.role, color = Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                } else {
                                    Text(if (loadingDetails) "Loading cast…" else "Cast information isn't available.", color = Muted, fontSize = 12.sp)
                                }
                            }
                        }

                        if (seasons.isNotEmpty()) {
                            Spacer(Modifier.height(24.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.VideoLibrary, null, tint = Accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("EPISODES", color = AppText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(12.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(seasons) { season ->
                                    val active = selectedSeason == season.number
                                    Text(
                                        "Season ${season.number}",
                                        color = if (active) Color(0xFF052D22) else AppText,
                                        fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clip(RoundedCornerShape(18.dp))
                                            .background(if (active) Accent else Panel)
                                            .clickable { selectedSeason = season.number }
                                            .padding(horizontal = 15.dp, vertical = 9.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            if (episodeCount > 0) {
                                val episodeNumbers = (1..episodeCount.coerceAtMost(100)).toList()
                                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 1200.dp),
                                    userScrollEnabled = false,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(episodeNumbers) { episode ->
                                        Surface(color = Panel, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth()) {
                                            Column(Modifier.padding(13.dp)) {
                                                Text("EPISODE", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                                                Spacer(Modifier.height(4.dp))
                                                Text(episode.toString().padStart(2, '0'), color = AppText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text("Episode list isn't available yet.", color = Muted, fontSize = 12.sp)
                            }
                        } else if (movie.type.contains("series", true) || movie.type.contains("tv", true)) {
                            Spacer(Modifier.height(22.dp))
                            Text(if (loadingDetails) "Loading episodes…" else "Season and episode information isn't available.", color = Muted, fontSize = 12.sp)
                        }

                        Spacer(Modifier.height(24.dp))
                        Text("MORE LIKE THIS", color = AppText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                    }
                }

                if (recommendations.isNotEmpty()) {
                    item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                            items(recommendations) { item ->
                                Column(Modifier.width(112.dp).clip(RoundedCornerShape(12.dp)).background(Panel).clickable { onSelect(item) }) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(0.70f).background(Panel)) {
                                        if (item.poster.isNotBlank()) AsyncImage(model = item.poster, contentDescription = item.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    }
                                    Text(item.title, color = AppText, fontSize = 11.sp, maxLines = 2, minLines = 2,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(8.dp))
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
private fun DetailInfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(label, color = Muted, fontSize = 12.sp, modifier = Modifier.width(74.dp))
        Text(value, color = AppText, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DetailTag(label: String) {
    Surface(color = Color(0xB5222429), shape = RoundedCornerShape(8.dp)) {
        Text(label, color = Color(0xFFE6E7EA), fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
    }
}
