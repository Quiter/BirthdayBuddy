package com.heckmannch.birthdaybuddy.domain.usecase

import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.domain.model.CoupleSuggestion
import com.heckmannch.birthdaybuddy.domain.repository.CoupleRepository
import dagger.Reusable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/**
 * Evaluates potential couples and ignored couple pairs, producing a single,
 * active couple suggestion for display on the home screen when viewing the anniversary filter
 * or proactively on the main home list when [showOnHomeList] emits `true`.
 *
 * Design decision: Returns the clean domain model [CoupleSuggestion] instead of the UI model
 * [com.heckmannch.birthdaybuddy.ui.model.CoupleSuggestionUiModel] to preserve clean architecture
 * layering and avoid UI dependencies in the domain layer.
 */
@Reusable
class GetCoupleSuggestionUseCase @Inject constructor(
    private val coupleRepository: CoupleRepository
) {
    operator fun invoke(
        selectedLabel: Flow<String?>,
        showOnHomeList: Flow<Boolean> = flowOf(false),
    ): Flow<CoupleSuggestion?> = combine(
        coupleRepository.potentialCouples,
        coupleRepository.ignoredCouplePairs,
        selectedLabel,
        showOnHomeList,
    ) { potentials, ignoredPairs, label, showOnHome ->
        val shouldShow = label == ContactLabels.LABEL_ANNIVERSARY || (label == null && showOnHome)
        if (!shouldShow || potentials.isEmpty()) return@combine null

        potentials.firstOrNull { couple ->
            val pairKey = if (couple.firstLookupKey < couple.secondLookupKey) {
                "${couple.firstLookupKey}:${couple.secondLookupKey}"
            } else {
                "${couple.secondLookupKey}:${couple.firstLookupKey}"
            }
            !ignoredPairs.contains(pairKey)
        }
    }
}
