package com.movielab.app

import android.os.Bundle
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.json.JSONArray

private val Bg = Color(0xFF101114)
private val Panel = Color(0xFF202126)
private val Accent = Color(0xFF25D69A)
private val Muted = Color(0xFF9B9DA5)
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
    val prefs = remember { context.getSharedPreferences("movie_lab", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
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
        selectedTab = 0; searching = false; query = ""; activeCategory = "All"; loading = true; error = ""
        scope.launch { try { movies = MovieApi.home(); if (movies.isEmpty()) error = "No titles returned." }
            catch (e: Exception) { error = e.message ?: "Couldn't load Movie Lab." } finally { loading = false } }
    }
    fun runSearch() {
        if (query.isBlank()) { loadHome(); return }
        selectedTab = 0; searching = true; loading = true; error = ""
        scope.launch { try { movies = MovieApi.search(query); if (movies.isEmpty()) error = "No results found for ‘$query’." }
            catch (e: Exception) { error = e.message ?: "Search failed. Check your connection." } finally { loading = false } }
    }
    LaunchedEffect(Unit) { loadHome() }

    MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = Panel, primary = Accent, onBackground = Color.White, onSurface = Color.White)) {
        Box(Modifier.fillMaxSize().background(Bg)) {
            Column(Modifier.fillMaxSize().padding(bottom = 92.dp)) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(Accent, Color(0xFF087A61)))), contentAlignment = Alignment.Center) {
                        Text("M", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.width(12.dp))
                    Row(Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).background(Color(0xFF34353A)).padding(start = 13.dp, end = 5.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, tint = Color.LightGray, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(9.dp))
                        BasicTextField(value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f).padding(vertical = 12.dp), singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            decorationBox = { inner -> Box { if (query.isEmpty()) Text("Search movies and series", color = Color(0xFFB8B8BD), fontSize = 14.sp); inner() } },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { runSearch() }))
                        IconButton(onClick = { runSearch() }) { Icon(Icons.Rounded.Search, "Search", tint = Accent) }
                    }
                }
                if (selectedTab == 0 && !searching) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf("● LIVE", "Trending", "Movies", "TV").forEachIndexed { i, label ->
                            Text(label, color = if (i == 1) Color.White else if (i == 0) Accent else Muted, fontSize = 14.sp,
                                fontWeight = if (i == 1) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(end = 23.dp).clickable { if (i == 2) activeCategory = "Movies"; if (i == 3) activeCategory = "TV" })
                        }
                    }
                }
                when {
                    loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
                    error.isNotEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(error, color = Muted); Spacer(Modifier.height(14.dp)); Text("TRY AGAIN", color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { if (searching) runSearch() else loadHome() }) }
                    }
                    selectedTab == 1 -> WatchlistScreen(watchlist, onSelect = { selected = it }, onRemove = { toggleSaved(it) })
                    selectedTab == 0 && searching -> SearchResults(movies, onSelect = { selected = it }, watchlist = watchlist, onSave = { toggleSaved(it) })
                    selectedTab == 0 -> HomeFeed(movies, activeCategory, onCategory = { activeCategory = it }, onSelect = { selected = it }, watchlist = watchlist, onSave = { toggleSaved(it) })
                    selectedTab == 2 -> EmptyTab("Shorts", "Your short-form picks will appear here.")
                    selectedTab == 3 -> EmptyTab("Downloads", "Your saved offline titles will appear here.")
                    else -> EmptyTab("My Movie Lab", "Your profile and app settings.")
                }
            }
            FloatingBottomNav(selectedTab, onSelect = { tab ->
                selectedTab = tab
                if (tab == 0 && searching) loadHome()
            }, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 9.dp))
        }
        selected?.let { movie ->
            val saved = watchlist.any { it.id == movie.id }
            AlertDialog(onDismissRequest = { selected = null }, title = { Text(movie.title, color = Color.White, fontWeight = FontWeight.Bold) },
                text = { Column {
                    if (movie.poster.isNotBlank()) AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxWidth().height(205.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                    Spacer(Modifier.height(10.dp))
                    Text(listOf(movie.type, movie.year, movie.rating.takeIf { it.isNotBlank() }?.let { "★ $it" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" • "), color = Muted)
                    if (movie.genres.isNotBlank()) Text(movie.genres, color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("Add this title to your watchlist and it will stay saved on this device.", color = Muted, fontSize = 13.sp)
                } }, confirmButton = { TextButton(onClick = { toggleSaved(movie) }) { Text(if (saved) "REMOVE FROM WATCHLIST" else "＋ WATCHLIST", color = Accent) } },
                dismissButton = { TextButton(onClick = { selected = null }) { Text("CLOSE", color = Color.White) } }, containerColor = Panel)
        }
    }
}

@Composable
private fun FloatingBottomNav(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(23.dp)).background(Color(0xF226282D)).padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        val entries = listOf(Triple("Home", Icons.Rounded.Home, 0), Triple("Watchlist", Icons.Rounded.Bookmark, 1), Triple("Shorts", Icons.Rounded.PlayArrow, 2), Triple("Downloads", Icons.Rounded.Download, 3), Triple("Me", Icons.Rounded.Person, 4))
        entries.forEach { (label, icon, index) ->
            Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(17.dp)).clickable { onSelect(index) }.background(if (selected == index) Color(0xFF174D3E) else Color.Transparent),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(icon, null, tint = if (selected == index) Accent else Color(0xFFB8BAC1), modifier = Modifier.size(22.dp))
                Text(label, color = if (selected == index) Color.White else Color(0xFFB8BAC1), fontSize = 9.sp, fontWeight = if (selected == index) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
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
            Text(movie.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOf(movie.year, movie.type, movie.rating.takeIf { it.isNotBlank() }?.let { "★ $it" }).filterNotNull().filter { it.isNotBlank() }.joinToString("  •  "), color = Color(0xFFE0E0E0), fontSize = 12.sp)
        }
    }
}

@Composable
private fun MovieSection(title: String, items: List<Movie>, onSelect: (Movie) -> Unit, watchlist: List<Movie>, onSave: (Movie) -> Unit, landscape: Boolean = false) {
    if (items.isEmpty()) return
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 17.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.weight(1f)); Text("All  ›", color = Muted, fontSize = 13.sp)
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
            Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null, tint = if (saved) Accent else Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(7.dp).size(19.dp).clickable { onSave(movie) })
        }
        Text(movie.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp))
    }
}

@Composable
private fun LandscapeCard(movie: Movie, onSelect: (Movie) -> Unit) {
    Box(Modifier.width(230.dp).height(132.dp).clip(RoundedCornerShape(9.dp)).background(Panel).clickable { onSelect(movie) }) {
        if (movie.poster.isNotBlank()) AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000)))))
        Text(movie.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart).padding(9.dp))
        Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(27.dp).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, tint = Color(0xFF073B2C)) }
    }
}

@Composable
private fun SearchResults(movies: List<Movie>, onSelect: (Movie) -> Unit, watchlist: List<Movie>, onSave: (Movie) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text("SEARCH RESULTS  •  ${movies.size}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 17.dp, vertical = 12.dp))
        LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(movies) { movie -> PosterCard(movie, onSelect, watchlist.any { it.id == movie.id }, onSave, cardWidth = null) }
        }
    }
}

@Composable
private fun WatchlistScreen(items: List<Movie>, onSelect: (Movie) -> Unit, onRemove: (Movie) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text("My Watchlist", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp))
        if (items.isEmpty()) Box(Modifier.fillMaxSize().padding(30.dp), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.BookmarkBorder, null, tint = Accent, modifier = Modifier.size(48.dp)); Spacer(Modifier.height(12.dp)); Text("Your watchlist is empty", color = Color.White, fontWeight = FontWeight.Bold); Text("Save titles with the bookmark icon to find them here.", color = Muted, fontSize = 12.sp)
        } } else LazyVerticalGrid(columns = GridCells.Fixed(3), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(items) { movie -> Column(Modifier.clickable { onSelect(movie) }) {
                Box(Modifier.fillMaxWidth().aspectRatio(0.68f).clip(RoundedCornerShape(8.dp)).background(Panel)) {
                    if (movie.poster.isNotBlank()) AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Icon(Icons.Rounded.Bookmark, null, tint = Accent, modifier = Modifier.align(Alignment.TopEnd).padding(7.dp).size(19.dp).clickable { onRemove(movie) })
                }
                Text(movie.title, color = Color.White, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            } }
        }
    }
}

@Composable
private fun EmptyTab(title: String, message: String) {
    Box(Modifier.fillMaxSize().padding(30.dp), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(8.dp)); Text(message, color = Muted)
    } }
}
