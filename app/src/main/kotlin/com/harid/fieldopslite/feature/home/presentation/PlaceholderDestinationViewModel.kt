package com.harid.fieldopslite.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.home.domain.FoundationDestination
import com.harid.fieldopslite.feature.home.domain.LoadDestinationUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn

/** State holder scoped to a placeholder destination Navigation 3 entry. */
@HiltViewModel(assistedFactory = PlaceholderDestinationViewModel.Factory::class)
class PlaceholderDestinationViewModel
@AssistedInject
constructor(
    @Assisted private val destination: FoundationDestination,
    private val loadDestination: LoadDestinationUseCase,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(destination: FoundationDestination): PlaceholderDestinationViewModel
    }

    private val retryTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val effectChannel = Channel<PlaceholderDestinationEffect>(Channel.BUFFERED)

    val effects: Flow<PlaceholderDestinationEffect> = effectChannel.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<PlaceholderDestinationUiState> =
        retryTriggers
            .onStart { emit(Unit) }
            .flatMapLatest {
                loadDestination(destination)
                    .map { outcome ->
                        when (outcome) {
                            is AppOutcome.Success -> PlaceholderDestinationUiState.Content(outcome.value)
                            is AppOutcome.Failure ->
                                PlaceholderDestinationUiState.Unavailable(
                                    R.string.destination_unavailable_message,
                                )
                        }
                    }.catch { throwable ->
                        if (throwable is CancellationException) throw throwable
                        emit(
                            PlaceholderDestinationUiState.Unavailable(
                                R.string.destination_unavailable_message,
                            ),
                        )
                    }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = PlaceholderDestinationUiState.Loading,
            )

    fun onEvent(event: PlaceholderDestinationUiEvent) {
        when (event) {
            PlaceholderDestinationUiEvent.Retry -> retryTriggers.tryEmit(Unit)
            PlaceholderDestinationUiEvent.NavigateBack ->
                effectChannel.trySend(PlaceholderDestinationEffect.NavigateBack)
            PlaceholderDestinationUiEvent.ReturnToHome ->
                effectChannel.trySend(PlaceholderDestinationEffect.ReturnToHome)
        }
    }
}
