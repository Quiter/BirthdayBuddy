package com.heckmannch.birthdaybuddy.domain.usecase

import com.heckmannch.birthdaybuddy.domain.model.CoupleSuggestion
import com.heckmannch.birthdaybuddy.domain.repository.CoupleRepository
import dagger.Reusable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/**
 * Observes all currently detected unlinked couple suggestions that have not been ignored by the user.
 */
@Reusable
class GetAllCoupleSuggestionsUseCase @Inject constructor(
    private val coupleRepository: CoupleRepository,
) {
    operator fun invoke(): Flow<List<CoupleSuggestion>> = combine(
        coupleRepository.potentialCouples,
        coupleRepository.ignoredCouplePairs,
    ) { potentials, ignoredPairs ->
        if (potentials.isEmpty()) return@combine emptyList()
        val ignoredSet = ignoredPairs.toSet()
        potentials.filter { couple ->
            val pairKey = if (couple.firstLookupKey < couple.secondLookupKey) {
                "${couple.firstLookupKey}:${couple.secondLookupKey}"
            } else {
                "${couple.secondLookupKey}:${couple.firstLookupKey}"
            }
            pairKey !in ignoredSet
        }
    }
}
