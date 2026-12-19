package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ImagePreprocessor
import com.example.data.ai.PlantDiseaseAnalyzer
import com.example.data.ai.PreprocessedLeafResult
import com.example.data.catalog.PlantCatalogRepository
import com.example.data.local.UserPrefState
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.BackupSnapshot
import com.example.data.model.CommodityPriceItem
import com.example.data.model.DiagnosisOutput
import com.example.data.model.ForumPost
import com.example.data.model.ForumReply
import com.example.data.model.GardenBlock
import com.example.data.model.IndonesianCity
import com.example.data.model.ScanRecord
import com.example.data.model.UserProfile
import com.example.data.model.WeatherTelemetry
import com.example.data.network.TelemetryService
import com.example.data.repository.DaunSehatRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "DaunSehatViewModel"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface UiDataState<out T> {
    data object Loading : UiDataState<Nothing>
    data class Success<T>(val data: T) : UiDataState<T>
    data class Error(val message: String) : UiDataState<Nothing>
}

sealed interface ScanFlowState {
    data object Idle : ScanFlowState
    data object Preprocessing : ScanFlowState
    data class PreviewReady(
        val preprocessed: PreprocessedLeafResult,
        val roiFraction: Float
    ) : ScanFlowState
    data class Analyzing(
        val preprocessed: PreprocessedLeafResult,
        val statusMessage: String
    ) : ScanFlowState
    data class ResultReady(
        val preprocessed: PreprocessedLeafResult,
        val diagnosis: DiagnosisOutput,
        val savedRecordId: String?
    ) : ScanFlowState
    data class Error(
        val message: String,
        val preprocessed: PreprocessedLeafResult? = null
    ) : ScanFlowState
}

@OptIn(ExperimentalCoroutinesApi::class)
class DaunSehatViewModel(
    private val repository: DaunSehatRepository,
    private val prefsRepository: UserPreferencesRepository,
    private val telemetryService: TelemetryService,
    private val analyzer: PlantDiseaseAnalyzer,
    private val currentUserId: String,
    private val currentUserDisplayName: String
) : ViewModel() {

    val userPrefs: StateFlow<UserPrefState> = prefsRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UserPrefState()
        )

    private val _weatherState = MutableStateFlow<UiDataState<WeatherTelemetry>>(UiDataState.Loading)
    val weatherState: StateFlow<UiDataState<WeatherTelemetry>> = _weatherState.asStateFlow()

    private val _commodityPrices = MutableStateFlow<List<CommodityPriceItem>>(
        PlantCatalogRepository.getCommodityPricesForLocation(PlantCatalogRepository.defaultCity.fullName)
    )
    val commodityPrices: StateFlow<List<CommodityPriceItem>> = _commodityPrices.asStateFlow()

    private val _citySearchResults = MutableStateFlow<List<IndonesianCity>>(PlantCatalogRepository.indonesianCities)
    val citySearchResults: StateFlow<List<IndonesianCity>> = _citySearchResults.asStateFlow()

    private val _isDetectingLocation = MutableStateFlow(false)
    val isDetectingLocation: StateFlow<Boolean> = _isDetectingLocation.asStateFlow()

    private val _scanState = MutableStateFlow<ScanFlowState>(ScanFlowState.Idle)
    val scanState: StateFlow<ScanFlowState> = _scanState.asStateFlow()

    private val _selectedCropHint = MutableStateFlow("Deteksi Otomatis")
    val selectedCropHint: StateFlow<String> = _selectedCropHint.asStateFlow()

    private val _selectedBlockId = MutableStateFlow<String?>(null)
    val selectedBlockId: StateFlow<String?> = _selectedBlockId.asStateFlow()

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    private val _lastBackupJson = MutableStateFlow<String?>(null)
    val lastBackupJson: StateFlow<String?> = _lastBackupJson.asStateFlow()

    private val _selectedPostId = MutableStateFlow<String?>(null)
    val selectedPostId: StateFlow<String?> = _selectedPostId.asStateFlow()

    private val _isOnlineDetected = MutableStateFlow(telemetryService.isNetworkAvailable())
    val isOnlineDetected: StateFlow<Boolean> = _isOnlineDetected.asStateFlow()

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error, "observeUserProfile")
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null
        )

    // Combine Firestore realtime garden blocks with Room local cache for seamless offline support
    val gardenBlocks: StateFlow<List<GardenBlock>> = combine(
        repository.observeGardenBlocks(currentUserId).catch { error ->
            unwrapFirestoreError(error, "observeGardenBlocks")
            emit(emptyList())
        },
        repository.observeLocalBlocks(currentUserId)
    ) { remote, local ->
        if (remote.isNotEmpty()) remote else local
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList()
    )

    // Combine Firestore realtime scan history with Room local cache (including pending offline scans)
    val scanHistory: StateFlow<List<ScanRecord>> = combine(
        repository.observeScanHistory(currentUserId).catch { error ->
            unwrapFirestoreError(error, "observeScanHistory")
            emit(emptyList())
        },
        repository.observeLocalScans(currentUserId)
    ) { remote, local ->
        if (local.isNotEmpty() && remote.isEmpty()) local
        else {
            val remoteIds = remote.mapTo(HashSet()) { it.id }
            val unsyncedLocal = local.filter { it.id !in remoteIds }
            (unsyncedLocal + remote).sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList()
    )

    val forumPosts: StateFlow<UiDataState<List<ForumPost>>> = repository.observeForumPosts()
        .map<List<ForumPost>, UiDataState<List<ForumPost>>> { UiDataState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error, "observeForumPosts")
            emit(UiDataState.Error(root.message ?: "Gagal memuat forum konsultasi."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiDataState.Loading
        )

    val selectedPostReplies: StateFlow<List<ForumReply>> = _selectedPostId
        .flatMapLatest { postId ->
            if (postId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeForumReplies(postId).catch { error ->
                unwrapFirestoreError(error, "observeForumReplies")
                emit(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val backups: StateFlow<List<BackupSnapshot>> = repository.observeBackups(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error, "observeBackups")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    private var sourceBitmapForRoi: Bitmap? = null

    init {
        viewModelScope.launch {
            val prefs = userPrefs.value
            repository.ensureUserProfile(
                displayName = currentUserDisplayName,
                locationName = prefs.savedLocationName,
                latitude = prefs.savedLatitude,
                longitude = prefs.savedLongitude,
                offlineModeEnabled = prefs.offlineModeForced
            )
            refreshTelemetry(
                locationName = prefs.savedLocationName,
                lat = prefs.savedLatitude,
                lon = prefs.savedLongitude,
                forceOffline = prefs.offlineModeForced
            )
            if (telemetryService.isNetworkAvailable() && !prefs.offlineModeForced) {
                repository.syncPendingOfflineScans()
            }
        }
    }

    fun clearFeedback() {
        _actionFeedback.value = null
    }

    fun setSelectedCropHint(cropName: String) {
        _selectedCropHint.value = cropName
    }

    fun setSelectedBlockId(blockId: String?) {
        _selectedBlockId.value = blockId
    }

    fun toggleOfflineMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setOfflineModeForced(enabled)
            val prefs = userPrefs.value
            repository.updateUserLocationAndOfflinePref(
                locationName = prefs.savedLocationName,
                latitude = prefs.savedLatitude,
                longitude = prefs.savedLongitude,
                offlineModeEnabled = enabled
            )
            refreshTelemetry(prefs.savedLocationName, prefs.savedLatitude, prefs.savedLongitude, enabled)
            if (!enabled && telemetryService.isNetworkAvailable()) {
                val synced = repository.syncPendingOfflineScans().getOrDefault(0)
                if (synced > 0) {
                    _actionFeedback.value = "$synced hasil pindai luring berhasil disinkronkan ke cloud."
                }
            }
        }
    }

    fun detectDeviceLocation(hasPermission: Boolean) {
        viewModelScope.launch {
            _isDetectingLocation.value = true
            _isOnlineDetected.value = telemetryService.isNetworkAvailable()
            try {
                val detected = telemetryService.detectIndonesianLocation(hasPermission)
                applySelectedLocation(detected)
                _actionFeedback.value = "Lokasi terdeteksi: ${detected.fullName}"
            } finally {
                _isDetectingLocation.value = false
            }
        }
    }

    fun searchIndonesianCities(query: String) {
        viewModelScope.launch {
            _citySearchResults.value = telemetryService.searchIndonesianCities(query)
        }
    }

    fun selectIndonesianCity(city: IndonesianCity) {
        viewModelScope.launch {
            applySelectedLocation(city)
            _actionFeedback.value = "Lokasi diperbarui ke ${city.fullName}"
        }
    }

    private suspend fun applySelectedLocation(city: IndonesianCity) {
        val full = city.fullName
        prefsRepository.saveLocation(full, city.latitude, city.longitude)
        repository.updateUserLocationAndOfflinePref(
            locationName = full,
            latitude = city.latitude,
            longitude = city.longitude,
            offlineModeEnabled = userPrefs.value.offlineModeForced
        )
        refreshTelemetry(full, city.latitude, city.longitude, userPrefs.value.offlineModeForced)
    }

    fun refreshWeatherAndPrices() {
        viewModelScope.launch {
            val prefs = userPrefs.value
            refreshTelemetry(
                locationName = prefs.savedLocationName,
                lat = prefs.savedLatitude,
                lon = prefs.savedLongitude,
                forceOffline = prefs.offlineModeForced
            )
            if (!prefs.offlineModeForced && telemetryService.isNetworkAvailable()) {
                repository.syncPendingOfflineScans()
            }
        }
    }

    private suspend fun refreshTelemetry(
        locationName: String,
        lat: Double,
        lon: Double,
        forceOffline: Boolean
    ) {
        _weatherState.value = UiDataState.Loading
        _isOnlineDetected.value = telemetryService.isNetworkAvailable()
        _commodityPrices.value = PlantCatalogRepository.getCommodityPricesForLocation(locationName)
        val weather = telemetryService.fetchWeatherTelemetry(
            locationName = locationName,
            latitude = lat,
            longitude = lon,
            forceOffline = forceOffline
        )
        _weatherState.value = UiDataState.Success(weather)
    }

    // --- Leaf Image Preprocessing & Diagnosis ---

    fun onGalleryImagePicked(context: Context, uri: Uri) {
        viewModelScope.launch {
            _scanState.value = ScanFlowState.Preprocessing
            val decoded = withContext(Dispatchers.IO) {
                ImagePreprocessor.decodeSampledBitmapFromUri(context, uri)
            }
            if (decoded == null) {
                _scanState.value = ScanFlowState.Error("Gagal membaca foto dari galeri. Pilih gambar daun lain.")
                return@launch
            }
            prepareBitmapForScan(decoded)
        }
    }

    fun onCameraBitmapCaptured(bitmap: Bitmap) {
        viewModelScope.launch {
            _scanState.value = ScanFlowState.Preprocessing
            prepareBitmapForScan(bitmap)
        }
    }

    private suspend fun prepareBitmapForScan(bitmap: Bitmap) {
        sourceBitmapForRoi = bitmap
        val preprocessed = withContext(Dispatchers.IO) {
            ImagePreprocessor.preprocessLeafBitmap(bitmap, roiFraction = 0.84f)
        }
        _scanState.value = ScanFlowState.PreviewReady(preprocessed, roiFraction = 0.84f)
    }

    fun updateRoiCropFraction(newFraction: Float) {
        val src = sourceBitmapForRoi ?: return
        viewModelScope.launch {
            val preprocessed = withContext(Dispatchers.IO) {
                ImagePreprocessor.preprocessLeafBitmap(src, roiFraction = newFraction)
            }
            _scanState.value = ScanFlowState.PreviewReady(preprocessed, roiFraction = newFraction)
        }
    }

    fun resetScanFlow() {
        sourceBitmapForRoi = null
        _scanState.value = ScanFlowState.Idle
    }

    fun runDiseaseDiagnosis(forceOfflineAttempt: Boolean = false) {
        val current = _scanState.value
        val preprocessed = when (current) {
            is ScanFlowState.PreviewReady -> current.preprocessed
            is ScanFlowState.Error -> current.preprocessed
            else -> null
        } ?: return

        viewModelScope.launch {
            val prefs = userPrefs.value
            val networkOnline = telemetryService.isNetworkAvailable()
            val useOffline = forceOfflineAttempt || prefs.offlineModeForced || !networkOnline
            val cropHint = _selectedCropHint.value.takeIf { it != "Deteksi Otomatis" }

            val blocks = gardenBlocks.value
            val chosenBlock = blocks.firstOrNull { it.id == _selectedBlockId.value }
            val blockName = chosenBlock?.name ?: "Kebun Utama"

            val weatherData = (_weatherState.value as? UiDataState.Success)?.data
            _scanState.value = ScanFlowState.Analyzing(
                preprocessed = preprocessed,
                statusMessage = if (useOffline) {
                    "Menganalisis spektrum daun secara luring..."
                } else {
                    "Memindai gejala bercak daun dengan Gemini AI..."
                }
            )

            try {
                val diagnosis = if (useOffline) {
                    withContext(Dispatchers.Default) {
                        analyzer.analyzeOffline(preprocessed, cropHint ?: chosenBlock?.cropName)
                    }
                } else {
                    analyzer.analyzeOnline(
                        preprocessed = preprocessed,
                        selectedCropHint = cropHint ?: chosenBlock?.cropName,
                        locationName = prefs.savedLocationName,
                        temperatureC = weatherData?.temperatureC,
                        humidityPercent = weatherData?.humidityPercent
                    )
                }

                val saveResult = repository.saveScanDiagnosis(
                    diagnosis = diagnosis,
                    blockId = chosenBlock?.id,
                    blockName = blockName,
                    locationName = prefs.savedLocationName,
                    latitude = prefs.savedLatitude,
                    longitude = prefs.savedLongitude,
                    isOnline = networkOnline && !prefs.offlineModeForced
                )
                val recordId = saveResult.getOrNull()
                _scanState.value = ScanFlowState.ResultReady(
                    preprocessed = preprocessed,
                    diagnosis = diagnosis,
                    savedRecordId = recordId
                )
                if (saveResult.isFailure) {
                    _actionFeedback.value = "Tersimpan lokal di perangkat (menunggu koneksi cloud)."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Diagnosis error", e)
                _scanState.value = ScanFlowState.Error(
                    message = e.localizedMessage ?: "Analisis AI gagal dijalankan. Anda dapat menggunakan Mode Luring.",
                    preprocessed = preprocessed
                )
            }
        }
    }

    // --- Garden Blocks ---

    fun addGardenBlock(
        name: String,
        cropName: String,
        areaHaText: String,
        notes: String
    ) {
        viewModelScope.launch {
            val area = areaHaText.replace(",", ".").toDoubleOrNull() ?: 1.0
            val loc = userPrefs.value.savedLocationName
            val res = repository.addGardenBlock(name, cropName, area, loc, notes)
            _actionFeedback.value = if (res.isSuccess) {
                "Blok kebun \"$name\" berhasil ditambahkan."
            } else {
                "Blok disimpan lokal; sinkronisasi tertunda: ${res.exceptionOrNull()?.localizedMessage ?: ""}"
            }
        }
    }

    fun deleteGardenBlock(blockId: String) {
        viewModelScope.launch {
            val res = repository.deleteGardenBlock(blockId)
            _actionFeedback.value = if (res.isSuccess) "Blok kebun dihapus." else "Gagal menghapus blok."
        }
    }

    fun deleteScanRecord(scanId: String) {
        viewModelScope.launch {
            val res = repository.deleteScanRecord(scanId)
            _actionFeedback.value = if (res.isSuccess) "Riwayat pemindaian dihapus." else "Gagal menghapus riwayat."
        }
    }

    // --- Forum Konsultasi Ahli ---

    fun selectForumPost(postId: String?) {
        _selectedPostId.value = postId
    }

    fun createForumPost(
        cropName: String,
        title: String,
        question: String,
        diseaseGuess: String
    ) {
        viewModelScope.launch {
            val res = repository.createForumPost(
                authorName = currentUserDisplayName,
                cropName = cropName,
                title = title,
                question = question,
                diseaseGuess = diseaseGuess,
                locationName = userPrefs.value.savedLocationName
            )
            _actionFeedback.value = if (res.isSuccess) {
                "Pertanyaan dikirim ke Forum Konsultasi Ahli."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal mengirim pertanyaan."
            }
        }
    }

    fun addForumReply(postId: String, isExpertRole: Boolean, body: String) {
        viewModelScope.launch {
            val res = repository.addForumReply(
                postId = postId,
                authorName = currentUserDisplayName,
                isExpertRole = isExpertRole,
                body = body
            )
            _actionFeedback.value = if (res.isSuccess) {
                "Balasan berhasil dipublikasikan."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal mengirim balasan."
            }
        }
    }

    fun deleteForumPost(postId: String) {
        viewModelScope.launch {
            val res = repository.deleteForumPost(postId)
            if (res.isSuccess && _selectedPostId.value == postId) {
                _selectedPostId.value = null
            }
            _actionFeedback.value = if (res.isSuccess) "Diskusi dihapus." else "Gagal menghapus diskusi."
        }
    }

    // --- Server Gateway Backup & Reset ---

    fun createBackup() {
        viewModelScope.launch {
            val res = repository.createCloudBackup(
                locationName = userPrefs.value.savedLocationName,
                blocks = gardenBlocks.value,
                scans = scanHistory.value
            )
            res.onSuccess { json ->
                _lastBackupJson.value = json
                _actionFeedback.value = "Cadangan terpusat berhasil dibuat di server."
            }.onFailure { err ->
                _actionFeedback.value = err.localizedMessage ?: "Gagal membuat cadangan server."
            }
        }
    }

    fun resetFarmData() {
        viewModelScope.launch {
            val res = repository.resetAllFarmData()
            _actionFeedback.value = if (res.isSuccess) {
                "Seluruh riwayat pemindaian dan blok kebun berhasil direset."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal mereset data."
            }
        }
    }

    private fun unwrapFirestoreError(error: Throwable, opName: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Stream error in $opName", root)
        return root
    }
}
