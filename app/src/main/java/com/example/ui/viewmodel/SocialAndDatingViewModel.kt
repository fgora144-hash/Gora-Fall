package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CompatibilityAssessment
import com.example.ai.DiasporaAiService
import com.example.data.SocialAndDatingRepository
import com.example.data.UiState
import com.example.data.asUiStateFlow
import com.example.model.DatingMessage
import com.example.model.DatingProfile
import com.example.model.DatingRequest
import com.example.model.Order
import com.example.model.RelationshipGoal
import com.example.model.StyleComment
import com.example.model.StylePost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SocialAndDatingViewModel(
    private val repo: SocialAndDatingRepository,
    private val aiService: DiasporaAiService,
    val currentUserId: String,
    val currentUserName: String
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _selectedPostIdForComments = MutableStateFlow<String?>(null)
    private val _selectedThreadRequestId = MutableStateFlow<String?>(null)

    private val _compatibilityResult = MutableStateFlow<Pair<String, CompatibilityAssessment>?>(null)
    val compatibilityResult: StateFlow<Pair<String, CompatibilityAssessment>?> = _compatibilityResult.asStateFlow()

    private val _compatibilityLoading = MutableStateFlow(false)
    val compatibilityLoading: StateFlow<Boolean> = _compatibilityLoading.asStateFlow()

    val stylePosts: StateFlow<UiState<List<StylePost>>> =
        repo.observeStylePosts()
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger Mon Style Diaspora")

    val adminStylePosts: StateFlow<List<StylePost>> =
        repo.observeAllStylePostsForAdmin()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeComments: StateFlow<List<StyleComment>> =
        _selectedPostIdForComments.flatMapLatest { postId ->
            if (postId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeComments(postId).catch { emit(emptyList()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myDatingProfile: StateFlow<UiState<DatingProfile?>> =
        repo.observeMyDatingProfile(currentUserId)
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger votre profil Rencontres")

    val verifiedDatingProfiles: StateFlow<UiState<List<DatingProfile>>> =
        repo.observeVerifiedDatingProfiles()
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger les profils vérifiés")

    val adminDatingProfiles: StateFlow<List<DatingProfile>> =
        repo.observeAllDatingProfilesForAdmin()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myDatingRequests: StateFlow<UiState<List<DatingRequest>>> =
        repo.observeMyDatingRequests(currentUserId)
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger vos demandes")

    val activeMessages: StateFlow<List<DatingMessage>> =
        _selectedThreadRequestId.flatMapLatest { reqId ->
            if (reqId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeDatingMessages(reqId, currentUserId).catch { emit(emptyList()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun selectPostForComments(postId: String?) {
        _selectedPostIdForComments.value = postId
    }

    fun selectDatingThread(requestId: String?) {
        _selectedThreadRequestId.value = requestId
    }

    fun publishStylePost(
        caption: String,
        categoryTag: String,
        mediaType: String,
        mediaUri: String,
        linkedOrder: Order?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.publishStylePost(
                authorName = currentUserName,
                caption = caption,
                categoryTag = categoryTag,
                mediaType = mediaType,
                mediaUri = mediaUri,
                linkedOrder = linkedOrder
            )
            _isBusy.value = false
            _statusMessage.value = res.fold(
                onSuccess = {
                    if (linkedOrder != null) "Look publié avec badge « ACHAT VÉRIFIÉ »."
                    else "Look publié sur Mon Style Diaspora."
                },
                onFailure = { it.localizedMessage ?: "Échec de publication." }
            )
        }
    }

    fun likePost(post: StylePost) {
        viewModelScope.launch {
            repo.likeStylePost(post)
        }
    }

    fun addComment(post: StylePost, text: String) {
        viewModelScope.launch {
            val res = repo.addStyleComment(post, currentUserName, text)
            if (res.isFailure) {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Échec de l'envoi."
            }
        }
    }

    fun saveDatingProfile(
        existing: DatingProfile?,
        displayName: String,
        age: Long,
        country: String,
        city: String,
        profession: String,
        languages: List<String>,
        interests: List<String>,
        goal: RelationshipGoal,
        bio: String,
        photoKey: String,
        adultConfirmed: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.upsertDatingProfile(
                existing, displayName, age, country, city, profession,
                languages, interests, goal, bio, photoKey, adultConfirmed
            )
            _isBusy.value = false
            _statusMessage.value = res.fold(
                onSuccess = { "Profil Rencontres Sérieuses enregistré. En attente de vérification admin." },
                onFailure = { it.localizedMessage ?: "Erreur lors de l'enregistrement du profil." }
            )
        }
    }

    fun sendContactRequest(target: DatingProfile, introMessage: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.sendDatingRequest(currentUserName, target, introMessage)
            _isBusy.value = false
            _statusMessage.value = res.fold(
                onSuccess = { "Demande de contact envoyée à ${target.displayName}." },
                onFailure = { it.localizedMessage ?: "Impossible d'envoyer la demande." }
            )
        }
    }

    fun respondToRequest(requestId: String, status: String, reason: String = "") {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.updateDatingRequestStatus(requestId, status, reason)
            _isBusy.value = false
            _statusMessage.value = res.fold(
                onSuccess = { "Statut mis à jour : $status." },
                onFailure = { it.localizedMessage ?: "Échec de mise à jour." }
            )
        }
    }

    fun sendMessage(request: DatingRequest, text: String) {
        viewModelScope.launch {
            val res = repo.sendDatingMessage(request, currentUserName, text)
            if (res.isFailure) {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Échec d'envoi du message."
            }
        }
    }

    fun checkCompatibilityWithAi(myProfile: DatingProfile, candidate: DatingProfile) {
        viewModelScope.launch {
            _compatibilityLoading.value = true
            try {
                val res = aiService.evaluateDatingCompatibility(myProfile, candidate)
                _compatibilityResult.value = candidate.userId to res
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI compatibility error", e)
                _statusMessage.value = e.localizedMessage ?: "Erreur IA lors de l'analyse."
            } finally {
                _compatibilityLoading.value = false
            }
        }
    }

    private companion object {
        const val TAG = "SocialDatingVM"
    }
}
