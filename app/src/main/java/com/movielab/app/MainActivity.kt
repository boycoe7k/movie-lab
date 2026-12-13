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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val Bg = Color(0xFF101114)
private val Panel = Color(0xFF202126)
private val Accent = Color(0xFF25D69A)
private val Muted = Color(0xFF9B9DA5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MovieLabApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieLabApp() {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var movies by remember { mutableStateOf<List<Movie>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Movie?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }

    fun loadHome() {
        searching = false
        query = ""
        loading = true
        error = ""
        scope.launch {
            try {
                movies = MovieApi.home()
                if (movies.isEmpty()) error = "No titles returned. Pull down or try again."
            } catch (e: Exception) {
                error = e.message ?: "Couldn't load Movie Lab."
            } finally { loading = false }
        }
    }

    fun runSearch() {
        if (query.isBlank()) { loadHome(); return }
        searching = true
        loading = true
        error = ""
        scope.launch {
            try {
                movies = MovieApi.search(query)
                if (movies.isEmpty()) error = "No results found for “$query”."
            } catch (e: Exception) {
                error = e.message ?: "Search failed. Check your connection."
            } finally { loading = false }
        }
    }

    LaunchedEffect(Unit) { loadHome() }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                NavigationBar(
                    containerColor = Color(0xFF24262B),
                    contentColor = Color.White,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0; if (searching) loadHome() },
                        icon = { Icon(Icons.Rounded.Home, null) },
                        label = { Text("Home", fontWeight = FontWeight.SemiBold) },
                        colors = navColors()
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Rounded.Bookmarks, null) },
                        label = { Text("Watchlist") },
                        colors = navColors()
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Rounded.PlayCircle, null) },
                        label = { Text("Shorts") },
                        colors = navColors()
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Rounded.Download, null) },
                        label = { Text("Downloads") },
                        colors = navColors()
                    )
                    NavigationBarItem(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        icon = { Icon(Icons.Rounded.Person, null) },
                        label = { Text("Me") },
                        colors = navColors()
                    )
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                // Compact branded header and search field, inspired by the supplied reference.
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                            .background(Brush.linearGradient(listOf(Accent, Color(0xFF087A61)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("M", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.width(12.dp))
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                            .background(Color(0xFF34353A)).padding(start = 13.dp, end = 5.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = Color.LightGray, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(9.dp))
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            decorationBox = { inner ->
                                Box {
                                    if (query.isEmpty()) Text("Search movies and series", color = Color(0xFFB8B8BD), fontSize = 14.sp)
                                    inner()
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { runSearch() })
                        )
                        IconButton(onClick = { runSearch() }) {
                            Icon(Icons.Rounded.Search, "Search", tint = Accent)
                        }
                    }
                }

                if (!searching && !loading && error.isEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 15.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("● LIVE", "Trending", "Movie", "TV").forEachIndexed { index, label ->
                            Text(
                                label,
                                color = if (index == 1) Color.White else if (index == 0) Accent else Muted,
                                fontSize = 14.sp,
                                fontWeight = if (index == 1) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(end = 23.dp).clickable {
                                    if (index == 2) { movies = movies.filter { it.type.equals("Movie", true) } }
                                    if (index == 3) { movies = movies.filter { it.type.contains("series", true) || it.type.contains("tv", true) } }
                                }
                            )
                        }
                    }
                }

                when {
                    loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Accent)
                    }
                    error.isNotEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error, color = Muted)
                            Spacer(Modifier.height(14.dp))
                            Text("TRY AGAIN", color = Accent, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { if (searching) runSearch() else loadHome() })
                        }
                    }
                    searching -> SearchResults(movies, onSelect = { selected = it })
                    else -> HomeFeed(movies, onSelect = { selected = it })
                }
            }
        }

        selected?.let { movie ->
            AlertDialog(
                onDismissRequest = { selected = null },
                title = { Text(movie.title, color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column {
                        if (movie.poster.isNotBlank()) {
                            AsyncImage(model = movie.poster, contentDescription = movie.title,
                                modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp)))
                            Spacer(Modifier.height(12.dp))
                        }
                        Text(buildString {
                            append(movie.type)
                            if (movie.year.isNotBlank()) append(" • ${movie.year}")
                            if (movie.rating.isNotBlank()) append(" • ${movie.rating}")
                            append("\n\nMovie details and playback are the next build milestone.")
                        }, color = Muted)
                    }
                },
                confirmButton = { TextButton(onClick = { selected = null }) { Text("CLOSE", color = Accent) } },
                containerColor = Panel
            )
        }
    }
}

@Composable
private fun navColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = Accent,
    selectedTextColor = Color.White,
    indicatorColor = Color(0xFF174D3E),
    unselectedIconColor = Color(0xFFB8BAC1),
    unselectedTextColor = Color(0xFFB8BAC1)
)

@Composable
private fun HomeFeed(movies: List<Movie>, onSelect: (Movie) -> Unit) {
    val hero = movies.firstOrNull()
    val series = movies.filter { it.type.contains("series", true) || it.type.contains("tv", true) }
    val films = movies.filter { it.type.equals("movie", true) || (!it.type.contains("series", true) && !it.type.contains("tv", true)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        if (hero != null) {
            item { HeroBanner(hero, onSelect) }
        }
        item {
            MovieSection("Trending Now", movies.take(12), onSelect, landscape = true)
        }
        if (series.isNotEmpty()) {
            item { MovieSection("Popular Series", series.take(15), onSelect) }
        }
        if (films.isNotEmpty()) {
            item { MovieSection("Popular Movies", films.take(18), onSelect) }
        }
    }
}

@Composable
private fun HeroBanner(movie: Movie, onSelect: (Movie) -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(330.dp).clickable { onSelect(movie) }
    ) {
        if (movie.poster.isNotBlank()) {
            AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF164B3B), Panel))))
        }
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(0f to Color.Transparent, 0.42f to Color(0x22000000), 1f to Bg)
        ))
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 19.dp, vertical = 17.dp)
        ) {
            Text("FEATURED", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Spacer(Modifier.height(5.dp))
            Text(movie.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(movie.year, movie.type, if (movie.rating.isNotBlank()) "★ ${movie.rating}" else "")
                    .filter { it.isNotBlank() }.joinToString("  •  "),
                color = Color(0xFFE0E0E0), fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun MovieSection(
    title: String,
    items: List<Movie>,
    onSelect: (Movie) -> Unit,
    landscape: Boolean = false
) {
    if (items.isEmpty()) return
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("All  ›", color = Muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(9.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 17.dp),
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            items(items) { movie ->
                if (landscape) LandscapeCard(movie, onSelect)
                else PosterCard(movie, onSelect)
            }
        }
    }
}

@Composable
private fun PosterCard(movie: Movie, onSelect: (Movie) -> Unit) {
    Column(
        Modifier.width(142.dp).clip(RoundedCornerShape(9.dp)).background(Panel)
            .clickable { onSelect(movie) }
    ) {
        Box(Modifier.fillMaxWidth().height(205.dp).background(Color(0xFF282A30)), contentAlignment = Alignment.Center) {
            if (movie.poster.isNotBlank()) {
                AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxSize())
            } else {
                Text(movie.title.take(1).uppercase(), color = Accent, fontSize = 35.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(movie.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
    }
}

@Composable
private fun LandscapeCard(movie: Movie, onSelect: (Movie) -> Unit) {
    Box(
        Modifier.width(230.dp).height(132.dp).clip(RoundedCornerShape(9.dp))
            .background(Panel).clickable { onSelect(movie) }
    ) {
        if (movie.poster.isNotBlank()) {
            AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000)))
        ))
        Text(movie.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(9.dp))
        Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(27.dp).clip(CircleShape)
            .background(Accent.copy(alpha = 0.92f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayCircle, null, tint = Color(0xFF073B2C), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SearchResults(movies: List<Movie>, onSelect: (Movie) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text("SEARCH RESULTS  •  ${movies.size}", color = Color.White, fontSize = 13.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
            modifier = Modifier.padding(horizontal = 17.dp, vertical = 12.dp))
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(movies) { movie ->
                Column(Modifier.fillMaxWidth().clickable { onSelect(movie) }) {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.68f).clip(RoundedCornerShape(8.dp))
                        .background(Panel), contentAlignment = Alignment.Center) {
                        if (movie.poster.isNotBlank()) AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxSize())
                        else Text(movie.title.take(1), color = Accent, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(movie.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    Text(listOf(movie.year, movie.type).filter { it.isNotBlank() }.joinToString(" • "),
                        color = Muted, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}
