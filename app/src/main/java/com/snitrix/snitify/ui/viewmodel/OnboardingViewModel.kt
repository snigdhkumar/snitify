package com.snitrix.snitify.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.ArtistItem
import com.snitrix.snitify.data.datastore.OnboardingDataStore
import com.snitrix.snitify.ui.component.SearchErrorState
import com.snitrix.snitify.utils.NetworkHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import timber.log.Timber

data class OnboardingArtist(
    val name: String,
    val imageUrl: String,
    val channelId: String = "",
    val category: String = ""
)

fun interleaveArtistsByLanguages(
    artists: List<OnboardingArtist>,
    orderedLanguages: List<String>
): List<OnboardingArtist> {
    if (orderedLanguages.isEmpty()) return artists

    // Group artists by each selected language in order
    val langGroups = orderedLanguages.map { lang ->
        artists.filter { it.category.equals(lang, ignoreCase = true) }.toMutableList()
    }

    val result = mutableListOf<OnboardingArtist>()
    val addedNames = mutableSetOf<String>()

    // Interleave / Round-Robin: 1 artist per selected language in order
    var anyAdded = true
    while (anyAdded) {
        anyAdded = false
        for (group in langGroups) {
            while (group.isNotEmpty()) {
                val artist = group.removeAt(0)
                if (addedNames.add(artist.name.lowercase().trim())) {
                    result.add(artist)
                    anyAdded = true
                    break
                }
            }
        }
    }

    // Append any remaining artists that did not match selected languages
    for (artist in artists) {
        if (addedNames.add(artist.name.lowercase().trim())) {
            result.add(artist)
        }
    }

    return result
}

@OptIn(FlowPreview::class)
class OnboardingViewModel(context: Context) : ViewModel() {

    private val appContext = context.applicationContext
    private val dataStore = OnboardingDataStore(context)
    private val artistPoolCacheManager = com.snitrix.snitify.data.repository.ArtistPoolCacheManager(context)

    private val _currentStep = MutableStateFlow(0)
    val currentStep: StateFlow<Int> = _currentStep.asStateFlow()

    private val _selectedLanguages = MutableStateFlow<Set<String>>(emptySet())
    val selectedLanguages: StateFlow<Set<String>> = _selectedLanguages.asStateFlow()

    private val _selectedLanguagesOrdered = MutableStateFlow<List<String>>(emptyList())
    val selectedLanguagesOrdered: StateFlow<List<String>> = _selectedLanguagesOrdered.asStateFlow()

    private val _selectedArtists = MutableStateFlow<Set<String>>(emptySet())
    val selectedArtists: StateFlow<Set<String>> = _selectedArtists.asStateFlow()

    private val _selectedArtistMap = MutableStateFlow<Map<String, String>>(emptyMap())
    val selectedArtistMap: StateFlow<Map<String, String>> = _selectedArtistMap.asStateFlow()

    // Chronologically ordered selected artists with metadata (placed at very top)
    private val _selectedArtistsOrdered = MutableStateFlow<List<OnboardingArtist>>(emptyList())
    val selectedArtistsOrdered: StateFlow<List<OnboardingArtist>> = _selectedArtistsOrdered.asStateFlow()

    private val _isOnboardingFinished = MutableStateFlow<Boolean?>(null)
    val isOnboardingFinished: StateFlow<Boolean?> = _isOnboardingFinished.asStateFlow()

    // Dynamic Artist Feed & Search State
    private val _artistSearchQuery = MutableStateFlow("")
    val artistSearchQuery: StateFlow<String> = _artistSearchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<OnboardingArtist>>(emptyList())
    val searchResults: StateFlow<List<OnboardingArtist>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _searchErrorState = MutableStateFlow(SearchErrorState.NONE)
    val searchErrorState: StateFlow<SearchErrorState> = _searchErrorState.asStateFlow()

    private val _suggestedArtists = MutableStateFlow<List<OnboardingArtist>>(emptyList())
    val suggestedArtists: StateFlow<List<OnboardingArtist>> = _suggestedArtists.asStateFlow()

    private val _isLoadingSuggestions = MutableStateFlow(false)
    val isLoadingSuggestions: StateFlow<Boolean> = _isLoadingSuggestions.asStateFlow()

    private val _activeLanguageFilter = MutableStateFlow("All")
    val activeLanguageFilter: StateFlow<String> = _activeLanguageFilter.asStateFlow()

    // Language Search State
    private val _languageSearchQuery = MutableStateFlow("")
    val languageSearchQuery: StateFlow<String> = _languageSearchQuery.asStateFlow()

    // In-Memory Cached Master Artist Pool
    private val cachedArtistPool = mutableListOf<OnboardingArtist>()

    private var searchJob: Job? = null

    companion object {
        val SEED_ARTISTS_BY_LANG: Map<String, List<String>> = mapOf(
            "Hindi" to listOf("Arijit Singh", "Shreya Ghoshal", "Pritam", "Sonu Nigam", "A. R. Rahman", "Badshah", "KK", "Neha Kakkar", "Sunidhi Chauhan", "Jubin Nautiyal", "Mohit Chauhan", "Atif Aslam"),
            "English" to listOf("Taylor Swift", "The Weeknd", "Ed Sheeran", "Billie Eilish", "Coldplay", "Drake", "Bruno Mars", "Dua Lipa", "Post Malone", "Imagine Dragons", "Eminem", "Ariana Grande"),
            "Punjabi" to listOf("Diljit Dosanjh", "Karan Aujla", "AP Dhillon", "Sidhu Moose Wala", "Shubh", "Amrinder Gill", "B Praak", "Guru Randhawa"),
            "Tamil" to listOf("Anirudh Ravichander", "A. R. Rahman", "Yuvan Shankar Raja", "Sid Sriram", "Harris Jayaraj", "D. Imman"),
            "Telugu" to listOf("Thaman S", "Devi Sri Prasad", "Sid Sriram", "Anurag Kulkarni", "Ram Miriyala", "Mangli"),
            "Bhojpuri" to listOf("Khesari Lal Yadav", "Pawan Singh", "Pramod Premi Yadav", "Shilpi Raj", "Arvind Akela Kallu"),
            "Bengali" to listOf("Anupam Roy", "Rupam Islam", "Arijit Singh", "Shreya Ghoshal", "Nachiketa Chakraborty"),
            "Marathi" to listOf("Ajay-Atul", "Swapnil Bandodkar", "Avadhoot Gupte", "Adarsh Shinde"),
            "Malayalam" to listOf("Sushin Shyam", "Hesham Abdul Wahab", "Jassie Gift", "K. S. Chithra"),
            "Kannada" to listOf("Vijay Prakash", "Sanjith Hegde", "Raghu Dixit", "Charan Raj"),
            "Gujarati" to listOf("Kinjal Dave", "Geeta Rabari", "Jignesh Kaviraj", "Aditya Gadhvi"),
            "Spanish" to listOf("Bad Bunny", "Rosalía", "J Balvin", "Shakira", "Karol G", "Maluma"),
            "K-Pop" to listOf("BTS", "BLACKPINK", "NewJeans", "Stray Kids", "TWICE", "SEVENTEEN")
        )
    }

    init {
        viewModelScope.launch {
            dataStore.isOnboardingCompleted.collect { completed ->
                if (!completed && _isOnboardingFinished.value == true) {
                    _currentStep.value = 0
                }
                _isOnboardingFinished.value = completed
            }
        }
        viewModelScope.launch {
            dataStore.selectedLanguages.collect { langs ->
                _selectedLanguages.value = langs
                _selectedLanguagesOrdered.value = langs.toList()
            }
        }
        viewModelScope.launch {
            dataStore.selectedArtists.collect { artists ->
                _selectedArtists.value = artists
                val currentOrdered = _selectedArtistsOrdered.value.toMutableList()
                currentOrdered.retainAll { artists.contains(it.name) }
                val currentNames = currentOrdered.map { it.name }.toSet()
                val map = _selectedArtistMap.value
                for (a in artists) {
                    if (!currentNames.contains(a)) {
                        currentOrdered.add(
                            OnboardingArtist(name = a, imageUrl = map[a] ?: "", category = "Selected")
                        )
                    }
                }
                _selectedArtistsOrdered.value = currentOrdered
            }
        }
        viewModelScope.launch {
            dataStore.artistImagesMap.collect { map ->
                _selectedArtistMap.value = map
                val currentOrdered = _selectedArtistsOrdered.value
                val updated = currentOrdered.map { artist ->
                    val img = map[artist.name]
                    if (!img.isNullOrBlank() && artist.imageUrl.isBlank()) {
                        artist.copy(imageUrl = img)
                    } else {
                        artist
                    }
                }
                _selectedArtistsOrdered.value = updated
            }
        }

        // Setup debounced artist search flow (350ms)
        setupArtistSearchDebounce()

        // Pre-warm default artist pool & thumbnails during early onboarding steps
        viewModelScope.launch(Dispatchers.IO) {
            val completed = runCatching {
                var done = false
                dataStore.isOnboardingCompleted.collect { value ->
                    done = value
                    throw CancellationException("Initial onboarding check complete")
                }
                done
            }.getOrDefault(false)
            if (!completed) {
                artistPoolCacheManager.getOrFetchArtistsForLanguages(listOf("Hindi", "English"))
            }
        }
    }

    @OptIn(FlowPreview::class)
    private fun setupArtistSearchDebounce() {
        viewModelScope.launch {
            _artistSearchQuery
                .debounce(350)
                .collect { query ->
                    val q = query.trim()
                    if (q.isNotBlank()) {
                        performArtistSearch(q)
                    } else {
                        _searchResults.value = emptyList()
                        _isSearching.value = false
                        _searchErrorState.value = SearchErrorState.NONE
                    }
                }
        }
    }

    fun onArtistSearchQueryChanged(query: String) {
        _artistSearchQuery.value = query
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            _searchErrorState.value = SearchErrorState.NONE
        } else {
            // Instantly filter known artists synchronously so UI NEVER flashes "not found"
            _isSearching.value = true
            _searchErrorState.value = SearchErrorState.NONE
            val localMatches = synchronized(cachedArtistPool) {
                cachedArtistPool.filter { it.name.contains(trimmed, ignoreCase = true) }
            }
            _searchResults.value = localMatches
        }
    }

    fun setArtistSearchQuery(query: String) = onArtistSearchQueryChanged(query)

    fun onLanguageSearchQueryChanged(query: String) {
        _languageSearchQuery.value = query
    }

    fun setLanguageSearchQuery(query: String) = onLanguageSearchQueryChanged(query)

    fun setLanguageFilter(filter: String) {
        _activeLanguageFilter.value = filter
        applyCurrentLanguageFilter()
    }

    fun setActiveLanguageFilter(filter: String) = setLanguageFilter(filter)

    private fun applyCurrentLanguageFilter() {
        val filter = _activeLanguageFilter.value
        val orderedLangs = _selectedLanguagesOrdered.value.ifEmpty { _selectedLanguages.value.toList() }
        synchronized(cachedArtistPool) {
            if (filter == "All") {
                _suggestedArtists.value = interleaveArtistsByLanguages(cachedArtistPool.toList(), orderedLangs)
            } else {
                _suggestedArtists.value = cachedArtistPool.filter {
                    it.category.equals(filter, ignoreCase = true)
                }
            }
        }
    }

    fun toggleLanguage(language: String) {
        val current = _selectedLanguages.value.toMutableSet()
        val currentOrdered = _selectedLanguagesOrdered.value.toMutableList()
        val added = if (current.contains(language)) {
            current.remove(language)
            currentOrdered.remove(language)
            false
        } else {
            current.add(language)
            currentOrdered.add(language)
            true
        }
        _selectedLanguages.value = current
        _selectedLanguagesOrdered.value = currentOrdered

        // Prefetch artists & thumbnails as soon as the user selects a language
        if (added) {
            viewModelScope.launch(Dispatchers.IO) {
                artistPoolCacheManager.getOrFetchArtistsForLanguages(listOf(language))
            }
        }
    }

    fun toggleArtist(artist: OnboardingArtist) {
        toggleArtist(artist.name, artist.imageUrl, artist.channelId)
    }

    fun toggleArtist(name: String, imageUrl: String = "", channelId: String = "") {
        val currentNames = _selectedArtists.value.toMutableSet()
        val currentMap = _selectedArtistMap.value.toMutableMap()
        val currentOrdered = _selectedArtistsOrdered.value.toMutableList()

        if (currentNames.contains(name)) {
            currentNames.remove(name)
            currentMap.remove(name)
            currentOrdered.removeAll { it.name.equals(name, ignoreCase = true) }
        } else {
            currentNames.add(name)
            val poolImg = synchronized(cachedArtistPool) {
                cachedArtistPool.firstOrNull { it.name.equals(name, ignoreCase = true) && it.imageUrl.isNotBlank() }?.imageUrl
            }
            val img = when {
                imageUrl.isNotBlank() -> imageUrl
                !poolImg.isNullOrBlank() -> poolImg
                else -> currentMap[name] ?: ""
            }
            if (img.isNotBlank()) {
                currentMap[name] = img
            }
            currentOrdered.removeAll { it.name.equals(name, ignoreCase = true) }
            currentOrdered.add(
                OnboardingArtist(
                    name = name,
                    imageUrl = img,
                    channelId = channelId,
                    category = "Selected"
                )
            )
        }
        _selectedArtists.value = currentNames
        _selectedArtistMap.value = currentMap
        _selectedArtistsOrdered.value = currentOrdered
    }

    fun retryArtistSearch() {
        val q = _artistSearchQuery.value.trim()
        if (q.isNotBlank()) {
            performArtistSearch(q)
        }
    }

    private fun performArtistSearch(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch(Dispatchers.IO) {
            _isSearching.value = true
            _searchErrorState.value = SearchErrorState.NONE

            // 1. Check if network is available
            if (!NetworkHelper.isNetworkAvailable(appContext)) {
                val localMatches = synchronized(cachedArtistPool) {
                    cachedArtistPool.filter { it.name.contains(query, ignoreCase = true) }
                }
                _searchResults.value = localMatches
                _isSearching.value = false
                if (localMatches.isEmpty()) {
                    _searchErrorState.value = SearchErrorState.NO_INTERNET
                }
                return@launch
            }

            // Launch a slow network warning timer (5 seconds)
            val slowNetworkJob = launch {
                delay(5000)
                if (_isSearching.value) {
                    _searchErrorState.value = SearchErrorState.SLOW_INTERNET
                }
            }

            try {
                val res = withTimeout(12000) {
                    YouTube.search(query, YouTube.SearchFilter.FILTER_ARTIST).getOrNull()
                }
                slowNetworkJob.cancel()

                val remoteArtists = res?.items?.filterIsInstance<ArtistItem>()?.map { item ->
                    OnboardingArtist(
                        name = item.title,
                        imageUrl = item.thumbnail ?: "",
                        channelId = item.id,
                        category = "Search"
                    )
                }?.distinctBy { it.name.lowercase().trim() } ?: emptyList()

                if (remoteArtists.isNotEmpty()) {
                    artistPoolCacheManager.saveArtists(remoteArtists)
                }

                val localMatches = synchronized(cachedArtistPool) {
                    cachedArtistPool.filter { it.name.contains(query, ignoreCase = true) }
                }
                val combined = (localMatches + remoteArtists).distinctBy { it.name.lowercase().trim() }

                _searchResults.value = combined
                _isSearching.value = false

                if (combined.isEmpty()) {
                    _searchErrorState.value = SearchErrorState.EMPTY_RESULTS
                } else {
                    _searchErrorState.value = SearchErrorState.NONE
                }
            } catch (e: CancellationException) {
                slowNetworkJob.cancel()
                throw e
            } catch (e: Throwable) {
                slowNetworkJob.cancel()
                Timber.e(e, "Error searching artists for query: $query")
                _isSearching.value = false

                val localMatches = synchronized(cachedArtistPool) {
                    cachedArtistPool.filter { it.name.contains(query, ignoreCase = true) }
                }
                _searchResults.value = localMatches

                if (localMatches.isEmpty()) {
                    if (NetworkHelper.isNetworkException(e) || !NetworkHelper.isNetworkAvailable(appContext)) {
                        _searchErrorState.value = SearchErrorState.NO_INTERNET
                    } else if (NetworkHelper.isTimeoutException(e)) {
                        _searchErrorState.value = SearchErrorState.SLOW_INTERNET
                    } else {
                        _searchErrorState.value = SearchErrorState.EMPTY_RESULTS
                    }
                } else {
                    _searchErrorState.value = SearchErrorState.NONE
                }
            }
        }
    }

    fun loadInitialArtistSuggestions() {
        val userLangs = _selectedLanguages.value.ifEmpty { setOf("Hindi", "English") }.toList()
        val fetchLangs = (userLangs + listOf("English", "Hindi")).distinct()

        // 1. Instant disk cache load (only imaged artists so grid never stalls on blank shimmers)
        val diskCache = artistPoolCacheManager.loadCache().filter { it.imageUrl.isNotBlank() }
        if (diskCache.isNotEmpty()) {
            synchronized(cachedArtistPool) {
                cachedArtistPool.clear()
                cachedArtistPool.addAll(diskCache)
            }
            _activeLanguageFilter.value = "All"
            applyCurrentLanguageFilter()
            artistPoolCacheManager.preloadThumbnails(diskCache)
        }

        // 2. Fetch any missing or sparse languages (< 8 imaged artists in cache)
        val isSparse = fetchLangs.any { lang ->
            diskCache.count { it.category.equals(lang, ignoreCase = true) } < 8
        }

        if (isSparse || diskCache.isEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                if (synchronized(cachedArtistPool) { cachedArtistPool.isEmpty() }) {
                    withContext(Dispatchers.Main) {
                        _isLoadingSuggestions.value = true
                    }
                }
                val updatedCache = artistPoolCacheManager.getOrFetchArtistsForLanguages(fetchLangs) { batch ->
                    val imagedBatch = batch.filter { it.imageUrl.isNotBlank() }
                    if (imagedBatch.isNotEmpty()) {
                        synchronized(cachedArtistPool) {
                            for (item in imagedBatch) {
                                val existingIdx = cachedArtistPool.indexOfFirst { it.name.equals(item.name, ignoreCase = true) }
                                if (existingIdx >= 0) {
                                    if (cachedArtistPool[existingIdx].imageUrl.isBlank()) {
                                        cachedArtistPool[existingIdx] = item
                                    }
                                } else {
                                    cachedArtistPool.add(item)
                                }
                            }
                        }
                        withContext(Dispatchers.Main) {
                            updateSelectedArtistImagesFromBatch(imagedBatch)
                            applyCurrentLanguageFilter()
                            _isLoadingSuggestions.value = false
                        }
                    }
                }
                val finalImaged = updatedCache.filter { it.imageUrl.isNotBlank() }
                if (finalImaged.isNotEmpty()) {
                    synchronized(cachedArtistPool) {
                        cachedArtistPool.clear()
                        cachedArtistPool.addAll(finalImaged)
                    }
                }
                withContext(Dispatchers.Main) {
                    updateSelectedArtistImagesFromBatch(finalImaged)
                    applyCurrentLanguageFilter()
                    _isLoadingSuggestions.value = false
                }
            }
        } else {
            _isLoadingSuggestions.value = false
        }
    }

    private fun updateSelectedArtistImagesFromBatch(batch: List<OnboardingArtist>) {
        if (batch.isEmpty() || _selectedArtists.value.isEmpty()) return
        val currentMap = _selectedArtistMap.value.toMutableMap()
        var mapChanged = false
        val updatedOrdered = _selectedArtistsOrdered.value.map { selected ->
            if (selected.imageUrl.isBlank()) {
                val match = batch.firstOrNull { it.name.equals(selected.name, ignoreCase = true) && it.imageUrl.isNotBlank() }
                if (match != null) {
                    currentMap[selected.name] = match.imageUrl
                    mapChanged = true
                    selected.copy(imageUrl = match.imageUrl, channelId = match.channelId)
                } else selected
            } else selected
        }
        if (mapChanged) {
            _selectedArtistMap.value = currentMap
            _selectedArtistsOrdered.value = updatedOrdered
        }
    }

    fun goToStep(step: Int) {
        if (step in 0..4) {
            _currentStep.value = step
        }
    }

    /**
     * Reads fresh synced DataStore values directly (avoiding stale Compose collectAsState())
     * so returning Google users skip UserProfileStep, LanguageStep, and ArtistStep cleanly.
     */
    fun resolvePostGoogleSignIn(onFinishImmediately: () -> Unit) {
        viewModelScope.launch {
            val langs = runCatching {
                var value: Set<String> = emptySet()
                dataStore.selectedLanguages.collect { v ->
                    value = v
                    throw CancellationException("Read complete")
                }
                value
            }.getOrDefault(_selectedLanguages.value)

            val artists = runCatching {
                var value: Set<String> = emptySet()
                dataStore.selectedArtists.collect { v ->
                    value = v
                    throw CancellationException("Read complete")
                }
                value
            }.getOrDefault(_selectedArtists.value)

            if (langs.isNotEmpty() || artists.isNotEmpty()) {
                _selectedLanguages.value = langs
                _selectedArtists.value = artists
                finishOnboarding()
                onFinishImmediately()
            } else {
                // Brand-new Google account: skip "What's your name?" since Google name is set
                goToStep(2)
            }
        }
    }

    fun nextStep() {
        val step = _currentStep.value
        if (step == 2 && _selectedLanguages.value.isEmpty()) {
            return
        }
        if (step == 3 && _selectedArtists.value.size < 3) {
            return
        }
        if (step < 4) {
            _currentStep.value = step + 1
        }
    }

    fun skipCurrentStep() {
        val step = _currentStep.value
        if (step == 2) {
            if (_selectedLanguages.value.isEmpty()) {
                val defaultLangs = listOf("English", "Hindi")
                _selectedLanguages.value = defaultLangs.toSet()
                _selectedLanguagesOrdered.value = defaultLangs
            }
            _currentStep.value = 3
        } else if (step == 3) {
            if (_selectedArtists.value.size < 3) {
                val defaults = listOf("Arijit Singh", "Taylor Swift", "KK", "Shreya Ghoshal")
                for (name in defaults) {
                    if (_selectedArtists.value.size < 3 && name !in _selectedArtists.value) {
                        toggleArtist(name, "", "")
                    }
                }
            }
            _currentStep.value = 4
        } else if (step < 4) {
            _currentStep.value = step + 1
        }
    }

    fun previousStep() {
        val step = _currentStep.value
        if (step == 2 && com.snitrix.snitify.data.sync.CloudSyncProvider.isSignedIn()) {
            _currentStep.value = 0
            return
        }
        if (step > 0) {
            _currentStep.value = step - 1
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            val langs = _selectedLanguages.value.ifEmpty { setOf("Hindi", "English") }
            val artists = _selectedArtists.value.ifEmpty { setOf("Arijit Singh", "Taylor Swift", "KK", "Shreya Ghoshal") }
            dataStore.savePreferences(langs, artists)
            // Persist any known images for default artists from cache
            val cached = artistPoolCacheManager.loadCache()
            for (artistName in artists) {
                val match = cached.firstOrNull { it.name.equals(artistName, ignoreCase = true) }
                if (match != null && match.imageUrl.isNotBlank()) {
                    dataStore.saveArtistImagePath(artistName, match.imageUrl)
                }
            }
            _selectedLanguages.value = langs
            _selectedArtists.value = artists
            _isOnboardingFinished.value = true
        }
    }

    fun finishOnboarding() {
        viewModelScope.launch {
            dataStore.savePreferences(_selectedLanguages.value, _selectedArtists.value)
            // Persist the image URLs for all chosen artists so the Home screen renders them
            val artistMap = _selectedArtistMap.value.toMutableMap()
            val cached = artistPoolCacheManager.loadCache()
            for (artistName in _selectedArtists.value) {
                if (artistMap[artistName].isNullOrBlank()) {
                    val match = cached.firstOrNull { it.name.equals(artistName, ignoreCase = true) && it.imageUrl.isNotBlank() }
                    if (match != null) {
                        artistMap[artistName] = match.imageUrl
                    }
                }
            }
            for ((name, imgUrl) in artistMap) {
                if (imgUrl.isNotBlank()) {
                    dataStore.saveArtistImagePath(name, imgUrl)
                }
            }
            _isOnboardingFinished.value = true
        }
    }
}
