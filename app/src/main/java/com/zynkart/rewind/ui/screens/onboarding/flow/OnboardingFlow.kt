package com.zynkart.rewind.ui.screens.onboarding.flow

import com.zynkart.rewind.ui.components.PopularAppFolderGroup
import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog

object OnboardingFlow {
    fun steps(
        selectedPackages: Set<String>,
        accessGranted: Boolean,
        catalog: List<PopularAppFolderGroup> = SocialMediaFolderCatalog.POPULAR_APPS,
    ): List<OnboardingStep> = buildList {
        add(OnboardingStep.Welcome)
        add(OnboardingStep.Access)
        if (accessGranted) add(OnboardingStep.TestIt)
        add(OnboardingStep.PickApps)
        for (group in catalog) {
            if (group.packageNames.any { it in selectedPackages }) {
                add(OnboardingStep.ConnectMedia(group.appKey))
            }
        }
        add(OnboardingStep.KeepRunning)
        add(OnboardingStep.Done)
    }

    fun next(current: OnboardingStep, steps: List<OnboardingStep>): OnboardingStep =
        steps.getOrNull(steps.indexOf(current) + 1) ?: current

    fun previous(current: OnboardingStep, steps: List<OnboardingStep>): OnboardingStep? =
        steps.getOrNull(steps.indexOf(current) - 1)

    fun restore(savedId: String?, steps: List<OnboardingStep>): OnboardingStep {
        steps.firstOrNull { it.id == savedId }?.let { return it }
        return when {
            savedId?.startsWith("media:") == true ->
                steps.getOrNull(steps.indexOf(OnboardingStep.PickApps) + 1) ?: OnboardingStep.Welcome
            savedId == OnboardingStep.TestIt.id -> OnboardingStep.PickApps
            else -> OnboardingStep.Welcome
        }
    }
}
