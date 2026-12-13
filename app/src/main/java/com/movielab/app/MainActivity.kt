package com.movielab.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val Bg = Color(0xFF090D0C)
private val Surface = Color(0xFF141B18)
private val Accent = Color(0xFF00C48C)
private val Muted = Color(0xFF9AA7A0)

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

    fun loadHome() {
        searching = false; query = ""; loading = true; error = ""
        scope.launch {
            try { movies = MovieApi.home(); if (movies.isEmpty()) error = "No titles returned. Try again shortly." }
            catch (e: Exception) { error = e.message ?: "Couldn't load Movie Lab." }
            finally { loading = false }
        }
    }
    fun runSearch() {
        if (query.isBlank()) { loadHome(); return }
        searching = true; loading = true; error = ""
        scope.launch {
            try { movies = MovieApi.search(query); if (movies.isEmpty()) error = "No results found for ‘$query’." }
            catch (e: Exception) { error = e.message ?: "Search failed. Check your connection." }
            finally { loading = false }
        }
    }

    LaunchedEffect(Unit) { loadHome() }

    MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = Surface, primary = Accent)) {
        Scaffold(containerColor = Bg, topBar = {
            TopAppBar(
                title = { Column {
                    Text("MOVIE LAB", fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp, color = Color.White)
                    Text("DISCOVER YOUR NEXT STORY", fontSize = 9.sp, letterSpacing = 1.4.sp, color = Muted)
                } },
                actions = { IconButton(onClick = { /* reserved for filters */ }) { Icon(Icons.Rounded.Tune, null, tint = Muted) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg)
            )
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(14.dp)).background(Surface).padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f),
                        singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                        decorationBox = { inner -> Box {
                            if (query.isEmpty()) Text("Search movies and series", color = Muted, fontSize = 14.sp)
                            inner()
                        } },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { runSearch() })
                    )
                    IconButton(onClick = { runSearch() }) { Icon(Icons.Rounded.Search, "Search", tint = Accent) }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (searching) "SEARCH RESULTS" else "TRENDING & DISCOVER", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Spacer(Modifier.weight(1f))
                    if (searching) Text("CLEAR", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { loadHome() }.padding(6.dp))
                }
                when {
                    loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
                    error.isNotEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error, color = Muted)
                            Spacer(Modifier.height(14.dp))
                            Text("RETRY", color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { if (searching) runSearch() else loadHome() })
                        }
                    }
                    else -> LazyVerticalGrid(
                        columns = GridCells.Fixed(3), modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(movies) { movie -> MovieTile(movie) { selected = movie } }
                    }
                }
            }
        }
        selected?.let { movie ->
            AlertDialog(
                onDismissRequest = { selected = null },
                title = { Text(movie.title, color = Color.White) },
                text = { Text(buildString {
                    append(movie.type)
                    if (movie.year.isNotBlank()) append(" • ${movie.year}")
                    if (movie.rating.isNotBlank()) append(" • ${movie.rating}")
                    append("\n\nDetails and playback will be added in the next build.")
                }, color = Muted) },
                confirmButton = { TextButton(onClick = { selected = null }) { Text("CLOSE", color = Accent) } },
                containerColor = Surface
            )
        }
    }
}

@Composable
fun MovieTile(movie: Movie, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.68f).clip(RoundedCornerShape(12.dp)).background(Surface), contentAlignment = Alignment.Center) {
            if (movie.poster.isNotBlank()) AsyncImage(model = movie.poster, contentDescription = movie.title, modifier = Modifier.fillMaxSize())
            else Text(movie.title.take(1).uppercase(), color = Accent, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(7.dp))
        Text(movie.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(listOf(movie.year, movie.type).filter { it.isNotBlank() }.joinToString(" • "), color = Muted, fontSize = 10.sp, maxLines = 1)
    }
}
