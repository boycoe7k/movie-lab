package com.movielab.app

import android.os.Bundle
import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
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
import java.net.UnknownHostException
import java.net.ConnectException
import java.net.SocketTimeoutException

private var appDarkMode by mutableStateOf(true)
private val Bg: Color get() = if (appDarkMode) Color(0xFF101114) else Color(0xFFF5F6F8)
private val Panel: Color get() = if (appDarkMode) Color(0xFF202126) else Color(0xFFFFFFFF)
private val Accent = Color(0xFF25D69A)
private val Muted: Color get() = if (appDarkMode) Color(0xFF9B9DA5) else Color(0xFF68707B)
private val AppText: Color get() = if (appDarkMode) Color(0xFFF7F8FA) else Color(0xFF17191D)
private val categories = listOf("All", "Action", "Horror", "Anime", "Cartoons", "K-Drama", "Comedy", "Romance", "Thriller", "Sci-Fi")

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
                        Box(
                            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(Accent, Color(0xFF087A61))), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) { Text("M", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black) }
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
                            if (showingCachedCatalogue) OfflineCacheNotice()
                            SearchResults(movies, onSelect = { selected = it }, watchlist = watchlist, onSave = { toggleSaved(it) })
                        }
                        else -> Column {
                            if (showingCachedCatalogue) OfflineCacheNotice()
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
                    .clickable { onSelect(index) }
                    .background(
                        if (active) {
                            if (appDarkMode) Color(0xFF174D3E) else Color(0xFFD8F5EA)
                        } else Color.Transparent
                    ),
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
                    color = if (active) AppText else Muted,
                    fontSize = 9.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HomeFeed(movies: List<Movie>, category: String, onCategory: (String) -> Unit, onSelect: (Movie) -> Unit, watchlist: List<Movie>, onSave: (Movie) -> Unit) {
    val filtered = when (category) {
        "Movies" -> movies.filter { it.type.equals("Movie", true) }
        "TV" -> movies.filter { it.type.contains("series", true) || it.type.contains("tv", true) }
        "All" -> movies
        else -> movies.filter { it.genres.contains(category, true) || (category == "Anime" && it.title.contains("anime", true)) || (category == "K-Drama" && (it.genres.contains("Korean", true) || it.genres.contains("K-Drama", true))) }
    }
    val series = filtered.filter { it.type.contains("series", true) || it.type.contains("tv", true) }
    val films = filtered.filterNot { it in series }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
        if (category == "All") item { movies.firstOrNull()?.let { HeroBanner(it, onSelect) } }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 15.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { item ->
                    val active = item == category
                    Text(item, color = if (active) Color(0xFF062E22) else Color(0xFFE5E5E7), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(CircleShape).background(if (active) Accent else Panel).clickable { onCategory(item) }.padding(horizontal = 14.dp, vertical = 9.dp))
                }
            }
        }
        if (category == "All") item { MovieSection("Trending Now", movies.take(12), onSelect, watchlist, onSave, landscape = true) }
        if (series.isNotEmpty()) item { MovieSection(if (category == "All") "Popular Series" else category, series.take(18), onSelect, watchlist, onSave) }
        if (films.isNotEmpty()) item { MovieSection(if (category == "All") "Popular Movies" else if (series.isEmpty()) category else "More ${category}", films.take(18), onSelect, watchlist, onSave) }
        if (filtered.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(35.dp), contentAlignment = Alignment.Center) { Text("No ${category} titles in the current catalogue yet.", color = Muted) } }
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
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp)) {
        Text("Downloads", color = AppText, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Text("Your downloaded files will be kept here.", color = Muted, fontSize = 13.sp)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Download, null, tint = Accent, modifier = Modifier.size(52.dp))
                Spacer(Modifier.height(10.dp))
                Text("No downloads yet", color = AppText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Files you download in Movie Lab will appear here.", color = Muted, fontSize = 12.sp)
            }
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

@Composable
private fun OfflineCacheNotice() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Panel)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.CloudOff, contentDescription = "Offline cached content", tint = Accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("Offline mode • Showing saved movies and posters", color = Muted, fontSize = 11.sp)
    }
}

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
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Bg)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 34.dp)
            ) {
                item {
                    Box(Modifier.fillMaxWidth().height(390.dp)) {
                        if (movie.poster.isNotBlank()) {
                            AsyncImage(
                                model = movie.poster,
                                contentDescription = movie.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF153F35), Panel))))
                        }
                        Box(Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                0f to Color(0x66000000),
                                0.45f to Color(0x22000000),
                                1f to Bg
                            )
                        ))
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 18.dp)
                                .size(42.dp).clip(CircleShape).background(Color(0x99000000))
                        ) { Icon(Icons.Rounded.ArrowBack, "Back", tint = AppText) }
                        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 22.dp, vertical = 20.dp)) {
                            Text("MOVIE LAB • TITLE DETAILS", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                            Spacer(Modifier.height(7.dp))
                            Text(movie.title, color = AppText, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 35.sp)
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DetailTag(movie.type.uppercase())
                                if (movie.year.isNotBlank()) DetailTag(movie.year)
                                if (movie.rating.isNotBlank()) DetailTag("★ ${movie.rating}")
                            }
                        }
                    }
                }
                item {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onSave,
                                modifier = Modifier.weight(1f).height(50.dp),
                                shape = RoundedCornerShape(15.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (saved) Color(0xFF30343A) else Accent, contentColor = if (saved) AppText else Color(0xFF062E22))
                            ) {
                                Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null)
                                Spacer(Modifier.width(7.dp))
                                Text(if (saved) "In Watchlist" else "Add to Watchlist", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onBack,
                                modifier = Modifier.height(50.dp),
                                shape = RoundedCornerShape(15.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF45474E)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText)
                            ) { Text("Close") }
                        }
                        Spacer(Modifier.height(24.dp))
                        Text("OVERVIEW", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (movie.genres.isNotBlank()) "Explore ${movie.title}, listed as ${movie.type.lowercase()} in ${movie.genres}. More synopsis and cast information will appear when the full title-details endpoint is connected."
                            else "More synopsis, cast and production information will appear here when the full title-details endpoint is connected.",
                            color = Color(0xFFD0D1D5), fontSize = 14.sp, lineHeight = 21.sp
                        )
                        Spacer(Modifier.height(20.dp))
                        if (movie.genres.isNotBlank()) {
                            Text("GENRES", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Spacer(Modifier.height(9.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                movie.genres.split(",", "/", "|").map { it.trim() }.filter { it.isNotBlank() }.take(4).forEach { DetailTag(it) }
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                        if (movie.type.contains("series", true) || movie.type.contains("tv", true)) {
                            Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("SEASONS & EPISODES", color = AppText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Spacer(Modifier.height(5.dp))
                                    Text("Season and episode listings will appear here once the title-details endpoint is connected.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                                }
                            }
                            Spacer(Modifier.height(22.dp))
                        }
                        Text("MORE TO EXPLORE", color = AppText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                    }
                }
                if (recommendations.isNotEmpty()) {
                    item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                            items(recommendations) { item ->
                                Column(
                                    Modifier.width(118.dp).clip(RoundedCornerShape(11.dp)).background(Panel)
                                        .clickable { onSelect(item) }
                                ) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(0.70f).background(Color(0xFF282A30))) {
                                        if (item.poster.isNotBlank()) AsyncImage(
                                            model = item.poster, contentDescription = item.title,
                                            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                                        )
                                    }
                                    Text(item.title, color = AppText, fontSize = 12.sp, maxLines = 2,
                                        minLines = 2, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(8.dp))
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
private fun DetailTag(label: String) {
    Surface(color = Color(0xB5222429), shape = RoundedCornerShape(8.dp)) {
        Text(label, color = Color(0xFFE6E7EA), fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
    }
}
