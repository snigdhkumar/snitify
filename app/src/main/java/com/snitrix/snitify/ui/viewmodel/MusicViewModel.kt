package com.snitrix.snitify.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snitrix.snitify.data.model.HomeShelf
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.data.repository.HomeFeedCacheManager
import com.snitrix.snitify.data.repository.LanguagePageData
import com.snitrix.snitify.data.repository.MusicRepository
import com.snitrix.snitify.data.repository.SearchFilterType
import com.snitrix.snitify.data.repository.toSnitifySong
import com.snitrix.snitify.playback.PlaybackManager
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.YTItem
import com.metrolist.innertube.pages.AlbumPage
import com.metrolist.innertube.pages.ArtistPage
import com.metrolist.innertube.pages.HomePage
import com.metrolist.innertube.pages.PlaylistPage
import com.metrolist.innertube.pages.PodcastPage
import com.metrolist.innertube.pages.SearchSummaryPage
import com.snitrix.snitify.data.db.FollowedPodcast
import com.snitrix.snitify.data.db.MonthlyListeningStats
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import timber.log.Timber
import com.snitrix.snitify.data.db.DatabaseManager
import com.snitrix.snitify.data.db.Playlist
import com.snitrix.snitify.playback.DownloadManager
import com.snitrix.snitify.playback.DownloadProgress
import com.snitrix.snitify.playback.DownloadStatus
import com.snitrix.snitify.ui.component.ImportProgressState
import com.snitrix.snitify.utils.BackupRestoreManager
import kotlinx.coroutines.Job
import com.snitrix.snitify.data.lyrics.LyricsRepository
import com.snitrix.snitify.data.lyrics.LyricsResult
import com.snitrix.snitify.data.lyrics.LyricsUiState
import android.os.SystemClock

import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.SongItem
import kotlinx.coroutines.delay

enum class TrackTransitionType {
    NONE,
    SLIDE_NEXT,
    SLIDE_PREV
}

enum class PlaybackMode {
    NORMAL,
    SHUFFLE,
    REPEAT_ALL,
    REPEAT_ONE
}

enum class HomeSectionType {
    SHORTCUTS,
    JUMP_BACK_IN,
    SHELF
}

data class PlaybackSourceInfo(
    val header: String = "PLAYING FROM PLAYLIST",
    val title: String = ""
)

sealed interface LocalDeleteResult {
    data object Deleted : LocalDeleteResult
    data class RequiresPermission(val intentSender: android.content.IntentSender) : LocalDeleteResult
    data object Failed : LocalDeleteResult
}

@OptIn(FlowPreview::class)
class MusicViewModel(
    private val repository: MusicRepository,
    private val context: Context
) : ViewModel() {

    // Tab State
    private val _activeTab = MutableStateFlow("home")
    val activeTab: StateFlow<String> = _activeTab.asStateFlow()

    suspend fun fetchFeedForQuery(query: String): List<Song> {
        return repository.searchSongs(query).getOrDefault(emptyList())
    }

    private val _playlistUpdateTrigger = MutableStateFlow(0)
    val playlistUpdateTrigger: StateFlow<Int> = _playlistUpdateTrigger.asStateFlow()

    fun triggerPlaylistUpdate() {
        _playlistUpdateTrigger.value += 1
    }

    val homeFeedCacheManager = HomeFeedCacheManager(context)
    val artistPoolCacheManager = com.snitrix.snitify.data.repository.ArtistPoolCacheManager(context)
    private val onboardingDataStore = com.snitrix.snitify.data.datastore.OnboardingDataStore(context)

    // YouTube Home Feed State
    private val _homePage = MutableStateFlow<HomePage?>(null)
    val homePage: StateFlow<HomePage?> = _homePage.asStateFlow()

    private val _isRefreshingHome = MutableStateFlow(false)
    val isRefreshingHome: StateFlow<Boolean> = _isRefreshingHome.asStateFlow()

    private val _isHomeLoading = MutableStateFlow(true)
    val isHomeLoading: StateFlow<Boolean> = _isHomeLoading.asStateFlow()

    private val _homeShelves = MutableStateFlow<List<HomeShelf>>(emptyList())
    val homeShelves: StateFlow<List<HomeShelf>> = _homeShelves.asStateFlow()

    private val _fallbackShortcuts = MutableStateFlow<List<Song>>(emptyList())
    val fallbackShortcuts: StateFlow<List<Song>> = _fallbackShortcuts.asStateFlow()

    private var homeLoadJob: Job? = null

    fun resolveMissingArtistImages(artists: List<String>) {
        if (artists.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cachedPool = artistPoolCacheManager.loadCache()
                coroutineScope {
                    artists.distinct().forEach { artistName ->
                        launch {
                            val normalized = artistName.lowercase().trim()
                            val cached = cachedPool.firstOrNull { it.name.lowercase().trim() == normalized }
                            if (cached != null && cached.imageUrl.isNotBlank()) {
                                onboardingDataStore.saveArtistImagePath(artistName, cached.imageUrl)
                            } else {
                                try {
                                    val searchRes = YouTube.search(artistName, YouTube.SearchFilter.FILTER_ARTIST).getOrNull()
                                    val artistItem = searchRes?.items?.filterIsInstance<ArtistItem>()?.firstOrNull()
                                    val thumb = artistItem?.thumbnail
                                    if (!thumb.isNullOrBlank()) {
                                        onboardingDataStore.saveArtistImagePath(artistName, thumb)
                                        artistPoolCacheManager.saveArtists(
                                            listOf(
                                                OnboardingArtist(
                                                    name = artistName,
                                                    imageUrl = thumb,
                                                    channelId = artistItem.id,
                                                    category = "Artist"
                                                )
                                            )
                                        )
                                    }
                                } catch (e: Exception) {
                                    Timber.w(e, "Could not fetch image for artist: $artistName")
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "Error resolving artist images")
            }
        }
    }

    fun syncFeedWithSelectedArtists(selectedArtists: Set<String>) {
        val normalizedSelected = selectedArtists.map { it.lowercase().trim() }.toSet()
        val currentShelves = _homeShelves.value
        val filteredShelves = currentShelves.filterNot { shelf ->
            shelf.title.startsWith("Best of ", ignoreCase = true) &&
                shelf.title.substring(8).lowercase().trim() !in normalizedSelected
        }
        if (filteredShelves.size != currentShelves.size) {
            _homeShelves.value = filteredShelves
            val remainingSongs = filteredShelves.flatMap { it.songs }.distinctBy { it.id }
            val updatedShortcuts = remainingSongs.take(6)
            _fallbackShortcuts.value = updatedShortcuts
            _recommendedSongs.value = remainingSongs
            val cached = homeFeedCacheManager.loadCache()
            homeFeedCacheManager.saveCache(
                shelves = filteredShelves,
                fallbackShortcuts = updatedShortcuts,
                artists = selectedArtists.toList(),
                languages = cached?.languages ?: emptyList()
            )
        }
    }

    fun removeArtistFromFeed(artistName: String) {
        val targetTitle = "Best of $artistName"
        val currentShelves = _homeShelves.value
        val filteredShelves = currentShelves.filterNot { shelf ->
            shelf.title.equals(targetTitle, ignoreCase = true) ||
                (shelf.title.startsWith("Best of ", ignoreCase = true) &&
                    shelf.title.substring(8).equals(artistName, ignoreCase = true))
        }
        _homeShelves.value = filteredShelves
        val remainingSongs = filteredShelves.flatMap { it.songs }.distinctBy { it.id }
        val updatedShortcuts = remainingSongs.take(6)
        _fallbackShortcuts.value = updatedShortcuts
        _recommendedSongs.value = remainingSongs
        val cached = homeFeedCacheManager.loadCache()
        val remainingArtists = (cached?.artists ?: emptyList()).filterNot { it.equals(artistName, ignoreCase = true) }
        homeFeedCacheManager.saveCache(
            shelves = filteredShelves,
            fallbackShortcuts = updatedShortcuts,
            artists = remainingArtists,
            languages = cached?.languages ?: emptyList()
        )
    }

    fun syncFeedWithSelectedLanguages(selectedLanguages: Set<String>) {
        val normalizedSelected = selectedLanguages.map { it.lowercase().trim() }.toSet()
        val currentShelves = _homeShelves.value
        val filteredShelves = currentShelves.filterNot { shelf ->
            shelf.title.endsWith(" Hits", ignoreCase = true) &&
                shelf.title.dropLast(5).lowercase().trim() !in normalizedSelected
        }
        if (filteredShelves.size != currentShelves.size) {
            _homeShelves.value = filteredShelves
            val remainingSongs = filteredShelves.flatMap { it.songs }.distinctBy { it.id }
            val updatedShortcuts = remainingSongs.take(6)
            _fallbackShortcuts.value = updatedShortcuts
            _recommendedSongs.value = remainingSongs
            val cached = homeFeedCacheManager.loadCache()
            homeFeedCacheManager.saveCache(
                shelves = filteredShelves,
                fallbackShortcuts = updatedShortcuts,
                artists = cached?.artists ?: emptyList(),
                languages = selectedLanguages.toList()
            )
        }
    }

    fun removeLanguageFromFeed(languageName: String) {
        val targetTitle = "$languageName Hits"
        val currentShelves = _homeShelves.value
        val filteredShelves = currentShelves.filterNot { shelf ->
            shelf.title.equals(targetTitle, ignoreCase = true)
        }
        _homeShelves.value = filteredShelves
        val remainingSongs = filteredShelves.flatMap { it.songs }.distinctBy { it.id }
        val updatedShortcuts = remainingSongs.take(6)
        _fallbackShortcuts.value = updatedShortcuts
        _recommendedSongs.value = remainingSongs
        val cached = homeFeedCacheManager.loadCache()
        val remainingLangs = (cached?.languages ?: emptyList()).filterNot { it.equals(languageName, ignoreCase = true) }
        homeFeedCacheManager.saveCache(
            shelves = filteredShelves,
            fallbackShortcuts = updatedShortcuts,
            artists = cached?.artists ?: emptyList(),
            languages = remainingLangs
        )
    }

    fun loadHomeRecommendations(selectedArtists: List<String>, selectedLanguages: List<String>, force: Boolean = false) {
        val effectiveArtists = selectedArtists.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val effectiveLanguages = selectedLanguages.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

        // Skip network query only if cache is from today AND matches current artist/language selections
        if (!force && homeFeedCacheManager.isCacheValidFor(effectiveArtists, effectiveLanguages) && _homeShelves.value.isNotEmpty()) {
            Timber.d("Home recommendations cache is fresh for current selections, skipping network query.")
            _isHomeLoading.value = false
            _isRefreshingHome.value = false
            return
        }

        homeLoadJob?.cancel()
        homeLoadJob = viewModelScope.launch(Dispatchers.IO) {
            // Always resolve any missing artist images in background
            resolveMissingArtistImages(effectiveArtists)

            _isRefreshingHome.value = true
            if (_homeShelves.value.isEmpty()) {
                _isHomeLoading.value = true
            }

            val shelves = mutableListOf<HomeShelf>()
            val allSongs = mutableListOf<Song>()

            // 1. Load YouTube Home Page
            YouTube.home().onSuccess { page ->
                _homePage.value = page
            }

            // Parallel queries for speed & efficiency
            coroutineScope {
                val recsDeferred = async {
                    try {
                        repository.getRecommendedSongs()
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to get recommended songs")
                        emptyList()
                    }
                }

                val prioritizedArtists = (effectiveArtists.reversed().take(3) + effectiveArtists.take(2)).distinct().take(4)
                val artistDeferreds = prioritizedArtists.map { artist ->
                    async {
                        try {
                            val songs = repository.searchSongs("$artist Top Songs").getOrDefault(emptyList())
                            if (songs.isNotEmpty()) {
                                HomeShelf(title = "Best of $artist", subtitle = "Popular tracks & essentials", songs = songs.take(10)) to songs
                            } else null
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to get artist songs for $artist")
                            null
                        }
                    }
                }

                val prioritizedLanguages = (effectiveLanguages.reversed().take(2) + effectiveLanguages.take(1)).distinct().take(3)
                val langDeferreds = prioritizedLanguages.map { lang ->
                    async {
                        try {
                            val songs = repository.searchSongs("$lang Hits").getOrDefault(emptyList())
                            if (songs.isNotEmpty()) {
                                HomeShelf(title = "$lang Hits", subtitle = "Trending tracks in $lang", songs = songs.take(10)) to songs
                            } else null
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to get language songs for $lang")
                            null
                        }
                    }
                }

                val recs = recsDeferred.await()
                if (recs.isNotEmpty()) {
                    shelves.add(HomeShelf(title = "Recommended for today", subtitle = "Based on your music taste", songs = recs.take(12)))
                    allSongs.addAll(recs)
                }

                artistDeferreds.forEach { deferred ->
                    deferred.await()?.let { (shelf, songs) ->
                        shelves.add(shelf)
                        allSongs.addAll(songs)
                    }
                }

                langDeferreds.forEach { deferred ->
                    deferred.await()?.let { (shelf, songs) ->
                        shelves.add(shelf)
                        allSongs.addAll(songs)
                    }
                }
            }

            // Only update and overwrite cache if we successfully retrieved shelves
            if (shelves.isNotEmpty()) {
                _homeShelves.value = shelves
                val shortcuts = allSongs.distinctBy { it.id }.take(6)
                _fallbackShortcuts.value = shortcuts
                _recommendedSongs.value = allSongs.distinctBy { it.id }

                // Save to persistent cache with current timestamp and selections
                homeFeedCacheManager.saveCache(
                    shelves = shelves,
                    fallbackShortcuts = shortcuts,
                    artists = effectiveArtists,
                    languages = effectiveLanguages
                )
            }

            _isHomeLoading.value = false
            _isRefreshingHome.value = false
        }
    }

    fun refreshHomeFeed(selectedArtists: List<String> = emptyList(), selectedLanguages: List<String> = emptyList()) {
        loadHomeRecommendations(selectedArtists, selectedLanguages, force = true)
    }

    // Playlist/Recommended Songs
    private val _recommendedSongs = MutableStateFlow<List<Song>>(emptyList())
    val recommendedSongs: StateFlow<List<Song>> = _recommendedSongs.asStateFlow()

    // Search State
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _isVoiceSearchOpen = MutableStateFlow(false)
    val isVoiceSearchOpen: StateFlow<Boolean> = _isVoiceSearchOpen.asStateFlow()

    fun setVoiceSearchOpen(open: Boolean) {
        _isVoiceSearchOpen.value = open
    }

    private val _searchResults = MutableStateFlow<List<Song>>(emptyList())
    val searchResults: StateFlow<List<Song>> = _searchResults.asStateFlow()

    private val _searchSuggestions = MutableStateFlow<List<String>>(emptyList())
    val searchSuggestions: StateFlow<List<String>> = _searchSuggestions.asStateFlow()

    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _searchFilter = MutableStateFlow(SearchFilterType.ALL)
    val searchFilter: StateFlow<SearchFilterType> = _searchFilter.asStateFlow()

    private val _hasSubmittedSearch = MutableStateFlow(false)
    val hasSubmittedSearch: StateFlow<Boolean> = _hasSubmittedSearch.asStateFlow()

    private val _searchSummary = MutableStateFlow<SearchSummaryPage?>(null)
    val searchSummary: StateFlow<SearchSummaryPage?> = _searchSummary.asStateFlow()

    private val _filteredSearchItems = MutableStateFlow<List<YTItem>>(emptyList())
    val filteredSearchItems: StateFlow<List<YTItem>> = _filteredSearchItems.asStateFlow()

    private val _perFilterResults = MutableStateFlow<Map<SearchFilterType, List<YTItem>>>(emptyMap())
    val perFilterResults: StateFlow<Map<SearchFilterType, List<YTItem>>> = _perFilterResults.asStateFlow()

    private val _loadingFilters = MutableStateFlow<Set<SearchFilterType>>(emptySet())
    val loadingFilters: StateFlow<Set<SearchFilterType>> = _loadingFilters.asStateFlow()

    private val filterJobs = mutableMapOf<SearchFilterType, Job>()

    // Artist, Album & Language Detail State
    private val _artistPage = MutableStateFlow<ArtistPage?>(null)
    val artistPage: StateFlow<ArtistPage?> = _artistPage.asStateFlow()

    private val _loadedArtistKey = MutableStateFlow<String?>(null)
    val loadedArtistKey: StateFlow<String?> = _loadedArtistKey.asStateFlow()

    private val _isLoadingArtist = MutableStateFlow(false)
    val isLoadingArtist: StateFlow<Boolean> = _isLoadingArtist.asStateFlow()

    private val _albumPage = MutableStateFlow<AlbumPage?>(null)
    val albumPage: StateFlow<AlbumPage?> = _albumPage.asStateFlow()

    private val _loadedAlbumKey = MutableStateFlow<String?>(null)
    val loadedAlbumKey: StateFlow<String?> = _loadedAlbumKey.asStateFlow()

    private val _isLoadingAlbum = MutableStateFlow(false)
    val isLoadingAlbum: StateFlow<Boolean> = _isLoadingAlbum.asStateFlow()

    private val _languagePage = MutableStateFlow<LanguagePageData?>(null)
    val languagePage: StateFlow<LanguagePageData?> = _languagePage.asStateFlow()

    private val _loadedLanguageKey = MutableStateFlow<String?>(null)
    val loadedLanguageKey: StateFlow<String?> = _loadedLanguageKey.asStateFlow()

    private val _isLoadingLanguage = MutableStateFlow(false)
    val isLoadingLanguage: StateFlow<Boolean> = _isLoadingLanguage.asStateFlow()

    private val _remotePlaylistPage = MutableStateFlow<PlaylistPage?>(null)
    val remotePlaylistPage: StateFlow<PlaylistPage?> = _remotePlaylistPage.asStateFlow()

    private val _loadedRemotePlaylistKey = MutableStateFlow<String?>(null)
    val loadedRemotePlaylistKey: StateFlow<String?> = _loadedRemotePlaylistKey.asStateFlow()

    private val _isLoadingRemotePlaylist = MutableStateFlow(false)
    val isLoadingRemotePlaylist: StateFlow<Boolean> = _isLoadingRemotePlaylist.asStateFlow()

    // Podcast State
    private val _podcastDiscoverSections = MutableStateFlow<List<HomePage.Section>>(emptyList())
    val podcastDiscoverSections: StateFlow<List<HomePage.Section>> = _podcastDiscoverSections.asStateFlow()

    private val _isLoadingPodcastDiscover = MutableStateFlow(false)
    val isLoadingPodcastDiscover: StateFlow<Boolean> = _isLoadingPodcastDiscover.asStateFlow()

    private val _podcastPage = MutableStateFlow<PodcastPage?>(null)
    val podcastPage: StateFlow<PodcastPage?> = _podcastPage.asStateFlow()

    private val _isLoadingPodcast = MutableStateFlow(false)
    val isLoadingPodcast: StateFlow<Boolean> = _isLoadingPodcast.asStateFlow()

    private val _followedPodcasts = MutableStateFlow<List<FollowedPodcast>>(emptyList())
    val followedPodcasts: StateFlow<List<FollowedPodcast>> = _followedPodcasts.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    // Listening Stats State
    private val _monthlyListeningStats = MutableStateFlow(MonthlyListeningStats(0L, 0, null, 0, emptyList()))
    val monthlyListeningStats: StateFlow<MonthlyListeningStats> = _monthlyListeningStats.asStateFlow()

    // Mood Radio State
    private val _isBuildingRadio = MutableStateFlow(false)
    val isBuildingRadio: StateFlow<Boolean> = _isBuildingRadio.asStateFlow()

    private val _activeRadioSeed = MutableStateFlow<String?>(null)
    val activeRadioSeed: StateFlow<String?> = _activeRadioSeed.asStateFlow()

    private var activeListeningSong: Song? = null
    private var activeListeningAccumulatedMs: Long = 0L
    private var lastListeningTickElapsedMs: Long = 0L
    private var lastSavedEpisodeProgressAtMs: Long = 0L

    // Import State
    private val _importProgressState = MutableStateFlow<ImportProgressState?>(null)
    val importProgressState: StateFlow<ImportProgressState?> = _importProgressState.asStateFlow()
    private var importJob: Job? = null

    // Playback State
    private val _currentTrack = MutableStateFlow<Song?>(null)
    val currentTrack: StateFlow<Song?> = _currentTrack.asStateFlow()

    private val _maximizePlayerSignal = MutableStateFlow(0)
    val maximizePlayerSignal: StateFlow<Int> = _maximizePlayerSignal.asStateFlow()

    fun triggerMaximizePlayer() {
        _maximizePlayerSignal.value += 1
    }

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _progressMs = MutableStateFlow(0L)
    val progressMs: StateFlow<Long> = _progressMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _isTrackLoading = MutableStateFlow(false)
    val isTrackLoading: StateFlow<Boolean> = _isTrackLoading.asStateFlow()

    // Lyrics State & High-Precision Clock
    private val _lyricsState = MutableStateFlow<LyricsUiState>(LyricsUiState.Idle)
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    private var lyricsJob: kotlinx.coroutines.Job? = null
    private var lastProgressUpdateTime = SystemClock.elapsedRealtime()
    private var baseProgressMs = 0L

    fun getInterpolatedPositionMs(): Long {
        if (!_isPlaying.value) return _progressMs.value
        val elapsed = SystemClock.elapsedRealtime() - lastProgressUpdateTime
        val estimated = baseProgressMs + elapsed
        val dur = _durationMs.value
        return if (dur > 0) estimated.coerceAtMost(dur) else estimated
    }

    fun seekToMs(positionMs: Long) {
        val validPos = positionMs.coerceAtLeast(0)
        PlaybackManager.seekTo(validPos)
        _progressMs.value = validPos
        baseProgressMs = validPos
        lastProgressUpdateTime = SystemClock.elapsedRealtime()
    }

    fun reloadLyrics() {
        val song = _currentTrack.value ?: return
        loadLyrics(song)
    }

    private fun loadLyrics(song: Song) {
        lyricsJob?.cancel()
        _lyricsState.value = LyricsUiState.Loading
        lyricsJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val result = LyricsRepository.getLyrics(song)
                if (result != null && result.lines.isNotEmpty()) {
                    _lyricsState.value = LyricsUiState.Success(result)
                } else {
                    _lyricsState.value = LyricsUiState.Error("No lyrics found")
                }
            } catch (e: Exception) {
                Timber.e(e, "Error loading lyrics for ${song.title}")
                _lyricsState.value = LyricsUiState.Error("Failed to load lyrics")
            }
        }
    }

    // Queue & Shuffle/Repeat State
    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _userManualQueue = MutableStateFlow<List<Song>>(emptyList())
    val userManualQueue: StateFlow<List<Song>> = _userManualQueue.asStateFlow()

    private var activeHomeSectionType: HomeSectionType? = null
    private var activeHomeShelfIndex: Int = -1

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatEnabled = MutableStateFlow(false)
    val repeatEnabled: StateFlow<Boolean> = _repeatEnabled.asStateFlow()

    private val _playbackMode = MutableStateFlow(PlaybackMode.NORMAL)
    val playbackMode: StateFlow<PlaybackMode> = _playbackMode.asStateFlow()

    private val _playbackSourceInfo = MutableStateFlow(PlaybackSourceInfo())
    val playbackSourceInfo: StateFlow<PlaybackSourceInfo> = _playbackSourceInfo.asStateFlow()

    private var sleepTimerJob: Job? = null
    private val _sleepTimerMinutesRemaining = MutableStateFlow<Int?>(null)
    val sleepTimerMinutesRemaining: StateFlow<Int?> = _sleepTimerMinutesRemaining.asStateFlow()

    private val _sleepTimerEndOfTrack = MutableStateFlow(false)
    val sleepTimerEndOfTrack: StateFlow<Boolean> = _sleepTimerEndOfTrack.asStateFlow()

    private val _transitionType = MutableStateFlow(TrackTransitionType.NONE)
    val transitionType: StateFlow<TrackTransitionType> = _transitionType.asStateFlow()

    // Liked Songs State
    private val _likedTrackIds = MutableStateFlow<Set<String>>(emptySet())
    val likedTrackIds: StateFlow<Set<String>> = _likedTrackIds.asStateFlow()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _downloadedTracks = MutableStateFlow<List<Song>>(emptyList())
    val downloadedTracks: StateFlow<List<Song>> = _downloadedTracks.asStateFlow()

    private val _favoriteTracks = MutableStateFlow<List<Song>>(emptyList())
    val favoriteTracks: StateFlow<List<Song>> = _favoriteTracks.asStateFlow()

    private val _deviceSongs = MutableStateFlow<List<Song>>(emptyList())
    val deviceSongs: StateFlow<List<Song>> = _deviceSongs.asStateFlow()

    private val _recentlyPlayed = MutableStateFlow<List<Song>>(emptyList())
    val recentlyPlayed: StateFlow<List<Song>> = _recentlyPlayed.asStateFlow()

    private val _activeLibraryCategory = MutableStateFlow<String?>(null)
    val activeLibraryCategory: StateFlow<String?> = _activeLibraryCategory.asStateFlow()

    private val _selectedPlaylist = MutableStateFlow<Playlist?>(null)
    val selectedPlaylist: StateFlow<Playlist?> = _selectedPlaylist.asStateFlow()

    /** Live map of songId → DownloadProgress (status + percent) */
    val downloadStatusFlow: StateFlow<Map<String, DownloadProgress>> = DownloadManager.downloadStatus

    private val _downloadBannerEvent = MutableStateFlow<Song?>(null)
    val downloadBannerEvent: StateFlow<Song?> = _downloadBannerEvent.asStateFlow()

    fun dismissDownloadBanner() {
        _downloadBannerEvent.value = null
    }

    init {
        val memFeed = homeFeedCacheManager.getMemoryCachedFeed()
        if (memFeed != null && memFeed.shelves.isNotEmpty()) {
            _homeShelves.value = memFeed.shelves
            _fallbackShortcuts.value = memFeed.fallbackShortcuts
            _isHomeLoading.value = false
            Timber.d("Loaded ${memFeed.shelves.size} cached home shelves from memory at startup")
        } else {
            _isHomeLoading.value = true
        }

        // Load SQLite database state and disk home feed cache asynchronously on IO so main thread never blocks
        viewModelScope.launch(Dispatchers.IO) {
            DatabaseManager.init(context)
            refreshDatabaseState()
            DownloadManager.resumeInterruptedDownloads(context)

            if (_homeShelves.value.isEmpty()) {
                val cachedFeed = homeFeedCacheManager.loadCache()
                if (cachedFeed != null && cachedFeed.shelves.isNotEmpty()) {
                    _homeShelves.value = cachedFeed.shelves
                    _fallbackShortcuts.value = cachedFeed.fallbackShortcuts
                    _isHomeLoading.value = false
                    Timber.d("Loaded ${cachedFeed.shelves.size} cached home shelves from disk on IO")
                }
            }
        }

        // Load initial YouTube home feed metadata without wiping shelves
        viewModelScope.launch(Dispatchers.IO) {
            YouTube.home().onSuccess { page ->
                _homePage.value = page
            }
        }
        loadDeviceSongs()
        loadSearchHistory()

        // Load initial recommended songs
        viewModelScope.launch {
            val recs = repository.getRecommendedSongs()
            _recommendedSongs.value = recs
            if (_queue.value.isEmpty()) {
                _queue.value = recs
            }
        }

        // Refresh downloaded tracks whenever download status changes (started, downloading, or completed)
        viewModelScope.launch {
            downloadStatusFlow.collect {
                refreshDownloadedTracks()
            }
        }

        // Configure playback manager listener
        PlaybackManager.setOnStateChangeListener { playing, progress, duration, loading ->
            val nowElapsed = SystemClock.elapsedRealtime()
            val tracked = activeListeningSong
            val current = _currentTrack.value
            if (tracked != null && current != null && tracked.id == current.id) {
                if (playing && lastListeningTickElapsedMs > 0L) {
                    val delta = (nowElapsed - lastListeningTickElapsedMs).coerceIn(0L, 5_000L)
                    activeListeningAccumulatedMs += delta
                }
                if (!playing && activeListeningAccumulatedMs >= 5_000L) {
                    val toFlush = activeListeningAccumulatedMs
                    activeListeningAccumulatedMs = 0L
                    viewModelScope.launch(Dispatchers.IO) {
                        DatabaseManager.recordListeningEvent(tracked, toFlush)
                        _monthlyListeningStats.value = DatabaseManager.getMonthlyListeningStats()
                    }
                }
            } else {
                if (tracked != null && activeListeningAccumulatedMs >= 5_000L) {
                    val toFlush = activeListeningAccumulatedMs
                    viewModelScope.launch(Dispatchers.IO) {
                        DatabaseManager.recordListeningEvent(tracked, toFlush)
                        _monthlyListeningStats.value = DatabaseManager.getMonthlyListeningStats()
                    }
                }
                activeListeningSong = current
                activeListeningAccumulatedMs = 0L
            }
            lastListeningTickElapsedMs = if (playing) nowElapsed else 0L

            if (current?.isEpisode == true && playing && nowElapsed - lastSavedEpisodeProgressAtMs > 5_000L) {
                lastSavedEpisodeProgressAtMs = nowElapsed
                val dur = if (duration > 0L) duration else _durationMs.value
                viewModelScope.launch(Dispatchers.IO) {
                    DatabaseManager.saveEpisodeProgress(current.id, progress, dur)
                }
            }

            _isPlaying.value = playing
            _progressMs.value = progress
            if (duration > 0) {
                _durationMs.value = duration
            }
            _isTrackLoading.value = loading
            baseProgressMs = progress
            lastProgressUpdateTime = nowElapsed
        }

        // Configure auto-advance when a track ends
        PlaybackManager.setOnTrackEndedListener {
            playNext()
        }

        // Wire notification button callbacks to ViewModel actions
        PlaybackManager.setOnNextRequestedListener { playNext() }
        PlaybackManager.setOnPrevRequestedListener { playPrevious() }

        // Automatically fetch lyrics whenever the current track changes
        viewModelScope.launch {
            _currentTrack.collect { song ->
                if (song != null) {
                    loadLyrics(song)
                } else {
                    _lyricsState.value = LyricsUiState.Idle
                }
            }
        }

        // Setup debounced search suggestion flow
        setupSearchDebounce()
    }

    private var activeSuggestionJob: Job? = null
    private var lastSearchedQuery: String = ""

    private fun setupSearchDebounce() {
        viewModelScope.launch {
            _searchQuery
                .collect { query ->
                    val q = query.trim()
                    if (q.length >= 2) {
                        if (!_hasSubmittedSearch.value) {
                            activeSuggestionJob?.cancel()
                            activeSuggestionJob = viewModelScope.launch {
                                delay(150)
                                repository.getSuggestions(q).onSuccess { suggestions ->
                                    if (_searchQuery.value.trim() == q && !_hasSubmittedSearch.value) {
                                        _searchSuggestions.value = suggestions
                                    }
                                }.onFailure {
                                    Timber.e(it, "Failed to get suggestions")
                                }
                            }
                        }
                    } else {
                        activeSuggestionJob?.cancel()
                        _searchSuggestions.value = emptyList()
                        _searchResults.value = emptyList()
                        lastSearchedQuery = ""
                    }
                }
        }
    }

    fun selectTab(tab: String) {
        _activeTab.value = tab
    }

    fun selectLibraryCategory(category: String?) {
        _activeLibraryCategory.value = category
    }

    fun selectPlaylist(playlist: Playlist?) {
        _selectedPlaylist.value = playlist
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isEmpty() || query.trim() != lastSearchedQuery) {
            _searchFilter.value = SearchFilterType.ALL
            _hasSubmittedSearch.value = false
            _searchSummary.value = null
            _searchResults.value = emptyList()
            _perFilterResults.value = emptyMap()
            _filteredSearchItems.value = emptyList()
            _loadingFilters.value = emptySet()
            filterJobs.values.forEach { it.cancel() }
            filterJobs.clear()
        }
        if (query.isEmpty()) {
            activeSuggestionJob?.cancel()
            _searchSuggestions.value = emptyList()
            lastSearchedQuery = ""
        }
    }

    fun setSearchFilter(filter: SearchFilterType) {
        if (_searchFilter.value != filter) {
            _searchFilter.value = filter
        }
        val currentQuery = _searchQuery.value.trim()
        if (_hasSubmittedSearch.value && currentQuery.isNotBlank()) {
            ensureFilterLoaded(filter, currentQuery)
        }
    }

    fun performSearch(query: String, saveToHistory: Boolean = true) {
        val q = query.trim()
        if (q.isBlank()) return

        activeSuggestionJob?.cancel()
        if (_searchQuery.value != q) {
            _searchQuery.value = q
        }
        _searchSuggestions.value = emptyList()
        _searchFilter.value = SearchFilterType.ALL
        _hasSubmittedSearch.value = true

        if (lastSearchedQuery != q) {
            lastSearchedQuery = q
            _searchSummary.value = null
            _searchResults.value = emptyList()
            _perFilterResults.value = emptyMap()
            _filteredSearchItems.value = emptyList()
            _loadingFilters.value = emptySet()
            filterJobs.values.forEach { it.cancel() }
            filterJobs.clear()
        }

        if (saveToHistory) {
            viewModelScope.launch(Dispatchers.IO) {
                DatabaseManager.addSearchHistory(q)
                _searchHistory.value = DatabaseManager.getSearchHistory()
            }
        }

        ensureFilterLoaded(SearchFilterType.ALL, q)
        ensureFilterLoaded(SearchFilterType.SONGS, q)
    }

    fun performVoiceOrSongSearch(spokenQuery: String) {
        val q = spokenQuery.trim()
        if (q.isBlank()) return

        performSearch(q, saveToHistory = false)
        viewModelScope.launch {
            // Wait briefly for ALL or SONGS results for this query to resolve, then save the first matched song title
            val deadline = System.currentTimeMillis() + 8000L
            while (System.currentTimeMillis() < deadline && lastSearchedQuery == q) {
                val firstFromSummary = _searchSummary.value?.summaries
                    ?.flatMap { it.items }
                    ?.firstOrNull { it is SongItem || it is com.metrolist.innertube.models.EpisodeItem }
                    ?.title
                val firstFromSongs = _searchResults.value.firstOrNull()?.title
                val matchedTitle = firstFromSummary ?: firstFromSongs
                if (!matchedTitle.isNullOrBlank()) {
                    withContext(Dispatchers.IO) {
                        DatabaseManager.addSearchHistory(matchedTitle)
                        _searchHistory.value = DatabaseManager.getSearchHistory()
                    }
                    break
                }
                if (!_loadingFilters.value.contains(SearchFilterType.ALL) &&
                    !_loadingFilters.value.contains(SearchFilterType.SONGS) &&
                    _searchSummary.value != null
                ) {
                    break
                }
                delay(150)
            }
        }
    }

    fun ensureFilterLoaded(filter: SearchFilterType, queryOverride: String? = null) {
        val q = (queryOverride ?: _searchQuery.value).trim()
        if (q.isBlank() || !_hasSubmittedSearch.value) return
        if (lastSearchedQuery != q) return

        val alreadyLoaded = when (filter) {
            SearchFilterType.ALL -> _searchSummary.value != null
            SearchFilterType.SONGS -> _searchResults.value.isNotEmpty() && _perFilterResults.value.containsKey(SearchFilterType.SONGS)
            else -> _perFilterResults.value.containsKey(filter)
        }
        if (alreadyLoaded || _loadingFilters.value.contains(filter)) return

        filterJobs[filter]?.cancel()
        _loadingFilters.value = _loadingFilters.value + filter
        if (filter == _searchFilter.value) {
            _isSearching.value = true
        }

        filterJobs[filter] = viewModelScope.launch {
            try {
                when (filter) {
                    SearchFilterType.ALL -> {
                        repository.searchSummary(q).onSuccess { summary ->
                            if (lastSearchedQuery == q) {
                                _searchSummary.value = summary
                                val songs = summary.summaries.flatMap { it.items }
                                    .filterIsInstance<com.metrolist.innertube.models.SongItem>()
                                    .map { it.toSnitifySong() }
                                if (_searchResults.value.isEmpty()) {
                                    _searchResults.value = songs
                                }
                            }
                        }.onFailure {
                            Timber.e(it, "Search summary failed for: $q")
                        }
                    }
                    SearchFilterType.SONGS -> {
                        repository.searchSongs(q).onSuccess { songs ->
                            if (lastSearchedQuery == q) {
                                _searchResults.value = songs
                                _perFilterResults.value = _perFilterResults.value + (SearchFilterType.SONGS to emptyList())
                            }
                        }.onFailure {
                            Timber.e(it, "Song search failed for: $q")
                        }
                    }
                    SearchFilterType.ARTISTS -> {
                        repository.searchItems(q, YouTube.SearchFilter.FILTER_ARTIST).onSuccess { items ->
                            if (lastSearchedQuery == q) {
                                _perFilterResults.value = _perFilterResults.value + (SearchFilterType.ARTISTS to items)
                                if (_searchFilter.value == filter) _filteredSearchItems.value = items
                            }
                        }.onFailure { Timber.e(it, "Artist search failed for: $q") }
                    }
                    SearchFilterType.ALBUMS -> {
                        repository.searchItems(q, YouTube.SearchFilter.FILTER_ALBUM).onSuccess { items ->
                            if (lastSearchedQuery == q) {
                                _perFilterResults.value = _perFilterResults.value + (SearchFilterType.ALBUMS to items)
                                if (_searchFilter.value == filter) _filteredSearchItems.value = items
                            }
                        }.onFailure { Timber.e(it, "Album search failed for: $q") }
                    }
                    SearchFilterType.PLAYLISTS -> {
                        repository.searchItems(q, YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST).onSuccess { items ->
                            if (lastSearchedQuery == q) {
                                _perFilterResults.value = _perFilterResults.value + (SearchFilterType.PLAYLISTS to items)
                                if (_searchFilter.value == filter) _filteredSearchItems.value = items
                            }
                        }.onFailure { Timber.e(it, "Playlist search failed for: $q") }
                    }
                    SearchFilterType.PODCASTS -> {
                        repository.searchItems(q, YouTube.SearchFilter.FILTER_PODCAST).onSuccess { items ->
                            if (lastSearchedQuery == q) {
                                _perFilterResults.value = _perFilterResults.value + (SearchFilterType.PODCASTS to items)
                                if (_searchFilter.value == filter) _filteredSearchItems.value = items
                            }
                        }.onFailure { Timber.e(it, "Podcast search failed for: $q") }
                    }
                }
            } finally {
                _loadingFilters.value = _loadingFilters.value - filter
                if (filter == _searchFilter.value) {
                    _isSearching.value = false
                }
            }
        }
    }

    fun resolveMissingPlaylistCovers(playlistId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val songs = DatabaseManager.getPlaylistSongs(playlistId)
            val songsToResolve = songs.filter { song ->
                song.coverUrl.isBlank() ||
                song.coverUrl == "defaultthumbnail" ||
                song.coverUrl == "null" ||
                song.id.startsWith("import") ||
                song.id.contains("spotify")
            }
            if (songsToResolve.isEmpty()) return@launch

            // 3-Worker Bounded Chunking: process 3 songs at a time to prevent socket/memory exhaustion & UI thrashing
            songsToResolve.chunked(3).forEach { chunk ->
                var chunkUpdated = false
                coroutineScope {
                    chunk.map { song ->
                        async {
                            val searchQuery = "${song.title} ${song.artist}".trim()
                            if (searchQuery.isBlank()) return@async
                            try {
                                val searchRes = com.metrolist.innertube.YouTube.search(
                                    searchQuery,
                                    com.metrolist.innertube.YouTube.SearchFilter.FILTER_SONG
                                ).getOrNull()
                                val matchedSong = searchRes?.items
                                    ?.filterIsInstance<com.metrolist.innertube.models.SongItem>()
                                    ?.firstOrNull()
                                if (matchedSong != null) {
                                    val realCover = matchedSong.thumbnail ?: ""
                                    if (realCover.isNotEmpty()) {
                                        DatabaseManager.updateImportedSongIdAndCover(
                                            song.id, matchedSong.id, realCover
                                        )
                                        chunkUpdated = true
                                    }
                                }
                            } catch (e: Throwable) {
                                Timber.e(e, "Error resolving cover for: ${song.title}")
                            }
                        }
                    }.forEach { it.await() }
                }
                if (chunkUpdated) {
                    triggerPlaylistUpdate()
                }
            }
        }
    }

    fun resolveMissingFavoritesCovers() {
        viewModelScope.launch(Dispatchers.IO) {
            val songs = DatabaseManager.getAllFavorites()
            val songsToResolve = songs.filter { song ->
                song.coverUrl.isBlank() ||
                song.coverUrl == "defaultthumbnail" ||
                song.coverUrl == "null" ||
                song.id.startsWith("import") ||
                song.id.contains("spotify")
            }
            if (songsToResolve.isEmpty()) return@launch

            songsToResolve.chunked(3).forEach { chunk ->
                var chunkUpdated = false
                coroutineScope {
                    chunk.map { song ->
                        async {
                            val searchQuery = "${song.title} ${song.artist}".trim()
                            if (searchQuery.isBlank()) return@async
                            try {
                                val searchRes = com.metrolist.innertube.YouTube.search(
                                    searchQuery,
                                    com.metrolist.innertube.YouTube.SearchFilter.FILTER_SONG
                                ).getOrNull()
                                val matchedSong = searchRes?.items
                                    ?.filterIsInstance<com.metrolist.innertube.models.SongItem>()
                                    ?.firstOrNull()
                                if (matchedSong != null) {
                                    val realCover = matchedSong.thumbnail ?: ""
                                    if (realCover.isNotEmpty()) {
                                        DatabaseManager.updateFavoriteCover(
                                            song.id, matchedSong.id, realCover
                                        )
                                        chunkUpdated = true
                                    }
                                }
                            } catch (e: Throwable) {
                                Timber.e(e, "Error resolving favorite cover for: ${song.title}")
                            }
                        }
                    }.forEach { it.await() }
                }
                if (chunkUpdated) {
                    refreshFavorites()
                }
            }
        }
    }

    fun startImportToFavorites(songs: List<Song>, onComplete: ((added: Int, skipped: Int) -> Unit)? = null) {
        importJob?.cancel()
        importJob = viewModelScope.launch(Dispatchers.IO) {
            val total = songs.size
            var isCancelledFlag = false

            _importProgressState.value = ImportProgressState(
                destinationName = "Favorites",
                totalSongs = total,
                currentCount = 0,
                currentSongTitle = "",
                currentSongArtist = ""
            )

            val (added, skipped) = BackupRestoreManager.importParsedSongsToFavorites(
                songs = songs,
                onProgress = { current, totalCount, song ->
                    _importProgressState.value = ImportProgressState(
                        destinationName = "Favorites",
                        totalSongs = totalCount,
                        currentCount = current,
                        currentSongTitle = song.title,
                        currentSongArtist = song.artist
                    )
                },
                isCancelled = { isCancelledFlag }
            )

            _importProgressState.value = null
            refreshFavorites()
            if (onComplete != null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    onComplete.invoke(added, skipped)
                }
            }
        }
    }

    fun startImportToPlaylist(playlistName: String, songs: List<Song>, onComplete: ((result: BackupRestoreManager.PlaylistImportResult) -> Unit)? = null) {
        importJob?.cancel()
        importJob = viewModelScope.launch(Dispatchers.IO) {
            val total = songs.size
            var isCancelledFlag = false

            _importProgressState.value = ImportProgressState(
                destinationName = playlistName.ifBlank { "Imported Playlist" },
                totalSongs = total,
                currentCount = 0,
                currentSongTitle = "",
                currentSongArtist = ""
            )

            val res = BackupRestoreManager.importParsedSongsToPlaylist(
                playlistName = playlistName,
                songs = songs,
                onProgress = { current, totalCount, song ->
                    _importProgressState.value = ImportProgressState(
                        destinationName = playlistName.ifBlank { "Imported Playlist" },
                        totalSongs = totalCount,
                        currentCount = current,
                        currentSongTitle = song.title,
                        currentSongArtist = song.artist
                    )
                },
                isCancelled = { isCancelledFlag }
            )

            _importProgressState.value = null
            refreshPlaylists()
            if (onComplete != null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    onComplete.invoke(res)
                }
            }
        }
    }

    fun cancelImport() {
        importJob?.cancel()
        importJob = null
        _importProgressState.value = null
        refreshFavorites()
        refreshPlaylists()
    }

    fun loadSearchHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            _searchHistory.value = DatabaseManager.getSearchHistory()
        }
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch(Dispatchers.IO) {
            DatabaseManager.removeSearchHistory(query)
            _searchHistory.value = DatabaseManager.getSearchHistory()
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            DatabaseManager.clearSearchHistory()
            _searchHistory.value = emptyList()
        }
    }
    private fun playTrackHelper(song: Song) {
        val highResSong = song.withHighResCover()
        _currentTrack.value = highResSong

        val initialDurationMs = (highResSong.duration * 1000L).coerceAtLeast(0L)
        _durationMs.value = initialDurationMs
        _progressMs.value = 0L
        _isTrackLoading.value = true
        _isPlaying.value = true
        baseProgressMs = 0L
        lastProgressUpdateTime = SystemClock.elapsedRealtime()

        // Upgrade in local SQLite storage (favorites, playlist_songs, recently_played, downloads)
        viewModelScope.launch(Dispatchers.IO) {
            if (highResSong.coverUrl != song.coverUrl) {
                DatabaseManager.updateSongCoverEverywhere(highResSong.id, highResSong.coverUrl)
            }
        }

        val currentQueue = _queue.value
        val currentIndex = currentQueue.indexOfFirst { it.id == highResSong.id }.coerceAtLeast(0)
        if (currentQueue.isNotEmpty()) {
            PlaybackManager.updateQueue(context, currentQueue, currentIndex)
        }

        val mediaStoreContentUri = highResSong.id.toLongOrNull()?.let {
            android.content.ContentUris.withAppendedId(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, it).toString()
        }

        val localPath = when {
            highResSong.id.startsWith("content://") || highResSong.id.startsWith("/") -> highResSong.id
            (try { java.io.File(highResSong.id).exists() } catch (e: Exception) { false }) -> highResSong.id
            mediaStoreContentUri != null -> mediaStoreContentUri
            else -> null
        }
        val isOffline = localPath != null

        PlaybackManager.play(context, highResSong.id, localPath, highResSong.title, highResSong.artist, highResSong.coverUrl)

        if (highResSong.isEpisode) {
            viewModelScope.launch(Dispatchers.IO) {
                val saved = DatabaseManager.getEpisodeProgress(highResSong.id)
                if (saved != null && saved.positionMs > 5_000L && (saved.durationMs <= 0L || saved.positionMs < saved.durationMs - 10_000L)) {
                    withContext(Dispatchers.Main) {
                        PlaybackManager.setPendingSeek(saved.positionMs)
                        _progressMs.value = saved.positionMs
                    }
                }
            }
        }

        // Pre-fetch stream URL for the next song in the queue for smooth auto-play
        val nextIdx = currentQueue.indexOfFirst { it.id == highResSong.id }
        if (nextIdx != -1 && nextIdx + 1 < currentQueue.size) {
            val nextTrack = currentQueue[nextIdx + 1]
            PlaybackManager.prefetchNextStreamUrl(context, nextTrack.id)
        }
    }

    private val _isFromRecentlyPlayedQueue = MutableStateFlow(false)

    fun playSong(
        song: Song,
        isFromRecentlyPlayed: Boolean = false,
        sourceHeader: String? = null,
        sourceTitle: String? = null
    ) {
        activeHomeSectionType = null
        activeHomeShelfIndex = -1
        if (sourceHeader != null && sourceTitle != null) {
            _playbackSourceInfo.value = PlaybackSourceInfo(sourceHeader, sourceTitle)
        } else if (_playbackSourceInfo.value.title.isBlank()) {
            val fallbackTitle = if (song.album.isNotBlank() && song.album != "null") song.album else song.artist
            val fallbackHeader = if (song.album.isNotBlank() && song.album != "null") "PLAYING FROM ALBUM" else "PLAYING FROM ARTIST"
            _playbackSourceInfo.value = PlaybackSourceInfo(fallbackHeader, fallbackTitle)
        }
        _isFromRecentlyPlayedQueue.value = isFromRecentlyPlayed
        _transitionType.value = TrackTransitionType.NONE
        val highResSong = song.withHighResCover()
        if (_currentTrack.value?.id == highResSong.id) {
            triggerMaximizePlayer()
            return
        }
        _currentTrack.value = highResSong
        if (!_queue.value.any { it.id == highResSong.id }) {
            _queue.value = _queue.value + highResSong
        }
        playTrackHelper(highResSong)
        triggerMaximizePlayer()
        // Update MediaStyle notification with track info
        PlaybackManager.updateNotificationMetadata(
            title = highResSong.title,
            artist = highResSong.artist,
            artUrl = highResSong.coverUrl
        )
        // Persist to SQLite history and update Flow if not played from Recently Played screen
        if (!isFromRecentlyPlayed) {
            viewModelScope.launch(Dispatchers.IO) {
                DatabaseManager.addRecentlyPlayed(highResSong)
                refreshRecentlyPlayed()
            }
        }
    }

    fun playFromHomeSection(
        song: Song,
        sectionType: HomeSectionType,
        sectionSongs: List<Song>,
        shelfIndex: Int = -1,
        sourceTitle: String
    ) {
        activeHomeSectionType = sectionType
        activeHomeShelfIndex = shelfIndex
        playSongFromList(
            song = song,
            list = sectionSongs,
            isFromRecentlyPlayed = (sectionType == HomeSectionType.JUMP_BACK_IN),
            sourceHeader = "PLAYING FROM HOME",
            sourceTitle = sourceTitle,
            isFromHomeSectionCall = true
        )
    }

    fun playSongFromList(
        song: Song,
        list: List<Song>,
        isFromRecentlyPlayed: Boolean = false,
        sourceHeader: String? = null,
        sourceTitle: String? = null,
        isFromHomeSectionCall: Boolean = false
    ) {
        if (!isFromHomeSectionCall) {
            activeHomeSectionType = null
            activeHomeShelfIndex = -1
        }
        if (sourceHeader != null && sourceTitle != null) {
            _playbackSourceInfo.value = PlaybackSourceInfo(sourceHeader, sourceTitle)
        } else if (_playbackSourceInfo.value.title.isBlank()) {
            val fallbackTitle = if (song.album.isNotBlank() && song.album != "null") song.album else song.artist
            val fallbackHeader = if (song.album.isNotBlank() && song.album != "null") "PLAYING FROM ALBUM" else "PLAYING FROM ARTIST"
            _playbackSourceInfo.value = PlaybackSourceInfo(fallbackHeader, fallbackTitle)
        }
        _isFromRecentlyPlayedQueue.value = isFromRecentlyPlayed
        _transitionType.value = TrackTransitionType.NONE
        val highResSong = song.withHighResCover()
        if (list.isNotEmpty()) {
            _queue.value = list
        }
        if (_currentTrack.value?.id == highResSong.id) {
            triggerMaximizePlayer()
            return
        }
        _currentTrack.value = highResSong
        playTrackHelper(highResSong)
        triggerMaximizePlayer()
        // Update MediaStyle notification with track info
        PlaybackManager.updateNotificationMetadata(
            title = highResSong.title,
            artist = highResSong.artist,
            artUrl = highResSong.coverUrl
        )
        
        if (!isFromRecentlyPlayed) {
            viewModelScope.launch(Dispatchers.IO) {
                DatabaseManager.addRecentlyPlayed(highResSong)
                refreshRecentlyPlayed()
            }
        }
    }

    fun togglePlay() {
        val song = _currentTrack.value ?: return
        if (_isPlaying.value || _isTrackLoading.value) {
            PlaybackManager.pause()
            _isPlaying.value = false
            _isTrackLoading.value = false
        } else {
            // Check if player has loaded media; rely on PlaybackManager state callbacks instead of forcing _isPlaying = true
            if (PlaybackManager.hasPlayableMedia()) {
                PlaybackManager.resume()
            } else {
                PlaybackManager.setPendingSeek(_progressMs.value)
                playTrackHelper(song)
            }
        }
    }

    fun stopPlaybackAndClear() {
        PlaybackManager.stopPlaybackAndService()
        _currentTrack.value = null
        _isPlaying.value = false
    }

    fun playNext(forceNext: Boolean = false) {
        _transitionType.value = TrackTransitionType.SLIDE_NEXT
        val current = _currentTrack.value
        
        // 1. Check user manual queue ("Add to queue") - top priority!
        if (_userManualQueue.value.isNotEmpty()) {
            val manualTrack = _userManualQueue.value.first().withHighResCover()
            _userManualQueue.value = _userManualQueue.value.drop(1)
            _currentTrack.value = manualTrack
            playTrackHelper(manualTrack)
            PlaybackManager.updateNotificationMetadata(
                title = manualTrack.title,
                artist = manualTrack.artist,
                artUrl = manualTrack.coverUrl
            )
            viewModelScope.launch(Dispatchers.IO) {
                DatabaseManager.addRecentlyPlayed(manualTrack)
                refreshRecentlyPlayed()
            }
            return
        }

        var currentQueue = _queue.value

        if (currentQueue.isEmpty()) return

        val currentIndex = if (current != null) currentQueue.indexOfFirst { it.id == current.id } else -1

        // Sleep timer end of track
        if (_sleepTimerEndOfTrack.value && !forceNext) {
            _sleepTimerEndOfTrack.value = false
            PlaybackManager.pause()
            return
        }

        // Repeat mode active -> only loop automatically on track end, but skip to next when manually invoked (forceNext)
        if ((_repeatEnabled.value || _playbackMode.value == PlaybackMode.REPEAT_ONE) && current != null && !forceNext) {
            playTrackHelper(current)
            return
        }

        // Check if we reached the end of queue automatically
        val isAtEnd = currentIndex != -1 && currentIndex >= currentQueue.size - 1

        // Repeat all mode -> loop within current queue if not cascading
        if (_playbackMode.value == PlaybackMode.REPEAT_ALL && isAtEnd && !forceNext) {
            val firstSong = currentQueue.first().withHighResCover()
            _currentTrack.value = firstSong
            playTrackHelper(firstSong)
            return
        }

        // Continuous Cross-Section Cascading Playback Strategy for Home Screen
        val currentSection = activeHomeSectionType
        if (isAtEnd && currentSection != null) {
            val quickPicks = _recentlyPlayed.value.filter { song ->
                !song.id.startsWith("content://") &&
                        !song.id.startsWith("/") &&
                        song.id.toLongOrNull() == null &&
                        !(song.coverUrl.startsWith("/") && !song.coverUrl.endsWith(".jpg", ignoreCase = true) && !song.coverUrl.endsWith(".png", ignoreCase = true))
            }
            val currentShelves = _homeShelves.value

            var nextSectionType: HomeSectionType? = null
            var nextShelfIdx = -1
            var nextSongs: List<Song> = emptyList()
            var nextTitle = ""

            when (currentSection) {
                HomeSectionType.SHORTCUTS -> {
                    if (quickPicks.size > 6) {
                        nextSectionType = HomeSectionType.JUMP_BACK_IN
                        nextSongs = quickPicks.drop(6)
                        nextTitle = "Jump back in"
                    } else if (currentShelves.isNotEmpty()) {
                        nextSectionType = HomeSectionType.SHELF
                        nextShelfIdx = 0
                        nextSongs = currentShelves[0].songs
                        nextTitle = currentShelves[0].title
                    }
                }
                HomeSectionType.JUMP_BACK_IN -> {
                    if (currentShelves.isNotEmpty()) {
                        nextSectionType = HomeSectionType.SHELF
                        nextShelfIdx = 0
                        nextSongs = currentShelves[0].songs
                        nextTitle = currentShelves[0].title
                    }
                }
                HomeSectionType.SHELF -> {
                    val targetIdx = activeHomeShelfIndex + 1
                    if (targetIdx < currentShelves.size) {
                        nextSectionType = HomeSectionType.SHELF
                        nextShelfIdx = targetIdx
                        nextSongs = currentShelves[targetIdx].songs
                        nextTitle = currentShelves[targetIdx].title
                    } else {
                        // Cascaded through all shelves! Loop back to Shortcuts
                        nextSectionType = HomeSectionType.SHORTCUTS
                        nextSongs = if (quickPicks.isNotEmpty()) quickPicks.take(6) else _fallbackShortcuts.value.take(6)
                        nextTitle = if (quickPicks.isNotEmpty()) "Quick Picks" else "Recommended"
                    }
                }
            }

            if (nextSectionType != null && nextSongs.isNotEmpty()) {
                activeHomeSectionType = nextSectionType
                activeHomeShelfIndex = nextShelfIdx
                _playbackSourceInfo.value = PlaybackSourceInfo("PLAYING FROM HOME", nextTitle)
                _queue.value = nextSongs
                val candidate = if (nextSongs.first().id == current?.id && nextSongs.size > 1) {
                    nextSongs[1]
                } else {
                    nextSongs.first()
                }
                val nextSong = candidate.withHighResCover()
                _currentTrack.value = nextSong
                playTrackHelper(nextSong)
                PlaybackManager.updateNotificationMetadata(
                    title = nextSong.title,
                    artist = nextSong.artist,
                    artUrl = nextSong.coverUrl
                )
                if (nextSectionType != HomeSectionType.JUMP_BACK_IN) {
                    viewModelScope.launch(Dispatchers.IO) {
                        DatabaseManager.addRecentlyPlayed(nextSong)
                        refreshRecentlyPlayed()
                    }
                }
                return
            }
        }

        if (isAtEnd && !forceNext) {
            val prefs = context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE)
            val isAutoplayEnabled = prefs.getBoolean("playback_autoplay", false)

            if (!isAutoplayEnabled) {
                // Autoplay is OFF -> cleanly stop playback at the end of queue
                PlaybackManager.pause()
                PlaybackManager.seekTo(0)
                _isPlaying.value = false
                return
            } else {
                // Autoplay is ON -> fetch similar songs using YouTube Music next API
                val currentSongId = current?.id
                if (!currentSongId.isNullOrEmpty() && !currentSongId.startsWith("local_")) {
                    viewModelScope.launch(Dispatchers.IO) {
                        try {
                            val nextResult = YouTube.next(com.metrolist.innertube.models.WatchEndpoint(videoId = currentSongId)).getOrNull()
                            val similarSongs = nextResult?.items?.filter { it.id != currentSongId }?.map { item ->
                                Song(
                                    id = item.id,
                                    title = item.title,
                                    artist = item.artists.joinToString(", ") { it.name },
                                    album = item.album?.name ?: "Single",
                                    duration = item.duration ?: 0,
                                    coverUrl = item.thumbnail ?: ""
                                )
                            } ?: emptyList()

                            if (similarSongs.isNotEmpty()) {
                                withContext(Dispatchers.Main) {
                                    val updatedQueue = _queue.value + similarSongs
                                    _queue.value = updatedQueue
                                    val nextSong = similarSongs.first().withHighResCover()
                                    _currentTrack.value = nextSong
                                    playTrackHelper(nextSong)
                                    viewModelScope.launch(Dispatchers.IO) {
                                        DatabaseManager.addRecentlyPlayed(nextSong)
                                        refreshRecentlyPlayed()
                                    }
                                }
                                return@launch
                            }
                        } catch (e: Exception) {
                            Timber.e(e, "Autoplay failed to fetch similar songs")
                        }
                    }
                    return
                }
            }
        }

        // If queue has 1 or 0 songs, auto-populate queue from recommended/recent/device songs
        if (currentQueue.size <= 1) {
            val fallbackPool = (_recommendedSongs.value + _recentlyPlayed.value + _deviceSongs.value)
                .distinctBy { it.id }
                .filter { it.id != current?.id }
            if (fallbackPool.isNotEmpty()) {
                currentQueue = if (current != null) listOf(current) + fallbackPool else fallbackPool
                _queue.value = currentQueue
            }
        }

        val nextIndex = when {
            _shuffleEnabled.value -> {
                val candidates = currentQueue.indices.filter { it != currentIndex }
                if (candidates.isNotEmpty()) candidates.random() else 0
            }
            currentIndex != -1 -> (currentIndex + 1) % currentQueue.size
            else -> 0
        }

        val nextSong = currentQueue[nextIndex].withHighResCover()
        _currentTrack.value = nextSong
        playTrackHelper(nextSong)
        if (!_isFromRecentlyPlayedQueue.value) {
            viewModelScope.launch(Dispatchers.IO) {
                DatabaseManager.addRecentlyPlayed(nextSong)
                refreshRecentlyPlayed()
            }
        }
    }

    fun playPrevious(forcePrev: Boolean = false) {
        _transitionType.value = TrackTransitionType.SLIDE_PREV
        val current = _currentTrack.value
        var currentQueue = _queue.value
        if (currentQueue.size <= 1) {
            val fallbackPool = (_recommendedSongs.value + _recentlyPlayed.value + _deviceSongs.value)
                .distinctBy { it.id }
                .filter { it.id != current?.id }
            if (fallbackPool.isNotEmpty()) {
                currentQueue = if (current != null) listOf(current) + fallbackPool else fallbackPool
                _queue.value = currentQueue
            }
        }
        if (currentQueue.isEmpty()) return

        // If progress is > 3 seconds, restart the song instead of skipping back unless forced
        if (_progressMs.value > 3000 && !forcePrev) {
            PlaybackManager.seekTo(0)
            return
        }

        val currentIndex = if (current != null) currentQueue.indexOfFirst { it.id == current.id } else -1

        if (_repeatEnabled.value && current != null && !forcePrev) {
            playTrackHelper(current)
            return
        }

        val prevIndex = when {
            _shuffleEnabled.value -> {
                val candidates = currentQueue.indices.filter { it != currentIndex }
                if (candidates.isNotEmpty()) candidates.random() else 0
            }
            currentIndex != -1 -> if (currentIndex - 1 < 0) currentQueue.size - 1 else currentIndex - 1
            else -> 0
        }

        val prevSong = currentQueue[prevIndex].withHighResCover()
        _currentTrack.value = prevSong
        playTrackHelper(prevSong)
        if (!_isFromRecentlyPlayedQueue.value) {
            viewModelScope.launch(Dispatchers.IO) {
                DatabaseManager.addRecentlyPlayed(prevSong)
                refreshRecentlyPlayed()
            }
        }
    }

    /** Returns the track that would play on the next playNext() call, without modifying state. */
    fun peekNextTrack(): Song? {
        val current = _currentTrack.value
        val currentQueue = _queue.value
        if (currentQueue.isEmpty()) return null
        val currentIndex = if (current != null) currentQueue.indexOfFirst { it.id == current.id } else -1
        if (_shuffleEnabled.value) return null // Can't predict shuffle
        val nextIndex = if (currentIndex != -1) (currentIndex + 1) % currentQueue.size else 0
        return currentQueue[nextIndex]
    }

    /** Returns the track that would play on the next playPrevious() call, without modifying state. */
    fun peekPreviousTrack(): Song? {
        val current = _currentTrack.value
        val currentQueue = _queue.value
        if (currentQueue.isEmpty()) return null
        val currentIndex = if (current != null) currentQueue.indexOfFirst { it.id == current.id } else -1
        if (_shuffleEnabled.value) return null // Can't predict shuffle
        val prevIndex = if (currentIndex != -1) {
            if (currentIndex - 1 < 0) currentQueue.size - 1 else currentIndex - 1
        } else 0
        return currentQueue[prevIndex]
    }

    fun seekTo(progress: Float) {
        val songDuration = ((_currentTrack.value?.duration ?: 0) * 1000L).coerceAtLeast(0L)
        val duration = if (_durationMs.value > 0) _durationMs.value else songDuration
        if (duration > 0) {
            val seekPos = (progress * duration).toLong().coerceIn(0L, duration)
            seekToMs(seekPos)
        }
    }

    fun toggleShuffle(): Boolean {
        _shuffleEnabled.value = !_shuffleEnabled.value
        return _shuffleEnabled.value
    }

    fun toggleRepeat(): Boolean {
        _repeatEnabled.value = !_repeatEnabled.value
        return _repeatEnabled.value
    }

    fun cyclePlaybackMode(): PlaybackMode {
        val nextMode = when (_playbackMode.value) {
            PlaybackMode.NORMAL -> PlaybackMode.SHUFFLE
            PlaybackMode.SHUFFLE -> PlaybackMode.REPEAT_ALL
            PlaybackMode.REPEAT_ALL -> PlaybackMode.REPEAT_ONE
            PlaybackMode.REPEAT_ONE -> PlaybackMode.NORMAL
        }
        _playbackMode.value = nextMode
        _shuffleEnabled.value = (nextMode == PlaybackMode.SHUFFLE)
        _repeatEnabled.value = (nextMode == PlaybackMode.REPEAT_ALL || nextMode == PlaybackMode.REPEAT_ONE)
        return nextMode
    }

    fun setPlaybackSource(header: String, title: String) {
        _playbackSourceInfo.value = PlaybackSourceInfo(header, title)
    }

    fun setSleepTimer(minutes: Int) {
        cancelSleepTimer()
        _sleepTimerMinutesRemaining.value = minutes
        _sleepTimerEndOfTrack.value = false
        sleepTimerJob = viewModelScope.launch {
            var remaining = minutes
            while (remaining > 0) {
                kotlinx.coroutines.delay(60_000L)
                remaining--
                _sleepTimerMinutesRemaining.value = if (remaining > 0) remaining else null
            }
            PlaybackManager.pause()
            _sleepTimerMinutesRemaining.value = null
        }
    }

    fun setSleepTimerEndOfTrack() {
        cancelSleepTimer()
        _sleepTimerEndOfTrack.value = true
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerMinutesRemaining.value = null
        _sleepTimerEndOfTrack.value = false
    }

    fun toggleLike(song: Song) {
        val currentLiked = _likedTrackIds.value.toMutableSet()
        val isLiked = currentLiked.contains(song.id) || DatabaseManager.isFavorite(song.id)

        if (isLiked) {
            currentLiked.remove(song.id)
            DatabaseManager.removeFavorite(song.id)
        } else {
            currentLiked.add(song.id)
            DatabaseManager.addFavorite(
                id = song.id,
                title = song.title,
                artist = song.artist,
                album = song.album ?: "",
                duration = song.duration,
                coverUrl = song.coverUrl.ifBlank { (song.finalCover as? String) ?: "" }
            )
        }
        _likedTrackIds.value = currentLiked
        refreshFavorites()
    }

    fun toggleLikeSong(song: Song) {
        toggleLike(song)
    }

    fun toggleLike(songId: String, fallbackSong: Song? = null) {
        val currentLiked = _likedTrackIds.value.toMutableSet()
        val isLiked = currentLiked.contains(songId) || DatabaseManager.isFavorite(songId)
        
        if (isLiked) {
            currentLiked.remove(songId)
            DatabaseManager.removeFavorite(songId)
        } else {
            currentLiked.add(songId)
            val song = fallbackSong
                ?: _currentTrack.value?.takeIf { it.id == songId }
                ?: _queue.value.find { it.id == songId }
                ?: _searchResults.value.find { it.id == songId }
                ?: _recommendedSongs.value.find { it.id == songId }
                ?: _deviceSongs.value.find { it.id == songId }
                ?: _downloadedTracks.value.find { it.id == songId }
                ?: _favoriteTracks.value.find { it.id == songId }
                ?: _recentlyPlayed.value.find { it.id == songId }
                ?: run {
                    _playlists.value.firstNotNullOfOrNull { pl ->
                        DatabaseManager.getPlaylistSongs(pl.id).find { it.id == songId }
                    }
                }
            
            if (song != null) {
                DatabaseManager.addFavorite(
                    id = song.id,
                    title = song.title,
                    artist = song.artist,
                    album = song.album ?: "",
                    duration = song.duration,
                    coverUrl = song.coverUrl.ifBlank { (song.finalCover as? String) ?: "" }
                )
            }
        }
        _likedTrackIds.value = currentLiked
        refreshFavorites()
    }

    fun deleteLocalSong(song: Song): Boolean {
        return deleteLocalSongWithResult(song) is LocalDeleteResult.Deleted
    }

    fun deleteLocalSongWithResult(song: Song): LocalDeleteResult {
        return try {
            val contentUri = if (song.id.startsWith("content://")) {
                android.net.Uri.parse(song.id)
            } else {
                val numId = song.id.toLongOrNull()
                if (numId != null) {
                    android.content.ContentUris.withAppendedId(
                        android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, numId
                    )
                } else null
            }

            var deleted = false
            if (contentUri != null) {
                try {
                    val rows = context.contentResolver.delete(contentUri, null, null)
                    deleted = rows > 0
                } catch (e: SecurityException) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        val pendingIntent = android.provider.MediaStore.createDeleteRequest(
                            context.contentResolver,
                            listOf(contentUri)
                        )
                        return LocalDeleteResult.RequiresPermission(pendingIntent.intentSender)
                    }
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q &&
                        e is android.app.RecoverableSecurityException
                    ) {
                        return LocalDeleteResult.RequiresPermission(e.userAction.actionIntent.intentSender)
                    }
                    Timber.e(e, "MediaStore delete security exception for: ${song.id}")
                } catch (e: Exception) {
                    Timber.e(e, "MediaStore delete failed for: ${song.id}")
                }
            }

            if (!deleted && (song.id.startsWith("/") || song.id.startsWith("file://"))) {
                val path = song.id.removePrefix("file://")
                val f = java.io.File(path)
                if (f.exists()) {
                    deleted = f.delete()
                }
            }

            if (deleted) {
                finalizeLocalSongDeletion(song)
                LocalDeleteResult.Deleted
            } else {
                LocalDeleteResult.Failed
            }
        } catch (e: Exception) {
            Timber.e(e, "Error deleting local song: ${song.id}")
            LocalDeleteResult.Failed
        }
    }

    fun onLocalSongDeletePermissionGranted(song: Song) {
        finalizeLocalSongDeletion(song)
    }

    private fun finalizeLocalSongDeletion(song: Song) {
        DatabaseManager.removeFavorite(song.id)
        DatabaseManager.removeRecentlyPlayed(song.id)
        _likedTrackIds.value = _likedTrackIds.value - song.id
        _deviceSongs.value = _deviceSongs.value.filter { it.id != song.id }
        if (_currentTrack.value?.id == song.id) {
            stopPlaybackAndClear()
        }
        loadDeviceSongs()
        refreshFavorites()
        refreshRecentlyPlayed()
    }


    fun refreshDatabaseState() {
        refreshPlaylists()
        refreshDownloadedTracks()
        refreshFavorites()
        refreshRecentlyPlayed()
    }

    fun refreshAllData() {
        refreshPlaylists()
        refreshDownloadedTracks()
        refreshFavorites()
        refreshRecentlyPlayed()
    }

    fun refreshPlaylists() {
        val list = DatabaseManager.getAllPlaylists()
        if (list.isEmpty()) {
            val prefs = context.getSharedPreferences("snitify_prefs", Context.MODE_PRIVATE)
            val hasCreatedDefault = prefs.getBoolean("has_created_default_playlist", false)
            if (!hasCreatedDefault) {
                DatabaseManager.createPlaylist("My Playlist #1", null)
                prefs.edit().putBoolean("has_created_default_playlist", true).apply()
                _playlists.value = DatabaseManager.getAllPlaylists()
                return
            }
        }
        _playlists.value = list
    }

    fun refreshDownloadedTracks() {
        _downloadedTracks.value = DatabaseManager.getAllDownloads()
    }

    fun refreshFavorites() {
        val favorites = DatabaseManager.getAllFavorites()
        _favoriteTracks.value = favorites
        _likedTrackIds.value = favorites.map { it.id }.toSet()
    }

    fun refreshRecentlyPlayed() {
        _recentlyPlayed.value = DatabaseManager.getRecentlyPlayed()
    }

    fun loadDeviceSongs() {
        scanDeviceSongs()
    }

    fun playSongsList(songsList: List<Song>) {
        if (songsList.isEmpty()) return
        playSongFromList(songsList.first(), songsList)
    }

    fun addSongsToQueue(songsList: List<Song>) {
        val currentManual = _userManualQueue.value.toMutableList()
        songsList.forEach { song ->
            if (!currentManual.contains(song)) {
                currentManual.add(song)
            }
        }
        _userManualQueue.value = currentManual

        val currentQueue = _queue.value.toMutableList()
        val currIndex = _currentTrack.value?.let { currentQueue.indexOfFirst { song -> song.id == it.id } } ?: -1
        if (currIndex != -1 && currIndex + 1 <= currentQueue.size) {
            currentQueue.addAll(currIndex + 1, songsList.filter { !currentQueue.contains(it) })
        } else {
            songsList.forEach { song ->
                if (!currentQueue.contains(song)) {
                    currentQueue.add(song)
                }
            }
        }
        _queue.value = currentQueue
    }

    fun removeFromQueue(index: Int) {
        val currentQueue = _queue.value.toMutableList()
        if (index !in currentQueue.indices) return
        val removed = currentQueue.removeAt(index)
        _queue.value = currentQueue
        _userManualQueue.value = _userManualQueue.value.filterNot { it.id == removed.id }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val currentQueue = _queue.value.toMutableList()
        if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices) return
        val item = currentQueue.removeAt(fromIndex)
        currentQueue.add(toIndex, item)
        _queue.value = currentQueue
    }

    fun clearQueue() {
        val current = _currentTrack.value
        _userManualQueue.value = emptyList()
        _queue.value = if (current != null) listOf(current) else emptyList()
    }

    private var artistLoadJob: Job? = null
    private var albumLoadJob: Job? = null
    private var languageLoadJob: Job? = null
    private var remotePlaylistLoadJob: Job? = null

    fun loadArtistPage(browseIdOrName: String) {
        if (_loadedArtistKey.value == browseIdOrName && _artistPage.value != null && !_isLoadingArtist.value) return
        artistLoadJob?.cancel()
        _artistPage.value = null
        _loadedArtistKey.value = browseIdOrName
        _isLoadingArtist.value = true
        artistLoadJob = viewModelScope.launch {
            repository.getArtistPage(browseIdOrName).onSuccess { page ->
                _artistPage.value = page
            }.onFailure {
                Timber.e(it, "Failed to load artist page for $browseIdOrName")
            }
            _isLoadingArtist.value = false
        }
    }

    fun loadAlbumPage(browseId: String) {
        if (_loadedAlbumKey.value == browseId && _albumPage.value != null && !_isLoadingAlbum.value) return
        albumLoadJob?.cancel()
        _albumPage.value = null
        _loadedAlbumKey.value = browseId
        _isLoadingAlbum.value = true
        albumLoadJob = viewModelScope.launch {
            repository.getAlbumPage(browseId).onSuccess { page ->
                _albumPage.value = page
            }.onFailure {
                Timber.e(it, "Failed to load album page for $browseId")
            }
            _isLoadingAlbum.value = false
        }
    }

    fun loadLanguagePage(language: String) {
        if (_loadedLanguageKey.value == language && _languagePage.value != null && !_isLoadingLanguage.value) return
        languageLoadJob?.cancel()
        _languagePage.value = null
        _loadedLanguageKey.value = language
        _isLoadingLanguage.value = true
        languageLoadJob = viewModelScope.launch {
            repository.getLanguagePage(language).onSuccess { page ->
                _languagePage.value = page
            }.onFailure {
                Timber.e(it, "Failed to load language page for $language")
            }
            _isLoadingLanguage.value = false
        }
    }

    fun loadRemotePlaylistPage(playlistId: String) {
        if (_loadedRemotePlaylistKey.value == playlistId && _remotePlaylistPage.value != null && !_isLoadingRemotePlaylist.value) return
        remotePlaylistLoadJob?.cancel()
        _remotePlaylistPage.value = null
        _loadedRemotePlaylistKey.value = playlistId
        _isLoadingRemotePlaylist.value = true
        remotePlaylistLoadJob = viewModelScope.launch {
            repository.getRemotePlaylistPage(playlistId).onSuccess { page ->
                _remotePlaylistPage.value = page
            }.onFailure {
                Timber.e(it, "Failed to load remote playlist $playlistId")
            }
            _isLoadingRemotePlaylist.value = false
        }
    }

    private var topResultPlayJob: Job? = null

    fun playAlbumById(browseId: String, fallbackTitle: String) {
        topResultPlayJob?.cancel()
        topResultPlayJob = viewModelScope.launch {
            val cached = if (_loadedAlbumKey.value == browseId) _albumPage.value else null
            val page = cached ?: repository.getAlbumPage(browseId).getOrNull()
            val songs = page?.songs?.map { it.toSnitifySong() }.orEmpty()
            if (songs.isNotEmpty()) {
                playSongFromList(
                    songs.first(),
                    songs,
                    sourceHeader = "PLAYING ALBUM",
                    sourceTitle = page?.album?.title ?: fallbackTitle
                )
            }
        }
    }

    fun playRemotePlaylistById(playlistId: String, fallbackTitle: String) {
        topResultPlayJob?.cancel()
        topResultPlayJob = viewModelScope.launch {
            val cached = if (_loadedRemotePlaylistKey.value == playlistId) _remotePlaylistPage.value else null
            val page = cached ?: repository.getRemotePlaylistPage(playlistId).getOrNull()
            val songs = page?.songs?.map { it.toSnitifySong() }.orEmpty()
            if (songs.isNotEmpty()) {
                playSongFromList(
                    songs.first(),
                    songs,
                    sourceHeader = "PLAYING PLAYLIST",
                    sourceTitle = page?.playlist?.title ?: fallbackTitle
                )
            }
        }
    }

    fun playArtistById(browseId: String, artistName: String) {
        topResultPlayJob?.cancel()
        topResultPlayJob = viewModelScope.launch {
            val cached = if (_loadedArtistKey.value == browseId) _artistPage.value else null
            val page = cached ?: repository.getArtistPage(browseId).getOrNull()
            val songs = page?.sections
                ?.flatMap { it.items }
                ?.filterIsInstance<SongItem>()
                ?.distinctBy { it.id }
                ?.map { it.toSnitifySong() }
                .orEmpty()
            if (songs.isNotEmpty()) {
                playSongFromList(
                    songs.first(),
                    songs,
                    sourceHeader = "PLAYING ARTIST",
                    sourceTitle = page?.artist?.title ?: artistName
                )
            }
        }
    }

    fun playPodcastById(podcastId: String, fallbackTitle: String) {
        topResultPlayJob?.cancel()
        topResultPlayJob = viewModelScope.launch {
            val page = repository.getPodcastPage(podcastId).getOrNull()
            val episodes = page?.episodes?.map { it.toSnitifySong() }.orEmpty()
            if (episodes.isNotEmpty()) {
                playSongFromList(
                    episodes.first(),
                    episodes,
                    sourceHeader = "PLAYING PODCAST",
                    sourceTitle = page?.podcast?.title ?: fallbackTitle
                )
            }
        }
    }

    fun loadPodcastDiscover() {
        if (_podcastDiscoverSections.value.isNotEmpty()) return
        viewModelScope.launch {
            _isLoadingPodcastDiscover.value = true
            repository.getPodcastDiscover().onSuccess { sections ->
                _podcastDiscoverSections.value = sections
            }.onFailure {
                Timber.e(it, "Failed to load podcast discover")
            }
            refreshFollowedPodcasts()
            _isLoadingPodcastDiscover.value = false
        }
    }

    fun loadPodcastPage(podcastId: String) {
        viewModelScope.launch {
            _isLoadingPodcast.value = true
            _podcastPage.value = null
            repository.getPodcastPage(podcastId).onSuccess { page ->
                _podcastPage.value = page
            }.onFailure {
                Timber.e(it, "Failed to load podcast page for $podcastId")
            }
            refreshFollowedPodcasts()
            _isLoadingPodcast.value = false
        }
    }

    fun refreshFollowedPodcasts() {
        viewModelScope.launch(Dispatchers.IO) {
            _followedPodcasts.value = DatabaseManager.getFollowedPodcasts()
        }
    }

    fun toggleFollowPodcast(podcastId: String, title: String, author: String, thumbnail: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (DatabaseManager.isPodcastFollowed(podcastId)) {
                DatabaseManager.unfollowPodcast(podcastId)
            } else {
                DatabaseManager.followPodcast(podcastId, title, author, thumbnail)
            }
            _followedPodcasts.value = DatabaseManager.getFollowedPodcasts()
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = PlaybackManager.setPlaybackSpeed(speed)
    }

    fun cyclePlaybackSpeed() {
        val speeds = listOf(1.0f, 1.2f, 1.5f, 1.8f, 2.0f)
        val curr = _playbackSpeed.value
        val nextIdx = (speeds.indexOfFirst { kotlin.math.abs(it - curr) < 0.05f } + 1) % speeds.size
        setPlaybackSpeed(speeds[nextIdx])
    }

    fun skipRelative(deltaMs: Long) {
        PlaybackManager.skipRelative(deltaMs)
    }

    fun refreshListeningStats() {
        viewModelScope.launch(Dispatchers.IO) {
            _monthlyListeningStats.value = DatabaseManager.getMonthlyListeningStats()
        }
    }

    fun startRadioFromSong(song: Song, label: String? = null) {
        viewModelScope.launch {
            _isBuildingRadio.value = true
            _activeRadioSeed.value = label ?: "${song.title} Radio"
            repository.getRadioSongs(song.id).onSuccess { radioTracks ->
                val list = (listOf(song) + radioTracks).distinctBy { it.id }
                if (list.isNotEmpty()) {
                    playSongFromList(
                        song = list.first(),
                        list = list,
                        sourceHeader = "PLAYING RADIO",
                        sourceTitle = label ?: song.title
                    )
                }
            }.onFailure {
                Timber.e(it, "Failed to start radio from ${song.title}")
            }
            _isBuildingRadio.value = false
        }
    }

    fun startMoodRadio(moodQuery: String) {
        viewModelScope.launch {
            _isBuildingRadio.value = true
            _activeRadioSeed.value = moodQuery
            repository.searchSongs(moodQuery).onSuccess { songs ->
                val seed = songs.firstOrNull()
                if (seed != null) {
                    val radio = repository.getRadioSongs(seed.id).getOrNull().orEmpty()
                    val combined = (listOf(seed) + radio + songs).distinctBy { it.id }
                    playSongFromList(
                        song = combined.first(),
                        list = combined,
                        sourceHeader = "MOOD RADIO",
                        sourceTitle = moodQuery
                    )
                }
            }.onFailure {
                Timber.e(it, "Failed to start mood radio for $moodQuery")
            }
            _isBuildingRadio.value = false
        }
    }

    fun removeFromRecentlyPlayed(song: Song) {
        viewModelScope.launch(Dispatchers.IO) {
            DatabaseManager.removeRecentlyPlayed(song.id)
            refreshRecentlyPlayed()
        }
    }

    fun dismissSongFromHome(song: Song, section: String) {
        if (section == "shortcuts" || section == "jump_back_in") {
            removeFromRecentlyPlayed(song)
        }
        _fallbackShortcuts.value = _fallbackShortcuts.value.filter { it.id != song.id }
        _homeShelves.value = _homeShelves.value.map { shelf ->
            shelf.copy(songs = shelf.songs.filter { it.id != song.id })
        }
    }

    fun createPlaylist(name: String, logoPath: String?): Boolean {
        val trimmed = name.trim()
        val exists = _playlists.value.any { it.name.trim().equals(trimmed, ignoreCase = true) }
        if (exists) {
            return false
        }
        DatabaseManager.createPlaylist(trimmed, logoPath)
        refreshPlaylists()
        return true
    }

    fun saveRemotePlaylistToLibrary(name: String, coverUrl: String?, songs: List<Song>): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val existing = _playlists.value.firstOrNull { it.name.trim().equals(trimmed, ignoreCase = true) }
        if (existing != null) return false
        DatabaseManager.createPlaylist(trimmed, coverUrl)
        refreshPlaylists()
        val created = _playlists.value.firstOrNull { it.name.trim().equals(trimmed, ignoreCase = true) }
        if (created != null) {
            songs.forEach { song ->
                DatabaseManager.addSongToPlaylist(
                    playlistId = created.id,
                    songId = song.id,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    duration = song.duration,
                    coverUrl = song.coverUrl
                )
            }
            refreshPlaylists()
        }
        return true
    }

    fun deletePlaylist(playlistId: Long) {
        DatabaseManager.deletePlaylist(playlistId)
        refreshPlaylists()
    }

    fun updatePlaylist(playlistId: Long, name: String, logoPath: String?) {
        DatabaseManager.updatePlaylist(playlistId, name, logoPath)
        refreshPlaylists()
    }

    fun savePlaylistCoverImage(uri: android.net.Uri): String? {
        return try {
            val dir = java.io.File(context.filesDir, "playlist_covers").also { it.mkdirs() }
            val file = java.io.File(dir, "cover_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                java.io.FileOutputStream(file).use { output ->
                    input.copyTo(output)
                }
            }
            file.absolutePath
        } catch (e: Exception) {
            Timber.e(e, "Failed to save playlist cover image")
            null
        }
    }

    fun playlistExists(name: String, excludeId: Long? = null): Boolean {
        return DatabaseManager.playlistExists(name, excludeId)
    }

    fun saveToPublicDownloads(song: Song): Boolean {
        return DownloadManager.saveToPublicDownloads(context, song)
    }

    fun saveToPublicDownloadsAsync(song: Song, onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val success = DownloadManager.saveToPublicDownloads(context, song)
            withContext(Dispatchers.Main) {
                onResult(success)
            }
        }
    }

    fun addSongToPlaylist(playlistId: Long, song: Song) {
        val coverToSave = song.coverUrl.ifBlank { (song.finalCover as? String) ?: "" }
        DatabaseManager.addSongToPlaylist(playlistId, song.id, song.title, song.artist, song.album, song.duration, coverToSave)
        triggerPlaylistUpdate()
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        DatabaseManager.removeSongFromPlaylist(playlistId, songId)
        triggerPlaylistUpdate()
    }

    fun getPlaylistSongs(playlistId: Long): List<Song> {
        return DatabaseManager.getPlaylistSongs(playlistId)
    }

    fun downloadTrack(song: Song) {
        DownloadManager.downloadTrack(context, song)
        _downloadBannerEvent.value = song
    }

    fun downloadAllTracks(songs: List<Song>): Int {
        val count = DownloadManager.downloadAll(context, songs)
        if (count > 0) {
            songs.firstOrNull { !it.isLocal && !it.id.startsWith("local_") }?.let {
                _downloadBannerEvent.value = it
            }
        }
        return count
    }

    fun cancelDownload(songId: String) {
        DownloadManager.cancelDownload(context, songId)
        refreshDownloadedTracks()
    }

    fun deleteDownloadedTrack(songId: String) {
        DownloadManager.deleteDownloadedTrack(context, songId)
        refreshDownloadedTracks()
    }

    fun scanDeviceSongs() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val list = repository.getDeviceMediaSongs(context)
                _deviceSongs.value = list
            } catch (e: Exception) {
                Timber.e(e, "scanDeviceSongs failed")
            }
        }
    }
    override fun onCleared() {
        super.onCleared()
        if (!PlaybackManager.isPlaying() && !PlaybackManager.hasPlayableMedia()) {
            PlaybackManager.release()
        }
    }
}
