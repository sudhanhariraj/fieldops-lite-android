package com.harid.fieldopslite.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harid.fieldopslite.R
import com.harid.fieldopslite.feature.home.domain.GetHomeDestinationsUseCase
import com.harid.fieldopslite.feature.home.domain.GetHomeStatusUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** State holder for the home route. */
@HiltViewModel
class HomeViewModel
@Inject
constructor(
    private val getHomeStatus: GetHomeStatusUseCase,
    private val getHomeDestinations: GetHomeDestinationsUseCase,
) : ViewModel() {
    private val refreshTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val effectChannel = Channel<HomeEffect>(Channel.BUFFERED)

    val effects: Flow<HomeEffect> = effectChannel.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> =
        refreshTriggers
            .onStart { emit(Unit) }
            .flatMapLatest {
                combine(
                    getHomeStatus(),
                    getHomeDestinations(),
                ) { ready, destinations ->
                    if (destinations.isEmpty()) {
                        HomeUiState.Empty
                    } else {
                        HomeUiState.Content(
                            isReady = ready,
                            destinations = destinations,
                        )
                    }
                }.catch { throwable ->
                    if (throwable is CancellationException) throw throwable
                    emit(HomeUiState.Error(R.string.home_error_message))
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = HomeUiState.Loading,
            )

    fun onEvent(event: HomeUiEvent) {
        when (event) {
            HomeUiEvent.Refresh, HomeUiEvent.Retry -> refreshTriggers.tryEmit(Unit)
            is HomeUiEvent.OpenDestination -> effectChannel.trySend(HomeEffect.NavigateTo(event.destination))
        }
    }
}
