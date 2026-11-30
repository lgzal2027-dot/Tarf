package com.example.header

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.auth.AuthUserSession
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.graphics.Bitmap
import com.example.data.AdsCloudRepository
import com.example.data.PhotoUploadCompressor
import com.example.model.AdPlacement
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.model.SocialLink
import com.example.model.buildWhatsAppLink
import com.example.model.detectSocialPlatform
import com.example.model.normalizeExternalUrl
import com.example.model.parseIsoDateMillis
import kotlinx.coroutines.CoroutineDispatcher
import java.util.UUID

data class HeaderSettingsUiState(
  val publishedHeader: HeaderConfig = HeaderConfig.Default,
  val draftHeader: HeaderConfig = HeaderConfig.Default,
  val savedDraftHeader: HeaderConfig? = null,
  val isAdmin: Boolean = false,
  val isStudioOpen: Boolean = false,
  val isSyncingPublished: Boolean = false,
  val isBusy: Boolean = false,
  val referenceImageUri: String? = null,
  val extractedSwatches: List<String> = emptyList(),
  val extractionSummary: String? = null,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
) {
  val hasUnpublishedChanges: Boolean
    get() = draftHeader.visualSignature() != publishedHeader.visualSignature()
}

class HeaderSettingsViewModel(
  private val dataService: HeaderSettingsDataService,
) : ViewModel() {

  private val _uiState = MutableStateFlow(HeaderSettingsUiState())
  val uiState: StateFlow<HeaderSettingsUiState> = _uiState.asStateFlow()

  private var publishedJob: Job? = null
  private var observedUid: String? = null

  fun onSessionChanged(session: AuthUserSession?) {
    val uid = session?.uid?.takeIf { it.isNotBlank() }
    val isAdmin = session?.isAdmin == true

    if (uid == null) {
      stopPublishedObservation()
      _uiState.update {
        it.copy(
          publishedHeader = HeaderConfig.Default,
          draftHeader = HeaderConfig.Default,
          savedDraftHeader = null,
          isAdmin = false,
          isStudioOpen = false,
          isSyncingPublished = false,
          referenceImageUri = null,
          extractedSwatches = emptyList(),
          extractionSummary = null,
          statusMessage = null,
          errorMessage = null,
        )
      }
      return
    }

    _uiState.update { state ->
      state.copy(
        isAdmin = isAdmin,
        isStudioOpen = if (isAdmin) state.isStudioOpen else false,
      )
    }

    if (observedUid != uid || publishedJob?.isActive != true) {
      startPublishedObservation(uid)
    }
  }

  private fun startPublishedObservation(uid: String) {
    stopPublishedObservation()
    observedUid = uid
    _uiState.update { it.copy(isSyncingPublished = true) }

    publishedJob =
      viewModelScope.launch {
        dataService
          .observePublishedHeader()
          .catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            runCatching {
              Log.w(TAG, "Published header sync failed; keeping default/current header", firestoreError ?: error)
            }
            _uiState.update { state ->
              state.copy(isSyncingPublished = false)
            }
          }
          .collect { remoteHeader ->
            val effective = remoteHeader ?: HeaderConfig.Default
            _uiState.update { state ->
              // Do not clobber admin's in-progress editor draft while studio is open
              val updatedDraft =
                if (state.isStudioOpen) state.draftHeader else effective
              state.copy(
                publishedHeader = effective,
                draftHeader = updatedDraft,
                isSyncingPublished = false,
              )
            }
          }
      }
  }

  private fun stopPublishedObservation() {
    publishedJob?.cancel()
    publishedJob = null
    observedUid = null
  }

  fun openAdminStudio() {
    val current = _uiState.value
    if (!current.isAdmin) {
      _uiState.update {
        it.copy(errorMessage = "إعدادات الترويسة متاحة لحسابات الأدمن الموثّقة فقط.")
      }
      return
    }
    _uiState.update {
      it.copy(
        isStudioOpen = true,
        isBusy = true,
        draftHeader = it.publishedHeader,
        statusMessage = null,
        errorMessage = null,
      )
    }
    viewModelScope.launch {
      val draftResult = dataService.fetchDraftHeader()
      draftResult.fold(
        onSuccess = { remoteDraft ->
          _uiState.update { state ->
            if (!state.isStudioOpen) {
              return@update state.copy(isBusy = false)
            }
            val loadedDraft = remoteDraft ?: state.publishedHeader
            state.copy(
              draftHeader = loadedDraft,
              savedDraftHeader = remoteDraft,
              isBusy = false,
              statusMessage =
                if (remoteDraft != null && remoteDraft.visualSignature() != state.publishedHeader.visualSignature()) {
                  "تم تحميل المسودة المحفوظة سابقاً (غير منشورة بعد)."
                } else {
                  null
                },
            )
          }
        },
        onFailure = { error ->
          _uiState.update { state ->
            if (!state.isStudioOpen) {
              return@update state.copy(isBusy = false)
            }
            state.copy(
              draftHeader = state.publishedHeader,
              isBusy = false,
              errorMessage = mapHeaderError(error),
            )
          }
        },
      )
    }
  }

  fun closeAdminStudio() {
    _uiState.update {
      it.copy(
        isStudioOpen = false,
        statusMessage = null,
        errorMessage = null,
      )
    }
  }

  fun applyPreset(presetId: String) {
    if (!_uiState.value.isAdmin || _uiState.value.isBusy) return
    val spec = HeaderPresets.findById(presetId) ?: return
    _uiState.update { state ->
      val next = spec.build(state.draftHeader.titleText).copy(version = state.draftHeader.version)
      state.copy(
        draftHeader = next.sanitized(),
        statusMessage = "تم تطبيق نموذج «${spec.labelAr}» في المعاينة فقط. اضغط «اعتماد ونشر» لتعميمه.",
        errorMessage = null,
      )
    }
  }

  fun updateDraft(transform: (HeaderConfig) -> HeaderConfig) {
    if (!_uiState.value.isAdmin || _uiState.value.isBusy) return
    _uiState.update { state ->
      state.copy(
        draftHeader = transform(state.draftHeader),
        statusMessage = null,
        errorMessage = null,
      )
    }
  }

  fun applyExtractedDesign(design: ExtractedImageDesign, referenceUri: String?) {
    if (!_uiState.value.isAdmin) return
    _uiState.update { state ->
      state.copy(
        draftHeader = design.config.sanitized(),
        referenceImageUri = referenceUri,
        extractedSwatches = design.sampledSwatchesHex,
        extractionSummary = design.summaryAr,
        statusMessage = "تم إنشاء تصميم ترويسة يحاكي الصورة المرجعية في المعاينة. يمكنك تعديله يدوياً قبل النشر.",
        errorMessage = null,
      )
    }
  }

  fun analyzeReferenceImage(context: Context, uri: Uri) {
    if (!_uiState.value.isAdmin || _uiState.value.isBusy) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isBusy = true,
          referenceImageUri = uri.toString(),
          statusMessage = null,
          errorMessage = null,
        )
      }
      val baseConfig = _uiState.value.draftHeader
      val extraction =
        withContext(Dispatchers.IO) {
          HeaderImageStyleExtractor.extractFromUri(context.applicationContext, uri, baseConfig)
        }
      extraction.fold(
        onSuccess = { design ->
          _uiState.update { state ->
            state.copy(
              isBusy = false,
              draftHeader = design.config,
              referenceImageUri = uri.toString(),
              extractedSwatches = design.sampledSwatchesHex,
              extractionSummary = design.summaryAr,
              statusMessage = "تم استخراج خصائص التصميم محلياً وتطبيقها على الترويسة في المعاينة.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update { state ->
            state.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر قراءة الصورة المرجعية. يمكنك تخصيص الألوان يدوياً.",
            )
          }
        },
      )
    }
  }

  fun clearReferenceImage() {
    _uiState.update {
      it.copy(
        referenceImageUri = null,
        extractedSwatches = emptyList(),
        extractionSummary = null,
      )
    }
  }

  fun saveDraft() {
    val current = _uiState.value
    if (!current.isAdmin || current.isBusy) return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result = dataService.saveDraftHeader(current.draftHeader.sanitized())
      result.fold(
        onSuccess = { saved ->
          _uiState.update { state ->
            state.copy(
              draftHeader = saved,
              savedDraftHeader = saved,
              isBusy = false,
              statusMessage = "تم حفظ المسودة في Firestore دون نشرها للمستخدمين.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update { state ->
            state.copy(
              isBusy = false,
              errorMessage = mapHeaderError(error),
            )
          }
        },
      )
    }
  }

  fun publishDraft() {
    val current = _uiState.value
    if (!current.isAdmin || current.isBusy) return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result =
        dataService.publishHeader(
          config = current.draftHeader.sanitized(),
          currentPublishedVersion = current.publishedHeader.version,
        )
      result.fold(
        onSuccess = { published ->
          _uiState.update { state ->
            state.copy(
              publishedHeader = published,
              draftHeader = published,
              savedDraftHeader = published,
              isBusy = false,
              statusMessage = "تم اعتماد ونشر تصميم الترويسة (الإصدار ${published.version}) لجميع المستخدمين بنجاح.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update { state ->
            state.copy(
              isBusy = false,
              errorMessage = mapHeaderError(error),
            )
          }
        },
      )
    }
  }

  fun resetDraftToDefault() {
    if (!_uiState.value.isAdmin || _uiState.value.isBusy) return
    _uiState.update { state ->
      state.copy(
        draftHeader = HeaderConfig.Default.copy(version = state.publishedHeader.version),
        referenceImageUri = null,
        extractedSwatches = emptyList(),
        extractionSummary = null,
        statusMessage = "تمت استعادة التصميم الافتراضي في المعاينة. اضغط «اعتماد ونشر» لتطبيقه للجميع.",
        errorMessage = null,
      )
    }
  }

  fun revertUnpublishedChanges() {
    val current = _uiState.value
    if (!current.isAdmin || current.isBusy) return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      // Discard remote unpublished draft if present so reloading reflects published state cleanly
      val result = dataService.discardDraftHeader()
      result.fold(
        onSuccess = {
          _uiState.update { state ->
            state.copy(
              draftHeader = state.publishedHeader,
              savedDraftHeader = null,
              referenceImageUri = null,
              extractedSwatches = emptyList(),
              extractionSummary = null,
              isBusy = false,
              statusMessage = "تم التراجع عن التغييرات غير المنشورة والعودة للتصميم المنشور حالياً.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update { state ->
            state.copy(
              isBusy = false,
              errorMessage = mapHeaderError(error),
            )
          }
        },
      )
    }
  }

  private fun mapHeaderError(error: Throwable): String {
    val msg = error.message.orEmpty()
    return when {
      error is SecurityException -> error.message ?: "صلاحية الأدمن مطلوبة لهذه العملية."
      msg.contains("PERMISSION_DENIED", ignoreCase = true) ->
        "تم رفض العملية من Firestore: يتطلب تعديل إعدادات الترويسة حساب أدمن موثّقاً عبر Custom Claims."
      msg.contains("UNAVAILABLE", ignoreCase = true) ->
        "تعذر الاتصال بـ Firestore حالياً. تم الإبقاء على الترويسة الافتراضية/الحالية."
      else -> error.localizedMessage ?: "حدث خطأ أثناء مزامنة إعدادات الترويسة."
    }
  }

  override fun onCleared() {
    super.onCleared()
    stopPublishedObservation()
  }

  companion object {
    private const val TAG = "HeaderSettingsVM"

    fun factory(appContext: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return HeaderSettingsViewModel(FirestoreHeaderSettingsService(appContext)) as T
        }
      }
  }
}

enum class AdminSection(val key: String, val labelAr: String, val tag: String) {
  HEADER("header", "الترويسة", "admin_tab_header"),
  SMART_FRAME("smart_frame", "البراويز الذكية", "admin_tab_smart_frame"),
  TICKER("ticker", "الشريط النصي", "admin_tab_ticker"),
  ADS("ads", "الإعلانات", "admin_tab_ads"),
}

data class AdminControlUiState(
  val isAdmin: Boolean = false,
  val adminUid: String? = null,
  val isControlCenterOpen: Boolean = false,
  val activeSection: AdminSection = AdminSection.HEADER,
  val isBusy: Boolean = false,
  val isUploadingAsset: Boolean = false,
  val isLoadingPublished: Boolean = false,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  // Header state
  val publishedHeader: HeaderDesignConfig = HeaderDesignConfig.Default,
  val draftHeader: HeaderDesignConfig = HeaderDesignConfig.Default,
  val hasPreviousHeaderBackup: Boolean = false,
  val headerReferenceImageUri: String? = null,
  val headerExtractedSwatches: List<String> = emptyList(),
  val headerExtractionSummary: String? = null,
  // Smart Frame state
  val pendingFrameLocalUri: String? = null,
  val pendingFrameDescription: String = "",
  val pendingFrameAnalysis: FrameAnalysisResult? = null,
  val frameProcessingError: String? = null,
  // Ticker state
  val publishedTicker: TickerConfig = TickerConfig.Default,
  val draftTicker: TickerConfig = TickerConfig.Default,
  val hasPreviousTickerBackup: Boolean = false,
  // Card policy (admin-approved default card frame + extra whitelisted platforms) & legacy audit
  val publishedCardPolicy: CardPolicyConfig = CardPolicyConfig.Default,
  val draftCardPolicy: CardPolicyConfig = CardPolicyConfig.Default,
  val legacyAuditReports: List<com.example.model.LegacyCardAuditReport> = emptyList(),
  // Ads state
  val adminAds: List<AdvertiserAd> = emptyList(),
  val isLoadingAdminAds: Boolean = false,
) {
  val hasUnpublishedHeaderChanges: Boolean
    get() = draftHeader.visualSignature() != publishedHeader.visualSignature()

  val hasUnpublishedTickerChanges: Boolean
    get() = draftTicker.visualSignature() != publishedTicker.visualSignature()
}

class AdminControlViewModel(
  private val adminRepository: AdminControlRepository,
  private val adsRepository: AdsCloudRepository,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

  private val _uiState = MutableStateFlow(AdminControlUiState())
  val uiState: StateFlow<AdminControlUiState> = _uiState.asStateFlow()

  private var lastAnalyzedSourceBitmap: Bitmap? = null

  init {
    loadPublishedDesign()
  }

  fun onSessionChanged(session: AuthUserSession?) {
    val isAdmin = session?.isAdmin == true
    val uid = session?.uid?.takeIf { it.isNotBlank() }

    _uiState.update { state ->
      state.copy(
        isAdmin = isAdmin,
        adminUid = if (isAdmin) uid else null,
        isControlCenterOpen = if (isAdmin) state.isControlCenterOpen else false,
        statusMessage = if (isAdmin) state.statusMessage else null,
        errorMessage = if (isAdmin) state.errorMessage else null,
      )
    }
    // Always sync published design from Supabase so changes persist across sign-out/re-login and all users
    loadPublishedDesign()
  }

  fun loadPublishedDesign() {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingPublished = true) }
      val result = withContext(ioDispatcher) { adminRepository.fetchPublishedDesign() }
      result.fold(
        onSuccess = { published ->
          _uiState.update { state ->
            state.copy(
              publishedHeader = published.header,
              draftHeader = if (state.isControlCenterOpen) state.draftHeader else published.header,
              publishedTicker = published.ticker,
              draftTicker = if (state.isControlCenterOpen) state.draftTicker else published.ticker,
              publishedCardPolicy = published.cardPolicy,
              draftCardPolicy = if (state.isControlCenterOpen) state.draftCardPolicy else published.cardPolicy,
              isLoadingPublished = false,
            )
          }
        },
        onFailure = {
          _uiState.update { it.copy(isLoadingPublished = false) }
        },
      )
    }
  }

  fun openControlCenter(initialSection: AdminSection = AdminSection.HEADER) {
    val current = _uiState.value
    if (!current.isAdmin) {
      _uiState.update {
        it.copy(
          isControlCenterOpen = false,
          errorMessage = "لوحة تحكم الأدمن متاحة لحساب الأدمن الرئيسي الموثّق فقط.",
        )
      }
      return
    }
    _uiState.update {
      it.copy(
        isControlCenterOpen = true,
        activeSection = initialSection,
        isBusy = true,
        statusMessage = null,
        errorMessage = null,
      )
    }
    viewModelScope.launch {
      val workspaceResult = withContext(ioDispatcher) { adminRepository.fetchAdminWorkspace() }
      workspaceResult.fold(
        onSuccess = { workspace ->
          _uiState.update { state ->
            if (!state.isControlCenterOpen) return@update state.copy(isBusy = false)
            val loadedHeader = workspace.draftHeader ?: workspace.publishedHeader
            val loadedTicker = workspace.draftTicker ?: workspace.publishedTicker
            state.copy(
              publishedHeader = workspace.publishedHeader,
              draftHeader = loadedHeader,
              hasPreviousHeaderBackup = workspace.previousHeader != null,
              publishedTicker = workspace.publishedTicker,
              draftTicker = loadedTicker,
              hasPreviousTickerBackup = workspace.previousTicker != null,
              publishedCardPolicy = workspace.publishedCardPolicy,
              draftCardPolicy = workspace.publishedCardPolicy,
              pendingFrameDescription = loadedHeader.smartFrame.descriptionHint,
              isBusy = false,
            )
          }
        },
        onFailure = { error ->
          _uiState.update { state ->
            state.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر تحميل مساحة عمل الأدمن من Supabase.",
            )
          }
        },
      )
      loadAdminAds()
    }
  }

  fun closeControlCenter() {
    _uiState.update {
      it.copy(
        isControlCenterOpen = false,
        statusMessage = null,
        errorMessage = null,
      )
    }
  }

  fun selectSection(section: AdminSection) {
    if (!_uiState.value.isAdmin) return
    _uiState.update { it.copy(activeSection = section, statusMessage = null, errorMessage = null) }
    if (section == AdminSection.ADS && _uiState.value.adminAds.isEmpty()) {
      loadAdminAds()
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(statusMessage = null, errorMessage = null, frameProcessingError = null) }
  }

  // ============================================================================
  // Header Management
  // ============================================================================

  fun applyHeaderPreset(presetId: String) {
    if (!requireAdminAction()) return
    val spec = HeaderPresets.findById(presetId) ?: return
    _uiState.update { state ->
      val nextBase =
        spec.build(state.draftHeader.base.titleText).copy(version = state.draftHeader.version)
      state.copy(
        draftHeader = state.draftHeader.copy(base = nextBase).sanitized(),
        statusMessage = "تم تطبيق نموذج «${spec.labelAr}» في المعاينة.",
        errorMessage = null,
      )
    }
  }

  fun updateDraftHeader(transform: (HeaderDesignConfig) -> HeaderDesignConfig) {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        draftHeader = transform(state.draftHeader),
        statusMessage = null,
        errorMessage = null,
      )
    }
  }

  fun updateDraftHeaderBase(transform: (HeaderConfig) -> HeaderConfig) {
    updateDraftHeader { design -> design.copy(base = transform(design.base)) }
  }

  fun analyzeHeaderReferenceImage(context: Context, uri: Uri) {
    if (!requireAdminAction()) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isBusy = true,
          headerReferenceImageUri = uri.toString(),
          statusMessage = null,
          errorMessage = null,
        )
      }
      val baseCfg = _uiState.value.draftHeader.base
      val extraction =
        withContext(ioDispatcher) {
          HeaderImageStyleExtractor.extractFromUri(context.applicationContext, uri, baseCfg)
        }
      extraction.fold(
        onSuccess = { design ->
          _uiState.update { state ->
            state.copy(
              isBusy = false,
              draftHeader = state.draftHeader.copy(base = design.config).sanitized(),
              headerExtractedSwatches = design.sampledSwatchesHex,
              headerExtractionSummary = design.summaryAr,
              statusMessage = "تمت محاكاة تصميم الصورة المرجعية وتطبيق خصائصها في المعاينة.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر تحليل الصورة المرجعية.",
            )
          }
        },
      )
    }
  }

  fun uploadHeaderBackgroundImage(context: Context, uri: Uri) {
    if (!requireAdminAction()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isUploadingAsset = true, statusMessage = null, errorMessage = null) }
      val uploadResult =
        withContext(ioDispatcher) {
          val bytes = PhotoUploadCompressor.compressAndValidate(context.applicationContext, uri.toString())
            .getOrElse { return@withContext Result.failure(it) }
          adminRepository.uploadAdminImageBytes(
            folder = "headers",
            extension = "jpg",
            bytes = bytes,
            contentType = "image/jpeg",
          )
        }
      uploadResult.fold(
        onSuccess = { uploaded ->
          _uiState.update { state ->
            state.copy(
              isUploadingAsset = false,
              draftHeader =
                state.draftHeader.copy(
                  backgroundImagePath = uploaded.storagePath,
                  backgroundImageUrl = uploaded.publicHttpsUrl,
                ).sanitized(),
              statusMessage = "تم رفع صورة خلفية الترويسة إلى التخزين السحابي بنجاح.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isUploadingAsset = false,
              errorMessage = error.message ?: "تعذر رفع صورة خلفية الترويسة.",
            )
          }
        },
      )
    }
  }

  fun clearHeaderBackgroundImage() {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        draftHeader = state.draftHeader.copy(backgroundImagePath = null, backgroundImageUrl = null),
        statusMessage = "تمت إزالة صورة خلفية الترويسة في المعاينة.",
      )
    }
  }

  fun saveHeaderDraft() {
    if (!requireAdminAction()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result =
        withContext(ioDispatcher) {
          adminRepository.saveHeaderDraft(_uiState.value.draftHeader.sanitized())
        }
      result.fold(
        onSuccess = { saved ->
          _uiState.update { state ->
            state.copy(
              draftHeader = saved,
              isBusy = false,
              statusMessage = "تم حفظ مسودة الترويسة في قاعدة البيانات بنجاح.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر حفظ مسودة الترويسة.",
            )
          }
        },
      )
    }
  }

  fun publishHeader() {
    if (!requireAdminAction()) return
    val current = _uiState.value
    val pending = current.pendingFrameAnalysis
    if (pending != null && !pending.canApprove) {
      _uiState.update {
        it.copy(
          errorMessage = "لا يمكن النشر مع وجود برواز لم تكتمل معالجته. يرجى إكمال معالجة البرواز أو إزالته أولاً.",
        )
      }
      return
    }
    if (current.draftHeader.smartFrame.enabled && !current.draftHeader.smartFrame.hasValidFrameAsset) {
      _uiState.update {
        it.copy(
          errorMessage = "البرواز المفعّل غير مرفوع بعد. اضغط «اعتماد البرواز» أولاً قبل النشر.",
        )
      }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result =
        withContext(ioDispatcher) {
          adminRepository.publishHeader(
            config = current.draftHeader.sanitized(),
            previousPublished = current.publishedHeader,
          )
        }
      result.fold(
        onSuccess = { published ->
          _uiState.update { state ->
            state.copy(
              publishedHeader = published,
              draftHeader = published,
              hasPreviousHeaderBackup = true,
              isBusy = false,
              statusMessage = "تم نشر تصميم الترويسة (الإصدار v${published.version}) لجميع المستخدمين بنجاح.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر نشر تصميم الترويسة.",
            )
          }
        },
      )
    }
  }

  fun revertHeaderToPublished() {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        draftHeader = state.publishedHeader,
        pendingFrameAnalysis = null,
        pendingFrameLocalUri = null,
        frameProcessingError = null,
        statusMessage = "تم التراجع عن تعديلات الترويسة غير المنشورة.",
        errorMessage = null,
      )
    }
  }

  fun restorePreviousHeader() {
    if (!requireAdminAction()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result = withContext(ioDispatcher) { adminRepository.restorePreviousHeader() }
      result.fold(
        onSuccess = { restored ->
          _uiState.update { state ->
            state.copy(
              publishedHeader = restored,
              draftHeader = restored,
              isBusy = false,
              statusMessage = "تمت استعادة التصميم السابق للترويسة ونشره (v${restored.version}).",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر استعادة التصميم السابق للترويسة.",
            )
          }
        },
      )
    }
  }

  fun resetHeaderToDefault() {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        draftHeader = HeaderDesignConfig.Default.copy(version = state.publishedHeader.version),
        pendingFrameAnalysis = null,
        pendingFrameLocalUri = null,
        frameProcessingError = null,
        statusMessage = "تمت استعادة الترويسة الافتراضية في المعاينة. اضغط «نشر لجميع المستخدمين» لتطبيقها.",
        errorMessage = null,
      )
    }
  }

  // ============================================================================
  // Smart Header Frame Management
  // ============================================================================

  fun updateSmartFrameDescription(description: String) {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        pendingFrameDescription = description.take(400),
        draftHeader =
          state.draftHeader.copy(
            smartFrame = state.draftHeader.smartFrame.copy(descriptionHint = description.take(400)),
          ),
      )
    }
  }

  fun updateSmartFrameDraft(transform: (SmartFrameConfig) -> SmartFrameConfig) {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        draftHeader = state.draftHeader.copy(smartFrame = transform(state.draftHeader.smartFrame).sanitized()),
        statusMessage = null,
        errorMessage = null,
      )
    }
  }

  fun analyzeSmartFrameFromUri(context: Context, uri: Uri) {
    if (!requireAdminAction()) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isBusy = true,
          pendingFrameLocalUri = uri.toString(),
          frameProcessingError = null,
          statusMessage = null,
          errorMessage = null,
        )
      }
      val header = _uiState.value.draftHeader
      val hint = _uiState.value.pendingFrameDescription
      val result =
        withContext(ioDispatcher) {
          SmartHeaderFrameProcessor.processFromUri(
            context = context.applicationContext,
            uri = uri,
            headerWidthDp = 360f * (header.widthPercent / 100f),
            headerHeightDp = header.base.minHeightDp,
            descriptionHint = hint,
          )
        }
      applyFrameAnalysisResult(result)
    }
  }

  fun reanalyzeSmartFrame(context: Context) {
    if (!requireAdminAction()) return
    val uriStr = _uiState.value.pendingFrameLocalUri
    val cachedBitmap = lastAnalyzedSourceBitmap
    if (uriStr != null) {
      analyzeSmartFrameFromUri(context, Uri.parse(uriStr))
    } else if (cachedBitmap != null && !cachedBitmap.isRecycled) {
      analyzeSmartFrameBitmap(cachedBitmap)
    } else {
      _uiState.update {
        it.copy(errorMessage = "يرجى اختيار صورة برواز أولاً قبل إعادة التحليل.")
      }
    }
  }

  fun analyzeSmartFrameBitmap(bitmap: Bitmap, descriptionHint: String? = null) {
    if (!requireAdminAction()) return
    val safeCopy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
    lastAnalyzedSourceBitmap?.let { if (!it.isRecycled) it.recycle() }
    lastAnalyzedSourceBitmap = safeCopy

    if (descriptionHint != null) {
      _uiState.update { it.copy(pendingFrameDescription = descriptionHint.take(400)) }
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, frameProcessingError = null, statusMessage = null, errorMessage = null) }
      val header = _uiState.value.draftHeader
      val hint = _uiState.value.pendingFrameDescription
      val result =
        withContext(ioDispatcher) {
          runCatching {
            SmartHeaderFrameProcessor.processBitmap(
              source = safeCopy,
              headerWidthDp = 360f * (header.widthPercent / 100f),
              headerHeightDp = header.base.minHeightDp,
              descriptionHint = hint,
            )
          }
        }
      applyFrameAnalysisResult(result)
    }
  }

  private fun applyFrameAnalysisResult(result: Result<FrameAnalysisResult>) {
    result.fold(
      onSuccess = { analysis ->
        _uiState.update { state ->
          val updatedSmartFrame =
            state.draftHeader.smartFrame.copy(
              detectedPart = analysis.detectedPart,
              nineSliceInsets = analysis.nineSliceInsets,
              descriptionHint = state.pendingFrameDescription,
            ).sanitized()
          state.copy(
            isBusy = false,
            pendingFrameAnalysis = analysis,
            draftHeader = state.draftHeader.copy(smartFrame = updatedSmartFrame),
            frameProcessingError = if (analysis.needsDescription) analysis.summaryAr else null,
            statusMessage = if (analysis.canApprove) analysis.summaryAr else null,
            errorMessage = null,
          )
        }
      },
      onFailure = { error ->
        _uiState.update {
          it.copy(
            isBusy = false,
            pendingFrameAnalysis = null,
            frameProcessingError = error.message ?: "تعذر معالجة صورة البرواز.",
            errorMessage = error.message ?: "تعذر معالجة صورة البرواز.",
          )
        }
      },
    )
  }

  fun approveAndSaveSmartFrame() {
    if (!requireAdminAction()) return
    val current = _uiState.value
    val analysis = current.pendingFrameAnalysis
    if (analysis == null || !analysis.canApprove || analysis.processedPngBytes == null) {
      _uiState.update {
        it.copy(
          errorMessage = "لا يمكن اعتماد البرواز قبل إتمام تحليله ومعالجته بنجاح.",
        )
      }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isUploadingAsset = true, statusMessage = null, errorMessage = null) }
      val result =
        withContext(ioDispatcher) {
          adminRepository.saveApprovedSmartFrame(
            analysis = analysis,
            frameConfig =
              current.draftHeader.smartFrame.copy(
                descriptionHint = current.pendingFrameDescription,
                enabled = true,
              ),
          )
        }
      result.fold(
        onSuccess = { savedFrame ->
          val updatedHeader = current.draftHeader.copy(smartFrame = savedFrame).sanitized()
          // Persist updated draft immediately to Supabase
          val draftSave = withContext(ioDispatcher) { adminRepository.saveHeaderDraft(updatedHeader) }
          _uiState.update { state ->
            state.copy(
              isUploadingAsset = false,
              draftHeader = draftSave.getOrDefault(updatedHeader),
              pendingFrameAnalysis = null,
              pendingFrameLocalUri = null,
              frameProcessingError = null,
              statusMessage = "تم اعتماد البرواز ورفع النسخة الأصلية والمعالجة إلى Supabase Storage. اضغط «نشر لجميع المستخدمين» لتعميمه.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isUploadingAsset = false,
              errorMessage = error.message ?: "تعذر حفظ واعتماد البرواز في Supabase.",
            )
          }
        },
      )
    }
  }

  fun removeSmartFrame() {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        draftHeader = state.draftHeader.copy(smartFrame = SmartFrameConfig.Disabled),
        pendingFrameAnalysis = null,
        pendingFrameLocalUri = null,
        pendingFrameDescription = "",
        frameProcessingError = null,
        statusMessage = "تمت إزالة البرواز المخصص من معاينة الترويسة.",
        errorMessage = null,
      )
    }
  }

  // ============================================================================
  // Ticker Management
  // ============================================================================

  fun updateDraftTicker(transform: (TickerConfig) -> TickerConfig) {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        draftTicker = transform(state.draftTicker),
        statusMessage = null,
        errorMessage = null,
      )
    }
  }

  fun addTickerMessage(text: String, durationSeconds: Int = 6) {
    if (!requireAdminAction()) return
    val clean = text.trim()
    if (clean.isEmpty()) {
      _uiState.update { it.copy(errorMessage = "يرجى كتابة نص الرسالة أولاً.") }
      return
    }
    updateDraftTicker { cfg ->
      val nextOrder = cfg.messages.size
      val item =
        TickerMessageItem(
          id = "msg_${UUID.randomUUID().toString().take(8)}",
          text = clean,
          durationSeconds = durationSeconds.coerceIn(2, 60),
          order = nextOrder,
          isEnabled = true,
        )
      cfg.copy(messages = cfg.messages + item)
    }
  }

  fun updateTickerMessage(
    messageId: String,
    newText: String,
    durationSeconds: Int,
    isEnabled: Boolean,
  ) {
    if (!requireAdminAction()) return
    updateDraftTicker { cfg ->
      cfg.copy(
        messages =
          cfg.messages.map { item ->
            if (item.id == messageId) {
              item.copy(
                text = newText.trim().ifEmpty { item.text },
                durationSeconds = durationSeconds.coerceIn(2, 60),
                isEnabled = isEnabled,
              )
            } else {
              item
            }
          },
      )
    }
  }

  fun removeTickerMessage(messageId: String) {
    if (!requireAdminAction()) return
    val current = _uiState.value.draftTicker
    if (current.messages.size <= 1) {
      _uiState.update { it.copy(errorMessage = "يجب الإبقاء على رسالة واحدة على الأقل في الشريط.") }
      return
    }
    updateDraftTicker { cfg ->
      cfg.copy(
        messages =
          cfg.messages
            .filterNot { it.id == messageId }
            .mapIndexed { idx, item -> item.copy(order = idx) },
      )
    }
  }

  fun moveTickerMessage(messageId: String, moveUp: Boolean) {
    if (!requireAdminAction()) return
    updateDraftTicker { cfg ->
      val sorted = cfg.messages.sortedBy { it.order }.toMutableList()
      val idx = sorted.indexOfFirst { it.id == messageId }
      if (idx == -1) return@updateDraftTicker cfg
      val target = if (moveUp) idx - 1 else idx + 1
      if (target !in sorted.indices) return@updateDraftTicker cfg
      val item = sorted.removeAt(idx)
      sorted.add(target, item)
      cfg.copy(messages = sorted.mapIndexed { i, m -> m.copy(order = i) })
    }
  }

  fun uploadTickerBackgroundImage(context: Context, uri: Uri) {
    if (!requireAdminAction()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isUploadingAsset = true, statusMessage = null, errorMessage = null) }
      val uploadResult =
        withContext(ioDispatcher) {
          val bytes = PhotoUploadCompressor.compressAndValidate(context.applicationContext, uri.toString())
            .getOrElse { return@withContext Result.failure(it) }
          adminRepository.uploadAdminImageBytes(
            folder = "ticker",
            extension = "jpg",
            bytes = bytes,
            contentType = "image/jpeg",
          )
        }
      uploadResult.fold(
        onSuccess = { uploaded ->
          _uiState.update { state ->
            state.copy(
              isUploadingAsset = false,
              draftTicker =
                state.draftTicker.copy(
                  backgroundImagePath = uploaded.storagePath,
                  backgroundImageUrl = uploaded.publicHttpsUrl,
                ).sanitized(),
              statusMessage = "تم رفع صورة خلفية الشريط النصي بنجاح.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isUploadingAsset = false,
              errorMessage = error.message ?: "تعذر رفع صورة خلفية الشريط النصي.",
            )
          }
        },
      )
    }
  }

  fun clearTickerBackgroundImage() {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        draftTicker = state.draftTicker.copy(backgroundImagePath = null, backgroundImageUrl = null),
        statusMessage = "تمت إزالة صورة خلفية الشريط النصي.",
      )
    }
  }

  fun saveTickerDraft() {
    if (!requireAdminAction()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result =
        withContext(ioDispatcher) {
          adminRepository.saveTickerDraft(_uiState.value.draftTicker.sanitized())
        }
      result.fold(
        onSuccess = { saved ->
          _uiState.update { state ->
            state.copy(
              draftTicker = saved,
              isBusy = false,
              statusMessage = "تم حفظ مسودة الشريط النصي في قاعدة البيانات بنجاح.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر حفظ مسودة الشريط النصي.",
            )
          }
        },
      )
    }
  }

  fun publishTicker() {
    if (!requireAdminAction()) return
    val current = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result =
        withContext(ioDispatcher) {
          adminRepository.publishTicker(
            config = current.draftTicker.sanitized(),
            previousPublished = current.publishedTicker,
          )
        }
      result.fold(
        onSuccess = { published ->
          _uiState.update { state ->
            state.copy(
              publishedTicker = published,
              draftTicker = published,
              hasPreviousTickerBackup = true,
              isBusy = false,
              statusMessage = "تم نشر إعدادات الشريط النصي (v${published.version}) لجميع المستخدمين بنجاح.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر نشر إعدادات الشريط النصي.",
            )
          }
        },
      )
    }
  }

  fun revertTickerToPublished() {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        draftTicker = state.publishedTicker,
        statusMessage = "تم التراجع عن تعديلات الشريط النصي غير المنشورة.",
        errorMessage = null,
      )
    }
  }

  fun restorePreviousTicker() {
    if (!requireAdminAction()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result = withContext(ioDispatcher) { adminRepository.restorePreviousTicker() }
      result.fold(
        onSuccess = { restored ->
          _uiState.update { state ->
            state.copy(
              publishedTicker = restored,
              draftTicker = restored,
              isBusy = false,
              statusMessage = "تمت استعادة النسخة السابقة للشريط النصي ونشرها (v${restored.version}).",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر استعادة النسخة السابقة للشريط النصي.",
            )
          }
        },
      )
    }
  }

  fun resetTickerToDefault() {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        draftTicker = TickerConfig.Default.copy(version = state.publishedTicker.version),
        statusMessage = "تمت استعادة الشريط النصي الافتراضي في المعاينة.",
        errorMessage = null,
      )
    }
  }

  // ============================================================================
  // Card Policy Management (Admin-Approved Default Frame & Extra Platforms)
  // ============================================================================

  fun updateDraftCardPolicy(transform: (CardPolicyConfig) -> CardPolicyConfig) {
    if (!requireAdminAction()) return
    _uiState.update { state ->
      state.copy(
        draftCardPolicy = transform(state.draftCardPolicy).sanitized(),
        statusMessage = null,
        errorMessage = null,
      )
    }
  }

  fun addExtraSocialPlatform(displayNameAr: String, domain: String) {
    if (!requireAdminAction()) return
    val rule =
      com.example.model.CustomSocialPlatformRule(
        key = "",
        displayNameAr = displayNameAr,
        domain = domain,
      ).sanitized()
    if (rule == null) {
      _uiState.update {
        it.copy(errorMessage = "يرجى إدخال اسم المنصة ونطاقاً صالحاً (مثال: threads.net).")
      }
      return
    }
    updateDraftCardPolicy { cfg ->
      cfg.copy(extraPlatforms = (cfg.extraPlatforms + rule).distinctBy { it.domain })
    }
  }

  fun removeExtraSocialPlatform(domain: String) {
    if (!requireAdminAction()) return
    updateDraftCardPolicy { cfg ->
      cfg.copy(extraPlatforms = cfg.extraPlatforms.filterNot { it.domain.equals(domain, ignoreCase = true) })
    }
  }

  fun publishCardPolicy() {
    if (!requireAdminAction()) return
    val current = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result =
        withContext(ioDispatcher) {
          adminRepository.publishCardPolicy(current.draftCardPolicy.sanitized())
        }
      result.fold(
        onSuccess = { published ->
          _uiState.update { state ->
            state.copy(
              publishedCardPolicy = published,
              draftCardPolicy = published,
              legacyAuditReports =
                com.example.model.SocialLinkValidator.auditLegacyCards(
                  state.adminAds,
                  published.extraPlatforms,
                ),
              isBusy = false,
              statusMessage = "تم اعتماد سياسة الإطار الافتراضي وقائمة المنصات لجميع المستخدمين بنجاح.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر حفظ سياسة الإطارات والمنصات.",
            )
          }
        },
      )
    }
  }

  // ============================================================================
  // Ads Management (Full Admin CRUD + Schedule + Placement + Order + Toggle)
  // ============================================================================

  fun loadAdminAds() {
    if (!_uiState.value.isAdmin) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAdminAds = true) }
      val result = withContext(ioDispatcher) { adsRepository.fetchAllAdsForAdmin() }
      result.fold(
        onSuccess = { list ->
          val sorted = list.sortedBy { ad -> ad.displayOrder }
          _uiState.update { state ->
            state.copy(
              adminAds = sorted,
              legacyAuditReports =
                com.example.model.SocialLinkValidator.auditLegacyCards(
                  sorted,
                  state.publishedCardPolicy.extraPlatforms,
                ),
              isLoadingAdminAds = false,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isLoadingAdminAds = false,
              errorMessage = error.message ?: "تعذر تحميل قائمة الإعلانات للإدارة.",
            )
          }
        },
      )
    }
  }

  fun adminSaveAd(
    editingAdId: String?,
    name: String,
    country: String,
    countryFlag: String,
    countryDialCode: String,
    description: String,
    placement: AdPlacement,
    isActive: Boolean,
    isVerified: Boolean,
    displayOrder: Int,
    startsAtIso: String?,
    endsAtIso: String?,
    glowTheme: CardGlowTheme,
    frameStyle: CardFrameStyle,
    existingPhotoPath: String?,
    newLocalPhotoUri: String?,
    whatsappNumberInput: String,
    additionalLinks: List<String>,
    onSuccess: () -> Unit = {},
  ) {
    if (!requireAdminAction()) return
    val adminUid = _uiState.value.adminUid ?: return
    val cleanName = name.trim()
    if (cleanName.isEmpty()) {
      _uiState.update { it.copy(errorMessage = "يرجى إدخال اسم الإعلان أو المعلن.") }
      return
    }

    val startMs = parseIsoDateMillis(startsAtIso, endOfDay = false)
    val endMs = parseIsoDateMillis(endsAtIso, endOfDay = true)
    if (!startsAtIso.isNullOrBlank() && startMs == null) {
      _uiState.update { it.copy(errorMessage = "صيغة تاريخ البداية غير صحيحة (استخدم YYYY-MM-DD).") }
      return
    }
    if (!endsAtIso.isNullOrBlank() && endMs == null) {
      _uiState.update { it.copy(errorMessage = "صيغة تاريخ النهاية غير صحيحة (استخدم YYYY-MM-DD).") }
      return
    }
    if (startMs != null && endMs != null && endMs < startMs) {
      _uiState.update { it.copy(errorMessage = "تاريخ النهاية يجب أن يكون بعد تاريخ البداية أو مساوياً له.") }
      return
    }

    val extraPlatforms = _uiState.value.publishedCardPolicy.extraPlatforms
    val batch =
      com.example.model.SocialLinkValidator.validateSocialLinksList(
        rawLinks = additionalLinks,
        extraPlatforms = extraPlatforms,
      )
    if (batch.hasErrors) {
      _uiState.update {
        it.copy(errorMessage = batch.firstErrorMessage ?: com.example.model.SocialLinkValidator.REJECTED_MESSAGE)
      }
      return
    }

    val links =
      buildList {
        buildWhatsAppLink(whatsappNumberInput, countryDialCode)?.let { add(it) }
        batch.validLinks.forEach { add(it.toSocialLink()) }
      }

    if (links.isEmpty()) {
      _uiState.update { it.copy(errorMessage = "يرجى إضافة رقم واتساب أو رابط تواصل معتمد واحد على الأقل للإعلان.") }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result =
        withContext(ioDispatcher) {
          adsRepository.adminSaveAd(
            editingAdId = editingAdId,
            ownerUid = adminUid,
            name = cleanName,
            country = country.trim().ifEmpty { "السعودية" },
            countryFlag = countryFlag.trim().ifEmpty { "🇸🇦" },
            description = description.trim(),
            placement = placement,
            isActive = isActive,
            isVerified = isVerified,
            displayOrder = displayOrder,
            startsAtIso = startsAtIso?.trim()?.takeIf { it.isNotEmpty() },
            endsAtIso = endsAtIso?.trim()?.takeIf { it.isNotEmpty() },
            glowTheme = glowTheme,
            frameStyle = frameStyle,
            existingPhotoPath = existingPhotoPath,
            newLocalPhotoUri = newLocalPhotoUri,
            socialLinks = links,
          )
        }
      result.fold(
        onSuccess = { saved ->
          _uiState.update { state ->
            val updated =
              if (editingAdId == null) {
                (listOf(saved) + state.adminAds).sortedBy { it.displayOrder }
              } else {
                state.adminAds.map { if (it.id == saved.id) saved else it }.sortedBy { it.displayOrder }
              }
            state.copy(
              adminAds = updated,
              legacyAuditReports =
                com.example.model.SocialLinkValidator.auditLegacyCards(
                  updated,
                  state.publishedCardPolicy.extraPlatforms,
                ),
              isBusy = false,
              statusMessage =
                if (editingAdId == null) "تم إضافة الإعلان «${saved.name}» بنجاح." else "تم تحديث الإعلان «${saved.name}» بنجاح.",
              errorMessage = null,
            )
          }
          onSuccess()
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر حفظ الإعلان في Supabase.",
            )
          }
        },
      )
    }
  }

  fun adminToggleAdActive(adId: String, active: Boolean, onSuccess: () -> Unit = {}) {
    if (!requireAdminAction()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result = withContext(ioDispatcher) { adsRepository.adminSetAdActive(adId, active) }
      result.fold(
        onSuccess = {
          _uiState.update { state ->
            state.copy(
              adminAds = state.adminAds.map { if (it.id == adId) it.copy(isActive = active) else it },
              isBusy = false,
              statusMessage = if (active) "تم تفعيل ونشر الإعلان." else "تم إخفاء الإعلان بنجاح.",
              errorMessage = null,
            )
          }
          onSuccess()
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر تغيير حالة الإعلان.",
            )
          }
        },
      )
    }
  }

  fun adminMoveAdOrder(adId: String, moveUp: Boolean, onSuccess: () -> Unit = {}) {
    if (!requireAdminAction()) return
    val currentList = _uiState.value.adminAds.sortedBy { it.displayOrder }.toMutableList()
    val idx = currentList.indexOfFirst { it.id == adId }
    if (idx == -1) return
    val targetIdx = if (moveUp) idx - 1 else idx + 1
    if (targetIdx !in currentList.indices) return

    val moved = currentList.removeAt(idx)
    currentList.add(targetIdx, moved)
    val reindexed = currentList.mapIndexed { order, ad -> ad.copy(displayOrder = order) }

    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val a = reindexed[idx]
      val b = reindexed[targetIdx]
      val r1 = withContext(ioDispatcher) { adsRepository.adminSetAdDisplayOrder(a.id, a.displayOrder) }
      val r2 = withContext(ioDispatcher) { adsRepository.adminSetAdDisplayOrder(b.id, b.displayOrder) }
      if (r1.isSuccess && r2.isSuccess) {
        _uiState.update {
          it.copy(
            adminAds = reindexed,
            isBusy = false,
            statusMessage = "تم تحديث ترتيب الإعلانات بنجاح.",
            errorMessage = null,
          )
        }
        onSuccess()
      } else {
        _uiState.update {
          it.copy(
            isBusy = false,
            errorMessage = (r1.exceptionOrNull() ?: r2.exceptionOrNull())?.message ?: "تعذر حفظ ترتيب الإعلانات.",
          )
        }
      }
    }
  }

  fun adminDeleteAd(ad: AdvertiserAd, onSuccess: () -> Unit = {}) {
    if (!requireAdminAction()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
      val result = withContext(ioDispatcher) { adsRepository.adminDeleteAd(ad.id, ad.photoPath) }
      result.fold(
        onSuccess = {
          _uiState.update { state ->
            state.copy(
              adminAds = state.adminAds.filterNot { it.id == ad.id },
              isBusy = false,
              statusMessage = "تم حذف الإعلان «${ad.name}» نهائياً.",
              errorMessage = null,
            )
          }
          onSuccess()
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = error.message ?: "تعذر حذف الإعلان.",
            )
          }
        },
      )
    }
  }

  private fun requireAdminAction(): Boolean {
    val state = _uiState.value
    if (!state.isAdmin) {
      _uiState.update {
        it.copy(errorMessage = "غير مصرح: هذه العملية مخصصة لحساب الأدمن الرئيسي فقط.")
      }
      return false
    }
    if (state.isBusy || state.isUploadingAsset) return false
    return true
  }

  override fun onCleared() {
    lastAnalyzedSourceBitmap?.let { if (!it.isRecycled) it.recycle() }
    lastAnalyzedSourceBitmap = null
    super.onCleared()
  }

  companion object {
    fun factory(
      appContext: Context,
      adsRepository: AdsCloudRepository,
    ): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          val adminRepo = SupabaseAdminControlRepository(appContext)
          return AdminControlViewModel(adminRepo, adsRepository) as T
        }
      }
  }
}
