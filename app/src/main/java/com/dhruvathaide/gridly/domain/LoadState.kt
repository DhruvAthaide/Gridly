package com.dhruvathaide.gridly.domain

import java.time.Instant

/** What a screen section shows. Data stays on screen when a later refresh fails. */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>

    data class Ready<T>(
        val data: T,
        val asOf: Instant,
        val isRefreshing: Boolean,
        val refreshError: String?
    ) : LoadState<T>

    data class Failed(val message: String) : LoadState<Nothing>
}

/** The data of a [LoadState.Ready], or null while loading or after a failure. */
fun <T> LoadState<T>.dataOrNull(): T? = (this as? LoadState.Ready<T>)?.data

fun <T, R> LoadState<T>.mapData(transform: (T) -> R): LoadState<R> = when (this) {
    LoadState.Loading -> LoadState.Loading
    is LoadState.Failed -> this
    is LoadState.Ready -> LoadState.Ready(transform(data), asOf, isRefreshing, refreshError)
}

/** Combines two sections that a screen needs together. A failure of either one wins. */
fun <A, B, R> combineStates(first: LoadState<A>, second: LoadState<B>, merge: (A, B) -> R): LoadState<R> =
    when {
        first is LoadState.Failed -> first
        second is LoadState.Failed -> second
        first is LoadState.Ready && second is LoadState.Ready -> LoadState.Ready(
            data = merge(first.data, second.data),
            asOf = minOf(first.asOf, second.asOf),
            isRefreshing = first.isRefreshing || second.isRefreshing,
            refreshError = first.refreshError ?: second.refreshError
        )
        else -> LoadState.Loading
    }
