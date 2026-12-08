package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SavedTeamSquad
import com.example.data.model.FormatPreset
import com.example.data.model.League
import com.example.data.model.Match
import com.example.data.model.Player
import com.example.data.model.PlayerRole
import com.example.data.model.Team
import com.example.data.repository.CricketRepository
import com.example.ui.state.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class LeagueViewModel(
    private val repository: CricketRepository,
    private val currentUserId: String,
    private val currentUserDisplayName: String
) : ViewModel() {

    private val _selectedLeagueId = MutableStateFlow<String?>(null)
    val selectedLeagueId: StateFlow<String?> = _selectedLeagueId.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { repository.ensureUserProfile(currentUserDisplayName) }
        }
    }

    val leaguesState: StateFlow<UiState<List<League>>> = repository.observeLeagues(currentUserId)
        .map<List<League>, UiState<List<League>>> { leagues ->
            if (_selectedLeagueId.value == null && leagues.isNotEmpty()) {
                _selectedLeagueId.value = leagues.first().id
            } else if (_selectedLeagueId.value != null && leagues.none { it.id == _selectedLeagueId.value }) {
                _selectedLeagueId.value = leagues.firstOrNull()?.id
            }
            UiState.Success(leagues)
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing leagues", root)
            emit(UiState.Error(root.message ?: "Failed to load leagues"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeLeague: StateFlow<League?> = _selectedLeagueId
        .flatMapLatest { lid ->
            if (lid == null) flowOf(null) else repository.observeLeague(lid)
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val ownerScorerPin: StateFlow<String?> = activeLeague
        .flatMapLatest { league ->
            if (league != null && league.ownerId == currentUserId) {
                repository.observeOwnerScorerPin(currentUserId, league.id)
            } else {
                flowOf(null)
            }
        }
        .catch { emit(null) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val teamsState: StateFlow<UiState<List<Team>>> = _selectedLeagueId
        .flatMapLatest { lid ->
            if (lid == null) flowOf(UiState.Success(emptyList()))
            else repository.observeTeams(lid, currentUserId)
                .map<List<Team>, UiState<List<Team>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(UiState.Error((fsError ?: error).message ?: "Failed to load teams"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val playersState: StateFlow<UiState<List<Player>>> = _selectedLeagueId
        .flatMapLatest { lid ->
            if (lid == null) flowOf(UiState.Success(emptyList()))
            else repository.observePlayers(lid, currentUserId)
                .map<List<Player>, UiState<List<Player>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(UiState.Error((fsError ?: error).message ?: "Failed to load players"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val matchesState: StateFlow<UiState<List<Match>>> = _selectedLeagueId
        .flatMapLatest { lid ->
            if (lid == null) flowOf(UiState.Success(emptyList()))
            else repository.observeMatches(lid, currentUserId)
                .map<List<Match>, UiState<List<Match>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(UiState.Error((fsError ?: error).message ?: "Failed to load matches"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun selectLeague(leagueId: String) {
        _selectedLeagueId.value = leagueId
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun createLeague(
        name: String,
        season: String,
        preset: FormatPreset,
        oversPerInnings: Int,
        playersPerSide: Int,
        lastManBatting: Boolean,
        wideRuns: Int,
        noBallRuns: Int,
        rebowlExtras: Boolean,
        scorerPin: String,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createLeague(
                name = name,
                season = season,
                preset = preset,
                oversPerInnings = oversPerInnings,
                playersPerSide = playersPerSide,
                lastManBatting = lastManBatting,
                wideRuns = wideRuns,
                noBallRuns = noBallRuns,
                rebowlExtras = rebowlExtras,
                scorerPin = scorerPin,
                creatorName = currentUserDisplayName
            )
            _isBusy.value = false
            result.onSuccess { id ->
                _selectedLeagueId.value = id
                _statusMessage.value = "League created! Share Join Code & 4-digit Scorer PIN with teammates."
                onCreated(id)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not create league"
            }
        }
    }

    fun joinLeague(joinCode: String, onJoined: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinLeagueByCode(joinCode)
            _isBusy.value = false
            result.onSuccess { id ->
                _selectedLeagueId.value = id
                _statusMessage.value = "Joined league! Live scorecards & stats synced."
                onJoined()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not join league"
            }
        }
    }

    fun takeOverScoringWithPin(leagueId: String, pin: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.takeOverScoringWithPin(
                leagueId = leagueId,
                pin = pin,
                scorerName = currentUserDisplayName
            )
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Scorer access unlocked! You can now score any live match."
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Incorrect Scorer PIN"
            }
        }
    }

    fun addTeam(name: String, shortCode: String, colorHex: String, onAdded: () -> Unit = {}) {
        val league = activeLeague.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addTeam(league, name, shortCode, colorHex)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Team \"$name\" added"
                onAdded()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not add team"
            }
        }
    }

    fun importSavedSquadToLeague(squad: SavedTeamSquad, onImported: () -> Unit = {}) {
        val league = activeLeague.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val teamResult = repository.addTeam(league, squad.name, squad.shortCode, squad.colorHex)
            teamResult.onSuccess { newTeamId ->
                var addedPlayers = 0
                squad.players.forEach { sp ->
                    val res = repository.addPlayer(league, newTeamId, sp.name, sp.role)
                    if (res.isSuccess) addedPlayers++
                }
                _isBusy.value = false
                _statusMessage.value = "Imported \"${squad.name}\" with $addedPlayers player(s) into ${league.name}!"
                onImported()
            }.onFailure { err ->
                _isBusy.value = false
                _statusMessage.value = err.localizedMessage ?: "Could not import saved squad"
            }
        }
    }

    fun addPlayer(teamId: String, name: String, role: PlayerRole, onAdded: () -> Unit = {}) {
        val league = activeLeague.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addPlayer(league, teamId, name, role)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Added $name to squad"
                onAdded()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not add player"
            }
        }
    }

    fun renamePlayer(playerId: String, newName: String, onRenamed: () -> Unit = {}) {
        val league = activeLeague.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.renamePlayer(league.id, playerId, newName)
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Player renamed to \"$newName\""
                onRenamed()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not rename player"
            }
        }
    }

    fun startNewMatch(
        teamA: Team,
        teamB: Team,
        tossWinnerTeamId: String,
        tossDecision: String,
        strikerId: String,
        nonStrikerId: String,
        bowlerId: String,
        onMatchStarted: (String) -> Unit
    ) {
        val league = activeLeague.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createAndStartMatch(
                league = league,
                teamA = teamA,
                teamB = teamB,
                tossWinnerTeamId = tossWinnerTeamId,
                tossDecision = tossDecision,
                strikerId = strikerId,
                nonStrikerId = nonStrikerId,
                bowlerId = bowlerId,
                scorerName = currentUserDisplayName
            )
            _isBusy.value = false
            result.onSuccess { matchId ->
                onMatchStarted(matchId)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not start match"
            }
        }
    }

    private companion object {
        const val TAG = "LeagueVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
