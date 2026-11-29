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
